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
 * 注册相关接口，映射 /registerCheck。
 * GET：注册页用户名输入框失焦时调用，检查用户名是否已被占用；
 * POST：正式提交注册，会再查一次重，然后写入 user 表。
 * 两种请求都要查重，所以把查重逻辑抽成了下面的 exists 方法。
 */
public class RegisterCheckServlet extends HttpServlet {

    // 失焦查重：只查用户名是否存在，不写库
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String username = req.getParameter("username");
        PrintWriter out = ServletUtil.text(resp);
        if (username == null || username.trim().isEmpty()) {
            out.print("用户名不能为空");
            return;
        }
        try (Connection conn = DBUtil.getConnection()) {
            boolean exists = exists(conn, username.trim());
            out.print(exists ? "用户名已存在" : "用户名可用");
        } catch (Exception e) {
            out.print("查询失败：" + e.getMessage());
        }
    }

    // 正式注册：先再查一次重（防止并发注册同名），再插入新用户
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String username = req.getParameter("username");
        String password = req.getParameter("password");
        PrintWriter out = ServletUtil.text(resp);
        if (username == null || username.trim().isEmpty() || password == null || password.isEmpty()) {
            out.print("用户名和密码不能为空");
            return;
        }
        try (Connection conn = DBUtil.getConnection()) {
            // 1. 再次查重，防止并发注册同名账号
            if (exists(conn, username.trim())) {
                out.print("注册失败：用户名已存在");
                return;
            }
            // 2. 写入新用户
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO dbo.[user](username,password) VALUES(?,?)")) {
                ps.setString(1, username.trim());
                ps.setString(2, password);
                ps.executeUpdate();
            }
            out.print("注册成功");
        } catch (Exception e) {
            out.print("注册失败：" + e.getMessage());
        }
    }

    /** 按用户名统计是否已存在，GET 查重与 POST 注册共用 */
    private static boolean exists(Connection conn, String username) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM dbo.[user] WHERE username=?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }
}
