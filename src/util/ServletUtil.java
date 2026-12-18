package util;

import java.io.IOException;
import java.io.PrintWriter;
import javax.servlet.http.HttpServletResponse;

/**
 * 接口输出工具。
 * 每个 Ajax 接口都要先设编码、再设 Content-Type、再取 Writer，这几步重复太多，
 * 统一收在这里：返回纯文本用 text()，返回 JSON 用 json()。
 */
public final class ServletUtil {

    private ServletUtil() {}

    // 纯文本响应，用于登录、查重这类只回一句话的接口
    public static PrintWriter text(HttpServletResponse resp) throws IOException {
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("text/plain; charset=UTF-8");
        return resp.getWriter();
    }

    // JSON 响应，用于 AI、分类树这类要返回结构化数据的接口
    public static PrintWriter json(HttpServletResponse resp) throws IOException {
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("application/json; charset=UTF-8");
        return resp.getWriter();
    }
}
