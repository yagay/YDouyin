package com.yagay.ydouyin;
import java.util.*;
import com.yagay.ydouyin.DynamicCleanupRules.Scene;
public final class DynamicCleanupSmokeTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        var values=List.of("homepage_hot","homepage_mall","homepage_experiment");
        DynamicCleanupRules.observe(Scene.TOP,values);
        DynamicCleanupRules.select(Scene.TOP,List.of("homepage_hot","homepage_experiment"));
        check(DynamicCleanupRules.choices(Scene.TOP).contains("homepage_mall"));
        check(!DynamicCleanupRules.choices(Scene.BOTTOM).contains("homepage_mall"));
        check(DynamicCleanupRules.filterTabs(Scene.TOP,values,Set.of("homepage_mall"),DynamicCleanupRules.selected(Scene.TOP)).equals(List.of("homepage_hot")));
        check(DynamicCleanupRules.selected(Scene.BOTTOM).isEmpty());
        check(!DynamicCleanupRules.matches(Scene.LONG_PRESS,Set.of("活动"),"活动",2));
        check(DynamicCleanupRules.matches(Scene.SHARE,Set.of("活动"),"活动",1));
        check(!DynamicCleanupRules.matches(Scene.SHARE,Set.of("活动"),"活动中心",1));
        check(!DynamicCleanupRules.matches(Scene.LONG_PRESS,Set.of("动态清理管理"),"动态清理管理",1));
        DynamicCleanupRules.select(Scene.TOP,Set.of());check(DynamicCleanupRules.selected(Scene.TOP).isEmpty());
        String owner="com.ss.android.ugc.aweme.main.MainActivity";
        String key=DynamicCleanupRules.pageKey(owner,"related_search_anchor","video_controls","android.widget.TextView");
        check(key!=null&&DynamicCleanupRules.key(Scene.PAGE,key).equals(key));
        check(DynamicCleanupRules.pageKey(owner,"login_banner","root","android.widget.TextView")==null);
        check(DynamicCleanupRules.pageKey(owner,"main_recycler","root","android.view.View")==null);
        check(DynamicCleanupRules.pageKey("com.ss.android.ugc.aweme.security.VerifyActivity","coupon_banner","root","android.view.View")==null);
        check(DynamicCleanupRules.belongs(key,owner)&&!DynamicCleanupRules.belongs(key,"other"));
        check(DynamicCleanupRules.key(Scene.POPUP,"com.ss.android.ugc.aweme.goldbooster.popup.BigRedPacketRegistry")!=null);
        check(DynamicCleanupRules.key(Scene.POPUP,"com.ss.android.ugc.aweme.payment.CouponRegistry")==null);
        check(DynamicCleanupRules.key(Scene.POPUP,"splash_ad_enter")!=null);
        check(DynamicCleanupRules.persistentDiscovery(Scene.PAGE)&&!DynamicCleanupRules.persistentDiscovery(Scene.SHARE));
        check(DynamicCleanupRules.key(Scene.LONG_PRESS,"识别当前页面")==null);
        String fragment=DynamicCleanupRules.fragmentScope(owner,"com.ss.android.ugc.aweme.profile.ProfileFragment");
        check(fragment!=null&&DynamicCleanupRules.belongs(DynamicCleanupRules.pageKey(fragment,"coupon_banner","content","android.view.View"),owner));
        check(DynamicCleanupRules.fragmentScope(owner,"com.ss.android.ugc.aweme.login.LoginFragment")==null);
        var profile=new EnumMap<Scene,Set<String>>(Scene.class);
        profile.put(Scene.TOP,Set.of("homepage_experiment"));
        profile.put(Scene.SHARE,Set.of("测试菜单"));
        profile.put(Scene.PAGE,Set.of(DynamicCleanupRules.pageKey(fragment,"coupon_banner","content","android.view.View")));
        String safe=DynamicCleanupCodec.encode(410401,profile,false);
        check(!DynamicCleanupCodec.decode(safe,410401).values().containsKey(Scene.SHARE));
        check(DynamicCleanupCodec.decode(safe,410401).values().get(Scene.PAGE).size()==1);
        check(DynamicCleanupCodec.decode(safe,410402).pageSkipped());
        check(DynamicCleanupCodec.decode(DynamicCleanupCodec.encode(410401,profile,true),410401).values().get(Scene.SHARE).contains("测试菜单"));
        try{DynamicCleanupCodec.decode("invalid",410401);throw new AssertionError("invalid accepted");}catch(IllegalArgumentException expected){}
        check(DynamicCleanupRules.protectedResource("payment_confirm")&&!DynamicCleanupRules.optionalResource("payment_coupon_banner"));
        check(fragment.equals(DynamicCleanupRules.scopeOf(DynamicCleanupRules.pageKey(fragment,"coupon_banner","content","android.view.View"))));
        check(DynamicCleanupRules.nativeMenu("com.ss.android.ugc.aweme.feed.long_press_panel.modules.business.homepage.LPPDouPlusModule"));
        check(!DynamicCleanupRules.nativeMenu("com.ss.android.ugc.aweme.feed.long_press_panel.modules.business.homepage.LPPReportModule"));
        check(DynamicCleanupRules.key(Scene.FEED_MODULE,"homepage_hot|com.ss.android.ugc.aweme.feed.quick.uimodule.FeedNormalSearchBarModule")!=null);
        check(DynamicCleanupRules.key(Scene.FEED_MODULE,"homepage_hot|com.ss.android.ugc.aweme.feed.quick.uimodule.FeedVideoPlayerModule")==null);
        check(DynamicCleanupRules.key(Scene.SHARE_ACTION,"copy_link")==null);
        check(DynamicCleanupRules.key(Scene.SHARE_CHANNEL,"weixin")!=null);
        check(DynamicCleanupRules.key(Scene.SIDEBAR,"profile|coupon_center|coupon")!=null);
        check(DynamicCleanupRules.key(Scene.SIDEBAR,"home|account_setting|coupon")==null);
        check(DynamicCleanupRules.key(Scene.ANCHOR,"homepage_hot|1|0|com.ss.android.ugc.aweme.commerce.sdk.goodsanchor.anchor.ECFeedGoodsAnchor")!=null);
        check(DynamicCleanupRules.key(Scene.ANCHOR,"homepage_hot|1|0|com.ss.android.ugc.aweme.feed.anchor.framework.impl.PaymentFeedAnchorImpl")==null);
        check(DynamicCleanupRules.feedModule("com.ss.android.ugc.aweme.feed.quick.uimodule.QuickSwipeGuideModule"));
        check(DynamicCleanupRules.feedModule("com.ss.android.ugc.aweme.feed.plato.business.mainarchitecture.tablandguide.quimodule.ui.TabLandGuideModule"));
        check(!DynamicCleanupRules.feedModule("com.ss.android.ugc.aweme.feed.quick.uimodule.FeedPoiInfoRootModule"));
        check(DynamicCleanupRules.nativeMenu("com.ss.android.ugc.aweme.feed.long_press_panel.modules.business.search.LPPAskAIEntranceModule"));
        String visual="com.ss.android.ugc.aweme.search.visualsearch.container.quick.module.VisualCardNativeAnchorModule";
        check(DynamicCleanupRules.kiwiKey("com.ss.android.ugc.aweme.search.visualsearch.container.quick.module.VisualCardRootModule",visual)!=null);
        check(DynamicCleanupRules.kiwiKey("com.ss.android.ugc.aweme.profile.ProfileRootModule",visual)==null);
        check(!DynamicCleanupRules.optionalKiwi("com.ss.android.ugc.aweme.search.SearchInputGuideCardModule"));
        System.out.println("dynamic cleanup scope, generic native lifecycle and business identity checks passed");
    }
}
