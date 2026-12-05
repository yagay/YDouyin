package com.yagay.ydouyin;

import android.util.Log;
import java.util.ArrayDeque;

/** Bounded process-local event journal. Only static labels, counters and exception types. */
final class DiagnosticEvents {
    static final String TAG="YDouyinEvidence";
    private static final int MAX=600;
    private static final ArrayDeque<String> EVENTS=new ArrayDeque<>();
    static void record(String event){
        if(event==null)return;
        String safe=event.replace('\r',' ').replace('\n',' ');
        if(safe.length()>480)safe=safe.substring(0,480);
        String entry=java.time.Instant.now()+" "+safe;
        synchronized(EVENTS){if(EVENTS.size()>=MAX)EVENTS.removeFirst();EVENTS.addLast(entry);}
        Log.i(TAG,safe);
    }
    static String snapshot(){synchronized(EVENTS){return "Process-local structured events, maximum "+MAX+"\n"+String.join("\n",EVENTS);}}
}
