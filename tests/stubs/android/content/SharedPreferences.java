package android.content;
/** Minimal desktop test double; not packaged in APK. */
public interface SharedPreferences {
    boolean getBoolean(String key, boolean fallback);
    int getInt(String key, int fallback);
    String getString(String key, String fallback);
    interface Editor {
        Editor putBoolean(String key, boolean value);
        Editor putInt(String key,int value);
        Editor putString(String key,String value);
    }
}
