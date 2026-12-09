package com.yagay.ydouyin;

import android.util.Log;
import com.yagay.common.*;

/** Shared bounded event journal and stage counts; retain module-only Logcat tag. */
final class DiagnosticEvents {
    static final String TAG="YDouyinEvidence";
    private static final EventJournal EVENTS=new EventJournal(600);
    private static final EvidenceLedger<EvidenceStage> LEDGER=new EvidenceLedger<>(900);
    static void record(String event){
        if(event==null)return;
        String safe=EVENTS.append(event);
        String[] parts=safe.split(" ",4);
        if(parts.length>=3&&parts[0].equals("HOOK")){
            EvidenceStage stage=switch(parts[1]){
                case "registered"->EvidenceStage.REGISTERED;
                case "first-call"->EvidenceStage.TRIGGERED;
                case "error"->EvidenceStage.ERROR;
                case "fuse"->EvidenceStage.ISOLATED;
                case "released"->EvidenceStage.RESTORED;
                default->EvidenceStage.OBSERVED;
            };
            LEDGER.record(parts[2],"",stage,parts.length>3?parts[3]:"",1);
        }
        ProcessDiagnostics.record(4,safe,null);
        Log.i(TAG,safe);
    }
    static String snapshot(){
        var out=new StringBuilder("Process-local structured events, maximum 600\n").append(EVENTS.snapshot()).append("\n\nShared evidence ledger (observed transition events, not total hook calls)\n");
        for(var e:LEDGER.snapshot())out.append(e.getRoute()).append(" | ").append(e.getStage()).append(" | ").append(e.getCount()).append(" | ").append(e.getDetail()).append('\n');
        return out.append("Dropped=").append(LEDGER.droppedCount()).append('\n').toString();
    }
}
