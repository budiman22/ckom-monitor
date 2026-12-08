package org.json;

/**
 * Shim org.json MINIMAL hanya untuk unit test offline di JVM.
 * BUKAN bagian dari APK — android.jar di HP memakai implementasi
 * framework Android yang asli. Mendukung parsing JSON dan opt*.
 */
public class JSONObject {

    private final java.util.Map<String, Object> map = new java.util.LinkedHashMap<String, Object>();

    public JSONObject() {
    }

    public JSONObject(String json) throws JSONException {
        Object v = new Parser(json).parseValue();
        if (!(v instanceof JSONObject)) {
            throw new JSONException("bukan objek JSON");
        }
        this.map.putAll(((JSONObject) v).map);
    }

    public JSONObject put(String key, Object value) {
        map.put(key, value);
        return this;
    }

    public boolean optBoolean(String key, boolean def) {
        Object v = map.get(key);
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        if (v instanceof String) {
            return Boolean.parseBoolean((String) v);
        }
        return def;
    }

    public boolean optBoolean(String key) {
        return optBoolean(key, false);
    }

    public double optDouble(String key, double def) {
        Object v = map.get(key);
        if (v instanceof Number) {
            return ((Number) v).doubleValue();
        }
        if (v instanceof String) {
            try {
                return Double.parseDouble((String) v);
            } catch (NumberFormatException e) {
                return def;
            }
        }
        return def;
    }

    public double optDouble(String key) {
        return optDouble(key, Double.NaN);
    }

    public long optLong(String key, long def) {
        Object v = map.get(key);
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        if (v instanceof String) {
            try {
                return Long.parseLong((String) v);
            } catch (NumberFormatException e) {
                return def;
            }
        }
        return def;
    }

    public long optLong(String key) {
        return optLong(key, 0L);
    }

    public int optInt(String key, int def) {
        Object v = map.get(key);
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        return def;
    }

    public int optInt(String key) {
        return optInt(key, 0);
    }

    public String optString(String key, String def) {
        Object v = map.get(key);
        if (v == null) {
            return def;
        }
        if (v instanceof String) {
            return (String) v;
        }
        return String.valueOf(v);
    }

    public String optString(String key) {
        return optString(key, "");
    }

    public JSONObject optJSONObject(String key) {
        Object v = map.get(key);
        return v instanceof JSONObject ? (JSONObject) v : null;
    }

    public JSONArray optJSONArray(String key) {
        Object v = map.get(key);
        return v instanceof JSONArray ? (JSONArray) v : null;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (java.util.Map.Entry<String, Object> e : map.entrySet()) {
            if (!first) {
                sb.append(",");
            }
            first = false;
            sb.append("\"").append(e.getKey()).append("\":");
            sb.append(valueToString(e.getValue()));
        }
        return sb.append("}").toString();
    }

    static String valueToString(Object v) {
        if (v == null) {
            return "null";
        }
        if (v instanceof String) {
            return "\"" + ((String) v).replace("\"", "\\\"") + "\"";
        }
        if (v instanceof JSONObject || v instanceof JSONArray) {
            return v.toString();
        }
        return String.valueOf(v);
    }

    /** Parser JSON rekursif sederhana (objek, array, string, angka, true/false/null). */
    static final class Parser {
        private final String s;
        private int pos;

        Parser(String s) {
            this.s = s;
        }

        Object parseValue() throws JSONException {
            skipWs();
            if (pos >= s.length()) {
                throw new JSONException("JSON kosong");
            }
            char c = s.charAt(pos);
            if (c == '{') {
                return parseObject();
            }
            if (c == '[') {
                return parseArray();
            }
            if (c == '"') {
                return parseString();
            }
            if (c == 't' || c == 'f') {
                return parseBool();
            }
            if (c == 'n') {
                parseNull();
                return null;
            }
            return parseNumber();
        }

        private JSONObject parseObject() throws JSONException {
            JSONObject o = new JSONObject();
            pos++; // {
            skipWs();
            if (pos < s.length() && s.charAt(pos) == '}') {
                pos++;
                return o;
            }
            while (true) {
                skipWs();
                String key = parseString();
                skipWs();
                expect(':');
                Object val = parseValue();
                o.map.put(key, val);
                skipWs();
                if (pos >= s.length()) {
                    throw new JSONException("objek tidak ditutup");
                }
                char c = s.charAt(pos++);
                if (c == '}') {
                    return o;
                }
                if (c != ',') {
                    throw new JSONException("koma/} diharapkan");
                }
            }
        }

        private JSONArray parseArray() throws JSONException {
            JSONArray a = new JSONArray();
            pos++; // [
            skipWs();
            if (pos < s.length() && s.charAt(pos) == ']') {
                pos++;
                return a;
            }
            while (true) {
                a.list.add(parseValue());
                skipWs();
                if (pos >= s.length()) {
                    throw new JSONException("array tidak ditutup");
                }
                char c = s.charAt(pos++);
                if (c == ']') {
                    return a;
                }
                if (c != ',') {
                    throw new JSONException("koma/] diharapkan");
                }
            }
        }

        private String parseString() throws JSONException {
            if (pos >= s.length() || s.charAt(pos) != '"') {
                throw new JSONException("string diharapkan");
            }
            pos++; // "
            StringBuilder sb = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\' && pos < s.length()) {
                    char e = s.charAt(pos++);
                    switch (e) {
                        case 'n':
                            sb.append('\n');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'r':
                            sb.append('\r');
                            break;
                        case 'u':
                            sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                            pos += 4;
                            break;
                        default:
                            sb.append(e);
                            break;
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new JSONException("string tidak ditutup");
        }

        private Boolean parseBool() throws JSONException {
            if (s.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (s.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            throw new JSONException("boolean tidak valid");
        }

        private void parseNull() throws JSONException {
            if (s.startsWith("null", pos)) {
                pos += 4;
                return;
            }
            throw new JSONException("null tidak valid");
        }

        private Number parseNumber() throws JSONException {
            int start = pos;
            while (pos < s.length() && "-+0123456789.eE".indexOf(s.charAt(pos)) >= 0) {
                pos++;
            }
            String num = s.substring(start, pos);
            try {
                if (num.contains(".") || num.contains("e") || num.contains("E")) {
                    return Double.parseDouble(num);
                }
                return Long.parseLong(num);
            } catch (NumberFormatException e) {
                throw new JSONException("angka tidak valid: " + num);
            }
        }

        private void skipWs() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                pos++;
            }
        }

        private void expect(char c) throws JSONException {
            if (pos >= s.length() || s.charAt(pos) != c) {
                throw new JSONException("'" + c + "' diharapkan");
            }
            pos++;
        }
    }
}
