package com.yagay.ydouyin;
import com.yagay.common.*;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public final class CommonLayerTest {
    @Test public void searchAndHistory(){
        assertTrue(SettingsTools.matches("画质 HIGH","最高画质 high"));
        assertFalse(SettingsTools.matches("画质 倍速","最高画质"));
        assertEquals(List.of("b","a"),SettingsTools.recent("b",List.of("a","b",""),8));
    }
    @Test public void atomicValidation(){
        var values=new LinkedHashMap<String,Integer>();values.put("a",1);values.put("b",-1);
        try{SettingsTools.validateBatch(values,(key,value)->{if(value<0)throw new IllegalArgumentException();return value;});fail();}
        catch(IllegalArgumentException expected){assertEquals(Integer.valueOf(-1),values.get("b"));}
    }
    @Test public void expansion(){
        var c=new CommonExpansion();var events=new ArrayList<String>();
        c.register("a",false,open->events.add("a:"+open));c.register("b",false,open->events.add("b:"+open));
        c.show("a");c.show("a");c.show("b");c.show(null);
        assertEquals(List.of("a:true","a:false","b:true","b:false"),events);
    }
    @Test public void commonBulkAndBack(){
        var modes=new LinkedHashMap<String,Integer>();modes.put("a",0);modes.put("b",2);
        assertEquals(Map.of("a",2),CommonBulkSelection.plan(CommonBulkSelection.Action.ALL,modes,false));
        assertEquals(Map.of("b",0),CommonBulkSelection.plan(CommonBulkSelection.Action.NONE,modes,false));
        assertEquals(Map.of("a",2,"b",0),CommonBulkSelection.plan(CommonBulkSelection.Action.INVERT,modes,false));
        assertTrue(CommonBulkSelection.plan(CommonBulkSelection.Action.ALL,modes,true).isEmpty());
        assertFalse(CommonBulkSelection.enabled(CommonBulkSelection.Action.ALL,Map.of("a",2),false));
        assertEquals("1/2",CommonBulkSelection.count(1,2));
        assertEquals(CommonSettingsNavigation.Back.SEARCH,CommonSettingsNavigation.back(true,true,false));
        assertEquals(CommonSettingsNavigation.Back.GROUP,CommonSettingsNavigation.back(false,true,false));
        assertEquals(CommonSettingsNavigation.Back.PAGE,CommonSettingsNavigation.back(false,false,false));
        assertEquals(CommonSettingsNavigation.Back.EXIT,CommonSettingsNavigation.back(false,false,true));
    }
    @Test public void sharedDependencyPolicy(){
        assertEquals(List.of("filter","history"),CommonSettingRules.missingParents(List.of("filter","history","filter","ready"),"ready"::equals));
        assertTrue(CommonSettingRules.parentsReady(List.of(),key->false));
        assertFalse(CommonSettingRules.parentsReady(List.of("a","b"),"a"::equals));
        assertEquals("a\nb",CommonSettingRules.detail(List.of("a","","a","b")));
        assertTrue(CommonSettingRules.interactive(false,false,true));
        assertFalse(CommonSettingRules.interactive(true,true,true));
    }
    @Test public void sharedTransactions(){
        var queue=new CommonSettingsTransactions();
        var called=new java.util.concurrent.atomic.AtomicInteger();
        queue.enqueue(Map.of("a",1),called::incrementAndGet);
        var first=queue.begin();assertNotNull(first);assertTrue(queue.getSaving());
        queue.enqueue(Map.of("a",2,"b",3),called::incrementAndGet);
        queue.enqueue(Map.of("a",4),called::incrementAndGet);
        assertNull(queue.begin());assertEquals(Map.of("a",1),first.getValues());
        assertTrue(queue.complete(first));assertFalse(queue.complete(first));
        var second=queue.begin();assertEquals(Map.of("a",4,"b",3),second.getValues());
        assertTrue(queue.complete(second));assertFalse(queue.getSaving());
        second.getCallbacks().forEach(Runnable::run);assertEquals(2,called.get());
        assertNull(queue.begin());
    }
    @Test public void coalescedSettingsResultsBelongToTheirBatch(){
        var queue=new CommonSettingsTransactions();
        var events=new ArrayList<String>();
        queue.enqueueResult(Map.of("a",1),ok->events.add("first:"+ok));
        var first=queue.begin();
        assertNotNull(first);
        queue.enqueueResult(Map.of("a",2),ok->events.add("second:"+ok));
        queue.enqueueResult(Map.of("a",3,"b",4),ok->events.add("third:"+ok));
        assertNull(queue.begin());
        assertTrue(queue.complete(first));
        first.getResultCallbacks().forEach(c->c.accept(false));
        assertEquals(List.of("first:false"),events);
        var next=queue.begin();
        assertEquals(Map.of("a",3,"b",4),next.getValues());
        assertTrue(queue.complete(next));
        next.getResultCallbacks().forEach(c->c.accept(true));
        assertEquals(List.of("first:false","second:true","third:true"),events);
        queue.enqueueResult(Map.of(),ok->events.add("empty:"+ok));
        assertEquals("empty:true",events.get(3));
        assertNull(queue.begin());
    }
    @Test public void optionalMediaRejectsStaleRequestsAndKeepsConfirmedGeneration(){
        var core=new com.yagay.xhongguo.hooks.PlaybackStateCore<Object,String>("page");
        Object engine=new Object(),owner=new Object();
        var stale=core.request(engine,owner,"a");
        var current=core.request(engine,owner,"b");
        assertNull(core.confirm(stale,"a"));
        assertNotNull(core.confirm(current,"b"));
        var committed=core.getCurrent();
        assertEquals("b",committed.getVideoId());
        var same=core.request(engine,owner,"b");
        assertNull(core.confirm(same,"b"));
        assertSame(committed,core.getCurrent());
        var slot=new com.yagay.xhongguo.hooks.RecoveryCommandReservation<Object>();
        var old=slot.reserve(owner);
        assertNotNull(old);slot.cancel();
        var retry=slot.reserve(owner);
        assertNotNull(retry);
        assertFalse(slot.completeAttempt(old));
        assertTrue(slot.ownsAttempt(retry));assertTrue(slot.completeAttempt(retry));
    }
    @Test public void commonNativeBindTransactions(){
        var core=new com.yagay.xhongguo.hooks.NativeHostBindRevision();
        Object host=new Object();
        var first=core.begin(host);var next=core.begin(host);
        assertFalse(core.commit(host,first));assertTrue(core.commit(host,next));assertTrue(core.settled(host,next));

    }
    @Test public void commonConfigAndReleaseValidation(){
        var plan=CommonConfigPlan.mirror(Map.of("a",true,"b",false),Map.of("a",false,"meta",1),
            key->!key.equals("meta"),(key,value)->value instanceof Boolean);
        assertNotNull(plan);assertEquals(Map.of("a",false),plan.getWrites());assertEquals(Set.of("b"),plan.getRemovals());
        assertNull(CommonConfigPlan.mirror(Map.of(),Map.of("a",1),key->true,(key,value)->value instanceof Boolean));
        assertEquals(11L,CommonConfigPlan.nextRevision(10,5,1));
        assertTrue(CommonReleaseValidation.validAsset(100,100,"a".repeat(64),"b".repeat(64)));
        assertFalse(CommonReleaseValidation.validAsset(101,100,"a".repeat(64),"b".repeat(64)));
        assertFalse(CommonReleaseValidation.githubHost("github.com.example.org"));
    }
    @Test public void commonChainAndTransport()throws Exception{
        var a=new com.yagay.hook.CommonVerticalChain.Node(1,0,-1,2,-1);
        var b=new com.yagay.hook.CommonVerticalChain.Node(2,-1,1,-1,0);
        assertEquals(List.of(1,2),com.yagay.hook.CommonVerticalChain.order(0,List.of(b,a)));
        assertNull(com.yagay.hook.CommonVerticalChain.order(0,List.of(a,new com.yagay.hook.CommonVerticalChain.Node(2,-1,3,-1,0))));
        var budget=new com.yagay.hook.CommonOptionalBudget();
        budget.finish(100,16_666_667L);assertEquals(24,budget.delay(100,0));assertEquals(70,budget.delay(100,70));
        var out=new java.io.ByteArrayOutputStream();
        CommonUpdateTransport.copyExact(new java.io.ByteArrayInputStream(new byte[]{1,2,3}),out,3,()->false,pct->kotlin.Unit.INSTANCE);
        assertArrayEquals(new byte[]{1,2,3},out.toByteArray());
        try{CommonUpdateTransport.copyExact(new java.io.ByteArrayInputStream(new byte[]{1}),out,2,()->false,pct->kotlin.Unit.INSTANCE);fail();}
        catch(Exception expected){assertTrue(expected instanceof java.io.IOException);}
    }
    @Test public void sharedRenderAndPublication(){
        var size=com.yagay.hook.CommonRenderGeometry.fit(1080,1920,1920,1080);
        assertEquals(1080,size.getWidth());assertEquals(608,size.getHeight());
        assertEquals(750L,com.yagay.hook.CommonDisplayCadence.delay(0L,750L));
        assertEquals(724L,com.yagay.hook.CommonDisplayCadence.delay(26L,650L));
        var recent=new com.yagay.xhongguo.hooks.RecentPublication<String>(100L);
        recent.published("a",50L);assertTrue(recent.matches("a",80L));assertFalse(recent.matches("a",150L));recent.clear();assertFalse(recent.matches("a",80L));
        var projection=new com.yagay.xhongguo.hooks.MediaEngineProjection();
        Object engine=new Object();projection.commit(engine,"a",1L);projection.setPlaying(true);
        projection.commit(engine,null,1L);assertTrue(projection.playing());
        projection.commit(engine,"b",2L);assertFalse(projection.playing());
    }
    @Test public void consumerPlaybackSample(){
        assertTrue(com.yagay.hook.PlaybackSample.exact(0,1));
        assertFalse(com.yagay.hook.PlaybackSample.exact(101,100));
        assertEquals(1000L,com.yagay.hook.PlaybackSample.displayPosition(1100,1000));
        assertEquals(-1L,com.yagay.hook.PlaybackSample.displayPosition(7000,1000));
        assertFalse(com.yagay.hook.PlaybackSample.speedValid(Float.NaN));

    }
    @Test public void evidence(){
        var ledger=new EvidenceLedger<EvidenceStage>(1);
        ledger.record("r","f",EvidenceStage.TRIGGERED,"x\ny",2);
        ledger.record("r","f",EvidenceStage.TRIGGERED,"x y",3);
        ledger.record("r2","f",EvidenceStage.ERROR,"error",4);
        assertEquals(1,ledger.snapshot().size());assertEquals(5,ledger.snapshot().get(0).getCount());assertEquals(4,ledger.droppedCount());
        var journal=new EventJournal(1);journal.append("a");journal.append("b");assertFalse(journal.snapshot().endsWith("a"));assertTrue(journal.snapshot().endsWith("b"));
    }
    @Test public void zipRejectsTraversal()throws Exception{
        var stream=new java.io.ByteArrayOutputStream();
        ReportZip.write(stream,Map.of("REPORT.txt","hello"));
        try(var input=new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(stream.toByteArray()))){
            assertEquals("REPORT.txt",input.getNextEntry().getName());assertEquals("hello",new String(input.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
        }
        try{ReportZip.write(new java.io.ByteArrayOutputStream(),Map.of("../bad","x"));fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void zipTreePreservesNamesAndRejectsUnsafePaths()throws Exception{
        var sections=new LinkedHashMap<String,String>();
        sections.put("REPORT.txt","报告");
        sections.put("hook/com.example/20261205.log","event");
        var stream=new java.io.ByteArrayOutputStream();
        ReportZip.writeTree(stream,sections);
        try(var input=new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(stream.toByteArray()))){
            for(var entry:sections.entrySet()){
                assertEquals(entry.getKey(),input.getNextEntry().getName());
                assertEquals(entry.getValue(),new String(input.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
            }
            assertNull(input.getNextEntry());
        }
        for(String bad:List.of("/a","../a","a/../b","a//b","a/","a\\b","C:/a","a/./b")){
            var out=new java.io.ByteArrayOutputStream();
            try{ReportZip.writeTree(out,Map.of(bad,"x"));fail(bad);}catch(IllegalArgumentException expected){}
            assertEquals(0,out.size());
        }
        try{ReportZip.writeTree(new java.io.ByteArrayOutputStream(),Map.of("a","x","a/b","y"));fail();}
        catch(IllegalArgumentException expected){}
        try{ReportZip.write(new java.io.ByteArrayOutputStream(),Map.of("a/b","x"));fail();}
        catch(IllegalArgumentException expected){}
    }
    @Test public void panelGeometryHandlesInsetsAndDrag(){
        assertEquals(780,PanelGeometry.height(1000,78,1,false));
        assertEquals(200,PanelGeometry.height(500,30,200,false));
        assertEquals(120,PanelGeometry.height(120,30,200,false));
        assertEquals(500,PanelGeometry.height(500,30,200,true));
        assertEquals(0,PanelGeometry.height(0,90,200,false));
        assertEquals(60,PanelGeometry.dragPercent(1000,500,100,false,30,100,50));
        assertEquals(70,PanelGeometry.dragPercent(1000,500,100,true,30,100,50));
        assertEquals(30,PanelGeometry.dragPercent(1000,500,-900,false,30,100,50));
        assertEquals(100,PanelGeometry.dragPercent(1000,500,900,true,30,100,50));
        assertEquals(50,PanelGeometry.dragPercent(0,500,100,true,30,100,50));
    }
    @Test public void bindingRefreshRestoresNestedState(){
        var guard=new BindingRefresh();assertFalse(guard.getUpdating());
        guard.run(()->{assertTrue(guard.getUpdating());guard.run(()->assertTrue(guard.getUpdating()));assertTrue(guard.getUpdating());});
        assertFalse(guard.getUpdating());
        try{guard.run(()->{throw new IllegalStateException("test");});fail();}catch(IllegalStateException expected){}
        assertFalse(guard.getUpdating());
    }
    @Test public void commonHookResolution()throws Exception{
        var method=String.class.getDeclaredMethod("substring",int.class);
        var sig=com.yagay.hook.MethodIdentity.signature(method);
        assertEquals("substring(int)java.lang.String",sig);
        assertEquals(method,com.yagay.hook.MethodIdentity.findDeclared(String.class,sig));
        assertNull(com.yagay.hook.MethodIdentity.findDeclared(String.class,"missing()void"));
        var cache=new com.yagay.hook.ResolutionCache<String,String>(2);
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        assertNull(cache.resolve("negative",()->{calls.incrementAndGet();return null;}));
        assertNull(cache.resolve("negative",()->{calls.incrementAndGet();return "bad";}));
        assertEquals(1,calls.get());
        assertNull(cache.resolve("retry",()->{throw new IllegalStateException();}));
        assertEquals("ok",cache.resolve("retry",()->"ok"));
        cache.resolve("third",()->"third");assertEquals(2,cache.size());
        assertEquals("new",cache.resolve("negative",()->"new"));
        assertEquals(Set.of("independent"),com.yagay.hook.RoleDependencies.reusable(
            Set.of("a","b","independent"),Set.of("a"),Map.of("a",Set.of(),"b",Set.of("a"),"independent",Set.of())));
    }
    @Test public void weakIdentitySeparatesEqualObjects(){
        var store=new com.yagay.hook.WeakIdentityStore<String,Object>();
        String first=new String("same"),second=new String("same");
        Object original=new Object(),replacement=new Object();
        store.put(first,original);store.put(second,replacement);
        assertEquals(2,store.size());assertSame(original,store.get(first));assertSame(replacement,store.get(second));
        assertFalse(store.removeIfSame(first,replacement));assertTrue(store.removeIfSame(first,original));
        assertSame(replacement,store.get(second));store.clear();assertTrue(store.isEmpty());
    }
}
