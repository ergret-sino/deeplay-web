package util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON 解析和生成工具。
 * 项目没有引入第三方 JSON 库，这里自己实现了一套：
 * parse 系列把 JSON 文本解析成 Map / List，toJson 把 Map / List 写回 JSON 文本。
 * 主要用在两处：解析 DeepSeek 返回的内容，以及给前端接口输出 JSON。
 */
public final class JsonUtil {

    // 待解析的原文，pos 是当前读到的下标，解析过程就是不断把 pos 往后移
    private final String src;
    private int pos;

    private JsonUtil(String src) {
        this.src = src;
    }

    // 入口：跳过开头的空白，解析一个完整的值
    public static Object parse(String text) {
        JsonUtil p = new JsonUtil(text == null ? "" : text);
        p.ws();
        Object v = p.value();
        return v;
    }

    // 解析成 Map；文本不是对象时返回空 Map，调用方不用判空
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObj(String text) {
        Object o = parse(text);
        return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<String, Object>();
    }

    // 解析成 List；文本不是数组时返回空 List
    @SuppressWarnings("unchecked")
    public static List<Object> parseArr(String text) {
        Object o = parse(text);
        return o instanceof List ? (List<Object>) o : new ArrayList<Object>();
    }

    // 跳过空格、制表、换行这类空白字符
    private void ws() {
        while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) pos++;
    }

    // 看第一个字符决定走哪个分支：{ 对象、[ 数组、引号 字符串、t/f 布尔、n 空，其余按数字读
    private Object value() {
        ws();
        if (pos >= src.length()) return null;
        char c = src.charAt(pos);
        if (c == '{') return object();
        if (c == '[') return array();
        if (c == '"') return string();
        if (c == 't') { pos += 4; return Boolean.TRUE; }
        if (c == 'f') { pos += 5; return Boolean.FALSE; }
        if (c == 'n') { pos += 4; return null; }
        return number();
    }

    // 循环读“键:值”对，遇到 } 或格式异常就结束，前面读到的保留
    private Map<String, Object> object() {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        pos++; // {
        ws();
        if (pos < src.length() && src.charAt(pos) == '}') { pos++; return map; }
        while (pos < src.length()) {
            ws();
            String key = string();
            ws();
            if (pos < src.length() && src.charAt(pos) == ':') pos++;
            map.put(key, value());
            ws();
            if (pos < src.length() && src.charAt(pos) == ',') { pos++; continue; }
            if (pos < src.length() && src.charAt(pos) == '}') pos++;
            break;
        }
        return map;
    }

    // 循环读元素，遇到 ] 或格式异常就结束
    private List<Object> array() {
        List<Object> list = new ArrayList<Object>();
        pos++; // [
        ws();
        if (pos < src.length() && src.charAt(pos) == ']') { pos++; return list; }
        while (pos < src.length()) {
            list.add(value());
            ws();
            if (pos < src.length() && src.charAt(pos) == ',') { pos++; continue; }
            if (pos < src.length() && src.charAt(pos) == ']') pos++;
            break;
        }
        return list;
    }

    // 从引号读到下一个引号，转义字符和反斜杠 u 开头的四位十六进制都会被还原；文本没闭合也能返回已读部分
    private String string() {
        StringBuilder sb = new StringBuilder();
        ws();
        if (pos < src.length() && src.charAt(pos) == '"') pos++;
        while (pos < src.length()) {
            char c = src.charAt(pos++);
            if (c == '"') break;
            if (c == '\\' && pos < src.length()) {
                char e = src.charAt(pos++);
                if (e == 'u' && pos + 4 <= src.length()) {
                    String hex = src.substring(pos, pos + 4);
                    pos += 4;
                    try { sb.append((char) Integer.parseInt(hex, 16)); }
                    catch (NumberFormatException ex) { sb.append(e); }
                } else if (e == 'n') sb.append('\n');
                else if (e == 'r') sb.append('\r');
                else if (e == 't') sb.append('\t');
                else if (e == 'b') sb.append('\b');
                else if (e == 'f') sb.append('\f');
                else sb.append(e);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    // 一直读到不是数字字符为止，转不成数字返回 null
    private Double number() {
        int start = pos;
        while (pos < src.length() && (Character.isDigit(src.charAt(pos))
                || src.charAt(pos) == '-' || src.charAt(pos) == '+'
                || src.charAt(pos) == '.' || src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) pos++;
        try {
            return Double.valueOf(src.substring(start, pos));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    // 按键取字符串；键不存在返回 null
    public static String str(Map<String, Object> map, String key) {
        if (map == null) return null;
        Object o = map.get(key);
        return o == null ? null : String.valueOf(o);
    }

    // 按键取子对象；不是对象返回 null
    @SuppressWarnings("unchecked")
    public static Map<String, Object> obj(Map<String, Object> map, String key) {
        if (map == null) return null;
        Object o = map.get(key);
        return o instanceof Map ? (Map<String, Object>) o : null;
    }

    // 按键取数组；不是数组返回 null
    @SuppressWarnings("unchecked")
    public static List<Object> arr(Map<String, Object> map, String key) {
        if (map == null) return null;
        Object o = map.get(key);
        return o instanceof List ? (List<Object>) o : null;
    }

    // 用分隔符把数组拼成一个字符串，null 元素跳过
    public static String join(List<Object> list, String sep) {
        if (list == null || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Object o : list) {
            if (o == null) continue;
            if (sb.length() > 0) sb.append(sep);
            sb.append(String.valueOf(o));
        }
        return sb.toString();
    }

    /** 把 Map/List/String/Number/Boolean 序列化为 JSON 文本 */
    public static String toJson(Object o) {
        StringBuilder sb = new StringBuilder();
        write(o, sb);
        return sb.toString();
    }

    // 按类型递归写：字符串加引号，数字和布尔原样写，Map 写成对象，列表写成数组
    private static void write(Object o, StringBuilder sb) {
        if (o == null) { sb.append("null"); return; }
        if (o instanceof String) { quote((String) o, sb); return; }
        if (o instanceof Number || o instanceof Boolean) { sb.append(o); return; }
        if (o instanceof Map) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                if (!first) sb.append(',');
                first = false;
                quote(String.valueOf(e.getKey()), sb);
                sb.append(':');
                write(e.getValue(), sb);
            }
            sb.append('}');
            return;
        }
        if (o instanceof Iterable) {
            sb.append('[');
            boolean first = true;
            for (Object item : (Iterable<?>) o) {
                if (!first) sb.append(',');
                first = false;
                write(item, sb);
            }
            sb.append(']');
            return;
        }
        quote(String.valueOf(o), sb);
    }

    // 转义引号、反斜杠和换行，小于 0x20 的控制字符统一写成反斜杠 u 加四位十六进制
    private static void quote(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') sb.append("\\\"");
            else if (c == '\\') sb.append("\\\\");
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '\t') sb.append("\\t");
            else if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
            else sb.append(c);
        }
        sb.append('"');
    }
}
