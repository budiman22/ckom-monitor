package org.json;

/** Shim org.json MINIMAL hanya untuk unit test offline di JVM (bukan bagian APK). */
public class JSONArray {

    final java.util.List<Object> list = new java.util.ArrayList<Object>();

    public JSONArray() {
    }

    public int length() {
        return list.size();
    }

    public double optDouble(int index, double def) {
        Object v = opt(index);
        if (v instanceof Number) {
            return ((Number) v).doubleValue();
        }
        return def;
    }

    public double optDouble(int index) {
        return optDouble(index, Double.NaN);
    }

    public JSONObject optJSONObject(int index) {
        Object v = opt(index);
        return v instanceof JSONObject ? (JSONObject) v : null;
    }

    public Object opt(int index) {
        if (index < 0 || index >= list.size()) {
            return null;
        }
        return list.get(index);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(JSONObject.valueToString(list.get(i)));
        }
        return sb.append("]").toString();
    }
}
