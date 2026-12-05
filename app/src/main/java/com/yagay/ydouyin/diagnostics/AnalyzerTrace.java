package com.yagay.ydouyin;

import java.util.*;

/** Bounded, process-local evidence. Never stringify arguments, results, exceptions or host objects. */
final class AnalyzerTrace {
    static final int MAX_PROBES=120, MAX_EVENTS_PER_PROBE=8, MAX_REPORT=120_000;
    static final long WINDOW_NS=300_000_000_000L;
    record Probe(int id,int group,String signature,boolean correlate,boolean scalarResult,int scalarArg) {}
    private static final class Stats {long calls,completed,failed,sampled;String status="pending",release="not-installed";}
    static final class Token {
        final Probe probe; final long sequence,start,parent;final String receiver,args;final Token previous;
        Token(Probe p,long s,long n,long parent,String receiver,String args,Token previous){probe=p;sequence=s;start=n;this.parent=parent;this.receiver=receiver;this.args=args;this.previous=previous;}
    }
    private record Event(long sequence,long parent,long start,long duration,int probe,String receiver,String args,String result,boolean failed) {}
    private final Map<Integer,Probe> probes=new LinkedHashMap<>();
    private final Map<Integer,Stats> stats=new LinkedHashMap<>();
    private final Map<Integer,ArrayList<Event>> events=new LinkedHashMap<>();
    private final ThreadLocal<Token> stack=new ThreadLocal<>();
    private final long start;private final boolean knownBuild;
    private final int salt=new java.security.SecureRandom().nextInt();
    private long sequence;private boolean running=true;
    AnalyzerTrace(long start){this(start,false);}
    AnalyzerTrace(long start,boolean knownBuild){this.start=start;this.knownBuild=knownBuild;}
    synchronized void add(Probe p){if(probes.size()>=MAX_PROBES||probes.containsKey(p.id()))throw new IllegalArgumentException("probe bound");probes.put(p.id(),p);stats.put(p.id(),new Stats());}
    synchronized void status(int id,String status){Stats s=stats.get(id);if(s!=null){s.status=status;if(status.startsWith("registered:"))s.release="installed";}}
    synchronized void release(int id,boolean ok){Stats s=stats.get(id);if(s!=null)s.release=ok?"released":"uncertain";}
    synchronized boolean running(long now){return running&&now-start>=0&&now-start<WINDOW_NS;}
    synchronized void stop(){running=false;}
    synchronized Token begin(int id,Object receiver,List<Object> args,long now){
        if(!running(now))return null;Probe p=probes.get(id);if(p==null)return null;Stats s=stats.get(id);long count=++s.calls;
        if(count>12&&count%16!=0)return null;
        s.sampled++;Token previous=stack.get();StringBuilder a=new StringBuilder();
        // Only an explicitly selected scalar argument, or opaque identity of allowlisted player/model objects.
        if(p.scalarArg()>=0&&p.scalarArg()<args.size())a.append("scalar=").append(scalar(args.get(p.scalarArg())));
        if(p.correlate())for(int i=0;i<Math.min(4,args.size());i++){String x=describe(args.get(i));if(!x.equals("-"))a.append(" a").append(i).append('=').append(x);}
        Token t=new Token(p,++sequence,now,previous==null?0:previous.sequence,p.correlate()?describe(receiver):"-",a.toString(),previous);stack.set(t);return t;
    }
    synchronized void end(int id,Token t,Object result,boolean failed,long now){end(id,t,result,failed,now,null);}
    synchronized void end(int id,Token t,Object result,boolean failed,long now,Object receiver){
        // Always clear thread-local parent state, including an in-flight invocation after stop.
        if(t!=null){if(t.previous==null)stack.remove();else stack.set(t.previous);}
        Stats s=stats.get(id);if(s==null||!running(now))return;s.completed++;if(failed)s.failed++;
        if(t==null)return;
        String output=failed?"exception":t.probe.scalarResult()?scalar(result):t.probe.correlate()?describe(result):"redacted";
        String after=t.probe.correlate()&&receiver!=null?describe(receiver):"-";
        if(!after.equals("-")&&!after.equals(t.receiver))output+=" receiverAfter="+after;
        var ring=events.computeIfAbsent(id,ignored->new ArrayList<>());if(ring.size()==MAX_EVENTS_PER_PROBE)ring.remove(4);
        ring.add(new Event(t.sequence,t.parent,(t.start-start)/1_000_000,Math.max(0,now-t.start)/1000,id,t.receiver,t.args,output,failed));
    }
    // No CharSequence, enum names, arrays, collections, arbitrary Number implementations or toString().
    static String scalar(Object value){
        if(value instanceof Enum<?> e)return "enumOrdinal:"+e.ordinal();
        if(value instanceof Boolean b)return b?"true":"false";
        if(value instanceof Integer i)return Integer.toString(i);
        if(value instanceof Long l)return Long.toString(l);
        if(value instanceof Float f&&Float.isFinite(f))return Float.toString(f);
        if(value instanceof Double d&&Double.isFinite(d))return Double.toString(d);
        return "redacted";
    }
    private String describe(Object o){
        if(knownBuild&&o!=null&&o.getClass().getName().equals("com.ss.android.ugc.aweme.comment.audiocomment.component.AudioCommentComponentV2")){
            StringBuilder b=new StringBuilder("voiceState");
            for(String field:new String[]{"LJII","LJIIIIZZ"})try{var f=o.getClass().getDeclaredField(field);String type=f.getType().getName();if(java.lang.reflect.Modifier.isStatic(f.getModifiers())||!(type.equals("com.ss.android.ugc.aweme.comment.model.Comment")||type.equals("com.ss.ttvideoengine.model.VideoModel")))continue;f.setAccessible(true);b.append('/').append(field).append("Present=").append(f.get(o)!=null);}catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            return b.toString();
        }
        String id=identity(o);if(!knownBuild||id.equals("-"))return id;
        String name=o.getClass().getName();String[] allowed=switch(name){
            case "com.ss.android.ugc.aweme.feed.cleanmode.CleanModeCommand" -> new String[]{"LIZ","LIZLLL","LJ","LJFF","LJI","LJII","LJIIIZ"};
            case "com.ss.android.ugc.aweme.feed.model.BitRate" -> new String[]{"bitRate","qualityType","isH265"};
            default -> new String[0];
        };
        if(allowed.length==0)return id;
        StringBuilder b=new StringBuilder(id);
        for(String field:allowed)try{var f=o.getClass().getDeclaredField(field);if(java.lang.reflect.Modifier.isStatic(f.getModifiers())||(f.getType()!=int.class&&f.getType()!=boolean.class))continue;f.setAccessible(true);b.append('/').append(field).append('=').append(scalar(f.get(o)));}catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        return b.toString();
    }
    private String identity(Object o){
        if(o==null)return "-";String n=o.getClass().getName();
        if(!(n.startsWith("com.ss.android.ugc.aweme.video.PlayerManager")||n.equals("com.ss.android.ugc.aweme.feed.model.Video")||n.equals("com.ss.android.ugc.aweme.feed.model.VideoUrlModel")||n.equals("com.ss.android.ugc.playerkit.simapicommon.model.SimVideoUrlModel")||n.equals("com.ss.android.ugc.aweme.feed.model.BitRate")||n.equals("com.ss.android.ugc.aweme.feed.cleanmode.CleanModeCommand")))return "-";
        return Integer.toHexString(System.identityHashCode(o)^salt);
    }
    synchronized String report(){
        var b=new StringBuilder("YDouyin Runtime Analyzer v1\nRelative time only; first four and last four sampled calls per probe; sampled nested calls on same thread; opaque model correlation may collide.\nObserved return can include other installed hooks; not proof of native effect.\nPROBES\n");
        for(var p:probes.values()){var s=stats.get(p.id());b.append(p.id()).append(' ').append(p.group()).append(' ').append(s.status).append(" release=").append(s.release).append(" calls=").append(s.calls).append(" completed=").append(s.completed).append(" errors=").append(s.failed).append(" sampled=").append(s.sampled).append(' ').append(p.signature()).append('\n');}
        b.append("EVENTS seq parent group probe start_ms duration_us receiver arguments result\n");
        var all=new ArrayList<Event>();events.values().forEach(all::addAll);all.sort(Comparator.comparingLong(Event::sequence));
        for(Event e:all){b.append(e.sequence).append(' ').append(e.parent).append(' ').append(probes.get(e.probe).group()).append(' ').append(e.probe).append(' ').append(e.start).append(' ').append(e.duration).append(' ').append(e.receiver).append(' ').append(e.args).append(" => ").append(e.result).append('\n');if(b.length()>MAX_REPORT-200){b.append("[report truncated]\n");break;}}
        return b.length()<=MAX_REPORT?b.toString():b.substring(0,MAX_REPORT);
    }
    synchronized long hits(){return stats.values().stream().mapToLong(s->s.calls).sum();}
}
