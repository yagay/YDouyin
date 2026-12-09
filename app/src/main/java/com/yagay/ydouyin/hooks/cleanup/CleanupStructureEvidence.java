package com.yagay.ydouyin;
import java.util.*;

/** Bounded current-process structural evidence for explicitly eligible candidates.
 * No labels, message text, user identifiers, coordinates or hybrid contents. */
final class CleanupStructureEvidence {
    private static final int LIMIT=96;
    private static final LinkedHashSet<String> KEYS=new LinkedHashSet<>();
    private static long scans,uncertain,budget,hybrid,ambiguous,nodes;
    static synchronized void uncertain(){uncertain++;}
    static synchronized void budget(){budget++;}
    static synchronized void observe(Collection<String> keys,int examined,int opaque,int duplicates){
        scans++;nodes+=examined;hybrid+=opaque;ambiguous+=duplicates;
        for(String key:keys){
            String valid=DynamicCleanupRules.key(DynamicCleanupRules.Scene.PAGE,key);
            if(valid==null)continue;
            KEYS.remove(valid);KEYS.add(valid);
            if(KEYS.size()>LIMIT)KEYS.remove(KEYS.iterator().next());
        }
    }
    static synchronized String summary(){
        var out=new StringBuilder("\nCleanup structure evidence (observations, not verified coverage)\n");
        out.append("scans=").append(scans).append(" nodes=").append(nodes).append(" unresolvedScope=").append(uncertain)
            .append(" budgetExceeded=").append(budget).append(" hybridSurfacesSkipped=").append(hybrid)
            .append(" ambiguousIdentities=").append(ambiguous).append('\n');
        for(String key:KEYS)out.append(key).append('\n');
        return out.toString();
    }
}
