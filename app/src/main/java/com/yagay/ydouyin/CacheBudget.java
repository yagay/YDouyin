package com.yagay.ydouyin;

/** Local advisory threshold, deliberately not a native cache hard cap. */
final class CacheBudget {
    static boolean valid(int mib){return mib>=0&&mib<=102400;}
    static boolean exceeded(Long bytes,int mib){return bytes!=null&&bytes>=0&&valid(mib)&&mib>0&&bytes>=mib*1048576L;}
    static String display(Long bytes,int mib){
        if(!valid(mib)||mib==0)return "关闭";
        if(bytes==null||bytes<0)return mib+" MiB（暂无统计）";
        return mib+" MiB（"+(exceeded(bytes,mib)?"已达到提醒值，请检查原生下载中心":"未达到提醒值")+"）";
    }
}
