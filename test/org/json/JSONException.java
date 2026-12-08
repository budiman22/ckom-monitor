package org.json;

/** Shim org.json MINIMAL hanya untuk unit test offline di JVM (bukan bagian APK). */
public class JSONException extends Exception {
    public JSONException(String message) {
        super(message);
    }
}
