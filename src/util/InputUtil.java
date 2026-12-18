package util;

import java.util.regex.Pattern;

/**
 * 拉丁名校验工具。
 * 拉丁名只允许英文字母、空格、连字符和点号，用来挡掉中文、数字和其他特殊字符。
 * 前端的 pattern 校验可以被绕过，所以新增和修改时后端还会用这里再校验一次。
 */
public final class InputUtil {

    // 整串匹配：字母开头，后面可以跟“空格 / 点 / 连字符 + 字母”的重复片段，如 Rosa chinensis var. spontanea
    private static final Pattern LATIN = Pattern.compile("^[A-Za-z]+(?:[ .\\-]+[A-Za-z]+)*$");

    private InputUtil() {}

    // 去掉首尾空格后整串匹配，null 和空串都算不合法
    public static boolean isLatinName(String value) {
        if (value == null) return false;
        String s = value.trim();
        return !s.isEmpty() && LATIN.matcher(s).matches();
    }
}
