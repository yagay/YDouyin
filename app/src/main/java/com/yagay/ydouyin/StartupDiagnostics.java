package com.yagay.ydouyin;

/** Standalone, bounded startup report without exception messages or user data. */
final class StartupDiagnostics {
    static String describe(String stage, Throwable failure) {
        android.util.Log.e("YDouyinStartup", stage, failure);
        StringBuilder out = new StringBuilder("YDouyin startup diagnostic\nStage: ").append(stage)
            .append("\nAndroid API: ").append(android.os.Build.VERSION.SDK_INT);
        Throwable cause = failure;
        for (int depth=0; cause!=null && depth<4; depth++) {
            out.append("\n").append(cause.getClass().getName());
            StackTraceElement[] frames = cause.getStackTrace();
            for (int i=0; i<Math.min(frames.length,24); i++) out.append("\n  at ").append(frames[i]);
            Throwable next = cause.getCause();
            if (next==cause) break;
            cause=next;
        }
        return out.toString();
    }
}
