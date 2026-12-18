package servlet;

import java.io.IOException;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import service.PlantService;
import service.PlantService.Result;
import util.ImageStore;

/**
 * 植物写操作的统一入口，映射 /plantAction。
 * 页面用隐藏域 op 区分三种操作：add 新增、edit 修改、delete 删除。
 * 这里只负责读表单参数、调 PlantService、把提示放进 Session 再跳转，
 * 校验、查重、SQL 和事务都不在这个类里。
 */
public class PlantActionServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String op = req.getParameter("op");
        Result r;
        String back = "plant/plant_list.jsp";

        // 新增：成功跳详情页；失败回新增页，并把已填内容带回去
        if ("add".equals(op)) {
            r = PlantService.add(fields(req));
            back = r.ok ? "plant/plant_detail.jsp?id=" + r.id : "plant/plant_add.jsp";
            if (!r.ok) remember(req, fields(req));
        // 修改：成功失败都回编辑页，页面顶部显示提示
        } else if ("edit".equals(op)) {
            int id = parseInt(req.getParameter("id"));
            r = PlantService.edit(id, fields(req));
            back = "plant/plant_edit.jsp?id=" + id;
            if (!r.ok) remember(req, fields(req));
        // 删除：先取图片路径，数据库删除成功后再删磁盘文件
        } else if ("delete".equals(op)) {
            int id = parseInt(req.getParameter("id"));
            String imagePath = PlantService.imageOf(id);
            r = PlantService.delete(id);
            if (r.ok && imagePath != null && !imagePath.trim().isEmpty()) {
                ImageStore.delete(imagePath, ImageStore.imageDirs(getServletContext()));
            }
            back = "plant/plant_list.jsp";
        } else {
            r = Result.fail("未知操作");
        }

        // 提示放进 Session，由 flash.jsp 取出来显示后立即清除，刷新不会重复弹
        req.getSession().setAttribute("listMsg", r.msg);
        req.getSession().setAttribute("listMsgOk", Boolean.valueOf(r.ok));
        resp.sendRedirect(req.getContextPath() + "/" + back);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        doPost(req, resp);
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return -1; }
    }

    /** 读取 12 个表单字段 */
    // 按 PlantService.FIELDS 的顺序读取 12 个表单字段，空值统一成空串
    private static String[] fields(HttpServletRequest req) {
        String[] v = new String[12];
        for (int i = 0; i < 12; i++) {
            String s = req.getParameter(PlantService.FIELDS[i]);
            v[i] = s == null ? "" : s.trim();
        }
        return v;
    }

    /** 失败时把已填内容带回表单，避免用户重填 */
    private static void remember(HttpServletRequest req, String[] v) {
        req.getSession().setAttribute("formValues", v);
    }
}
