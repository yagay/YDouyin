package com.yagay.ydouyin;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;

public final class DynamicCleanupRulesTest {
    @Test public void protectedNavigationAndUnknownTypes(){
        var input=List.of("homepage_hot","homepage_mall","homepage_new");
        assertEquals(List.of("homepage_hot"),DynamicCleanupRules.filterTabs(Scene.TOP,input,Set.of("homepage_hot","homepage_mall"),Set.of("homepage_new")));
        var mixed=List.of("homepage_hot",1);assertSame(mixed,DynamicCleanupRules.filterTabs(Scene.TOP,mixed,Set.of(),Set.of()));
    }
    @Test public void exactAndAmbiguous(){
        assertTrue(DynamicCleanupRules.matches(Scene.LONG_PRESS,Set.of("活动"),"活动",1));
        assertFalse(DynamicCleanupRules.matches(Scene.LONG_PRESS,Set.of("活动"),"活动中心",1));
        assertFalse(DynamicCleanupRules.matches(Scene.LONG_PRESS,Set.of("活动"),"活动",2));
        assertFalse(DynamicCleanupRules.matches(Scene.LONG_PRESS,Set.of("YDouyin 设置"),"YDouyin 设置",1));
        assertFalse(DynamicCleanupRules.matches(Scene.TOP,Set.of("homepage_hot"),"homepage_hot",1));
    }
    @Test public void boundedSanitized(){
        var values=new ArrayList<String>();values.add(" ");values.add("关闭");values.add("x\ny");
        for(int i=0;i<250;i++)values.add("工具"+i);
        assertEquals(160,DynamicCleanupRules.sanitize(Scene.SHARE,values).size());
        assertFalse(DynamicCleanupRules.sanitize(Scene.SHARE,values).contains("关闭"));
    }
}
