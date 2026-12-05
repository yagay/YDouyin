package com.yagay.ydouyin;

/** Bounded startup report; class-linkage errors retain the missing type, not DexPathList paths. */
final class StartupDiagnostics {
    private static final java.util.regex.Pattern MISSING = java.util.regex.Pattern.compile(
        "(?:[Ll])?(?:[A-Za-z_$][A-Za-z0-9_$]*[./])+[A-Za-z_$][A-Za-z0-9_$]*(?:;)?");
    private static volatile String lastReport="";
    static String lastReport(){return lastReport;}
    static String describe(String stage, Throwable failure) {
        android.util.Log.e("YDouyinStartup", stage, failure);
        StringBuilder out = new StringBuilder("YDouyin startup diagnostic v2\nStage: ").append(stage)
            .append("\nAndroid API: ").append(android.os.Build.VERSION.SDK_INT);
        Throwable cause = failure;
        for (int depth=0; cause!=null && depth<5; depth++) {
            out.append("\n").append(cause.getClass().getName());
            if (cause instanceof LinkageError || cause instanceof ClassNotFoundException) {
                String message = cause.getMessage();
                if (message != null) {
                    // Ignore the path list; only retain the first type-like token.
                    int boundary = message.indexOf(" on path");
                    if (boundary >= 0) message = message.substring(0,boundary);
                    var match = MISSING.matcher(message.substring(0,Math.min(512,message.length())));
                    if (match.find()) out.append("\nMissing/failed type: ").append(match.group());
                }
            }
            StackTraceElement[] frames = cause.getStackTrace();
            for (int i=0; i<Math.min(frames.length,24); i++) out.append("\n  at ").append(frames[i]);
            Throwable next = cause.getCause();
            if (next==cause) break;
            cause=next;
        }
        lastReport=out.toString();
        DiagnosticEvents.record("APP startup failure "+failure.getClass().getSimpleName());
        return lastReport;
    }
}
