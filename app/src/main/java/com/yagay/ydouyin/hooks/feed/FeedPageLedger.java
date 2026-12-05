package com.yagay.ydouyin;

import java.util.*;

/** Bounded, opt-in cross-page deduplication. Only link distinct requests with matching positive cursors. */
final class FeedPageLedger {
    private static final int MAX_IDS=512,MAX_SOURCES=8;
    private static final long TTL=120_000;
    private final IdentityHashMap<Object,Page> pages=new IdentityHashMap<>();
    record Stamp(String request,long incoming,long outgoing,long now){
        boolean usable(){return request!=null&&!request.isBlank()&&request.length()<=256&&outgoing>0;}
    }
    private record Page(Stamp stamp,LinkedHashSet<String> ids){}
    synchronized Set<String> prior(Object source,Stamp stamp){
        Page old=pages.get(source);
        return linked(old,stamp)?Set.copyOf(old.ids):Set.of();
    }
    private static boolean linked(Page old,Stamp s){return old!=null&&s.usable()&&s.incoming>0&&s.incoming==old.stamp.outgoing&&!s.request.equals(old.stamp.request)&&s.now>=old.stamp.now&&s.now-old.stamp.now<=TTL;}
    synchronized void commit(Object source,Stamp s,Collection<String> ids){
        if(source==null||!s.usable()){pages.remove(source);return;}
        Page old=pages.get(source);
        if(old!=null&&s.request.equals(old.stamp.request))return;
        var next=linked(old,s)?new LinkedHashSet<>(old.ids):new LinkedHashSet<String>();
        for(String id:ids)if(PlaybackPolicy.validId(id))next.add(id);
        while(next.size()>MAX_IDS)next.remove(next.iterator().next());
        if(!pages.containsKey(source)&&pages.size()>=MAX_SOURCES)pages.clear();
        pages.put(source,new Page(s,next));
    }
    synchronized void clear(){pages.clear();}
}
