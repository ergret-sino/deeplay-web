package servlet;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import util.DBUtil;
import util.ServletUtil;

/**
 * 登录校验接口，映射 /loginCheck。
 * login.jsp 用 Ajax 提交用户名和密码，这里到 user 表核对，
 * 通过之后把用户名写进 Session，返回纯文本给前端判断结果。
 */
public class LoginCheckServlet extends HttpServlet {

    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        // 1. 取用户名、密码
        String username = req.getParameter("username");
        String password = req.getParameter("password");
        PrintWriter out = ServletUtil.text(resp);
        if (username == null || password == null) { out.print("用户名或密码错误"); return; }
        // 2. 用 PreparedStatement 按用户名查询并比对密码
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT password FROM dbo.[user] WHERE username=?")) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) { out.print("用户名不存在"); return; }
                // 密码目前是明文比对，课程设计范围内这样处理，正式环境应该用加盐哈希
                if (!password.equals(rs.getString("password"))) { out.print("密码错误"); return; }
            }
            // 3. 校验通过，把用户名写入 Session，供 Filter 和页面读取
            HttpSession session = req.getSession(true);
            session.setAttribute("user", username.trim());
            out.print("登录成功");
        } catch (Exception e) {
            out.print("登录失败：" + e.getMessage());
        }
    }

    // 前端如果用了 GET 提交，也转到同一个处理逻辑
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        doPost(req, resp);
    }
}
