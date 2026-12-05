package com.yagay.ydouyin;
/** Accumulates existing filter counts, no item IDs, text or additional per-item scan. */
final class DiagnosticFeedCounts {
    private static long pages,total,matched,duplicatesOrWatched,protectedPages,applied;
    private static final long[] REASONS=new long[8+FeedRules.EXTRA_KEYS.size()];
    static synchronized void add(int size,int removed,int local,boolean protectedPage,int[] counts){
        pages++;total+=size;matched+=removed;duplicatesOrWatched+=local;if(protectedPage)protectedPages++;else applied+=removed;
        for(int i=0;i<Math.min(REASONS.length,counts.length);i++)REASONS[i]+=counts[i];
    }
    static synchronized String summary(){
        var out=new StringBuilder("\nFeed filtering aggregate (first matching reason; process lifetime): pages=").append(pages).append(" items=").append(total).append(" matched=").append(matched).append(" applied=").append(applied).append(" protectedPages=").append(protectedPages).append(" duplicateOrWatched=").append(duplicatesOrWatched).append('\n');
        String[] base={"live","ads","shopping","images","caption","minLikes"};
        for(int i=0;i<base.length;i++)out.append(base[i]).append('=').append(REASONS[i+1]).append('\n');
        for(int i=0;i<FeedRules.EXTRA_KEYS.size();i++)out.append(FeedRules.EXTRA_KEYS.get(i)).append('=').append(REASONS[i+7]).append('\n');
        return out.append("metadata=").append(REASONS[REASONS.length-1]).append('\n').toString();
    }
}
