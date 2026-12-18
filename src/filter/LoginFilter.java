package filter;

import java.io.IOException;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * 登录过滤器，在 web.xml 里配置拦截 /plant/*、/ai/* 以及几个 Servlet 地址。
 * 请求进来先看 Session 里有没有登录用户：
 * 有就放行；没有的话，普通页面请求跳登录页，Ajax 请求返回 NOT_LOGIN 让前端自己处理。
 */
public class LoginFilter implements Filter {

    public void init(FilterConfig config) throws ServletException {}

    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        req.setCharacterEncoding("UTF-8");

        // 取现有会话，没有也不新建，避免给匿名请求创建空 Session
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute("user") != null) {
            chain.doFilter(request, response);
            return;
        }

        // Ajax 请求不能直接重定向，否则前端会把整个登录页 HTML 当成返回数据
        boolean ajax = "XMLHttpRequest".equals(req.getHeader("X-Requested-With"));
        resp.setCharacterEncoding("UTF-8");
        if (ajax) {
            resp.setContentType("text/plain; charset=UTF-8");
            // 前端收到这个标记后自己跳登录页
            resp.getWriter().print("NOT_LOGIN");
        } else {
            resp.sendRedirect(req.getContextPath() + "/login.jsp");
        }
    }

    public void destroy() {}
}
