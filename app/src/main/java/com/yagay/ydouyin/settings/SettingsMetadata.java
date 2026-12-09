package com.yagay.ydouyin;

/** Standalone settings metadata. No host or LSPosed API class dependencies. */
final class SettingsMetadata {
    private SettingsMetadata() {}
    static final String[] ZONES = {"TopLeft", "TopRight", "BottomLeft", "BottomRight"};
    static final String[] CONTROL_ALPHA_LABELS = {"跟随统一设置", "100%（原样）", "75%", "50%", "25%", "隐藏控件（优先整行）", "仅隐藏图标"};
    static final String[] BAR_KEYS = {"alphaTopTab", "alphaBottomTab"};
    static final String[] BAR_LABELS = {"首页顶部栏", "首页底部栏"};
    static final String[] BAR_ALPHA_LABELS = {"跟随抖音", "100%（原样）", "75%", "50%", "25%", "隐藏"};
    static final String[] CONTROL_KEYS = {"alphaLike", "alphaComment", "alphaShare", "alphaCollect", "alphaMusic"};
    static final String[] CONTROL_LABELS = {"点赞图标", "评论图标", "分享图标", "收藏图标", "音乐封面"};
    static final String[] MENU_KEYS = {"hideMenuReport", "hideMenuDislike", "hideMenuDuet", "hideMenuTemplate", "hideMenuWallpaper", "hideMenuQRCode", "hideMenuShareTargets", "hideMenuPromote"};
    static final String[] MENU_LABELS = {"举报", "不感兴趣", "合拍", "拍同款", "设为壁纸", "二维码", "外部分享渠道", "作品推广"};
    static final String[] PROMOTION_KEYS = {"hideRedPacketPromotion", "hideReturningRedPacketPromotion", "hideShareCouponPromotion", "hidePoiCouponPromotion", "hideRedPacketCompensation", "hideReturningRedPacketCompensation"};
    static final String[] PROMOTION_LABELS = {"红包推广", "回流红包推广", "分享优惠券推广", "地点优惠券推广", "红包补偿推广", "回流红包补偿推广"};
    static final String[] WATCH_LABELS = {"关闭","15 分钟","30 分钟","45 分钟","60 分钟","90 分钟","120 分钟"};
    static final String[] IDLE_LABELS = {"关闭","5 分钟","10 分钟","15 分钟","30 分钟","60 分钟"};
    static final String DEFAULT_FOLDER = "YDouyin";
    static String folder(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        if (trimmed.isEmpty()) return DEFAULT_FOLDER;
        if (trimmed.length() > 40 || trimmed.equals(".") || trimmed.equals("..")
                || trimmed.indexOf('/') >= 0 || trimmed.indexOf('\\') >= 0
                || trimmed.chars().anyMatch(Character::isISOControl)) return null;
        return trimmed;
    }
}
