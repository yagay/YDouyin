package com.yagay.ydouyin;

import java.util.List;

/** Pure ranking logic; never invents a resolution unavailable in the model. */
final class QualitySelection {
    static final String[] LABELS = {"跟随抖音", "360P", "480P", "540P", "720P", "1080P", "2K", "4K", "最高可用"};
    static final int[] TARGETS = {0, 360, 480, 540, 720, 1080, 1440, 2160, Integer.MAX_VALUE};
    record Rate(int width, int height, int bitrate) {
        int resolution() { return Math.min(width, height); }
    }
    /** Host filtering is all-or-nothing: unknown tracks may be special media and must not be discarded. */
    static int selectComplete(List<Rate> rates,int option){
        if(rates==null||rates.size()<2||rates.size()>128)return -1;
        for(Rate r:rates)if(r==null||r.width()<=0||r.height()<=0||r.bitrate()<=0)return -1;
        return select(rates,option);
    }
    static int select(List<Rate> rates, int option) {
        if (option <= 0 || option >= TARGETS.length || rates.isEmpty()) return -1;
        int target = TARGETS[option], best = -1;
        for (int i = 0; i < rates.size(); i++) {
            Rate item = rates.get(i);
            if (item.width() <= 0 || item.height() <= 0 || item.bitrate() <= 0) continue;
            if (best < 0) { best = i; continue; }
            Rate old = rates.get(best);
            long delta = Math.abs((long) item.resolution() - target);
            long previous = Math.abs((long) old.resolution() - target);
            if (delta < previous || delta == previous && (item.resolution() > old.resolution()
                    || item.resolution() == old.resolution() && item.bitrate() > old.bitrate())) best = i;
        }
        return best;
    }
}
