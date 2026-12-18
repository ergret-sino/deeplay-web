package servlet;

import util.DBUtil;
import util.ImageStore;
import util.JsonUtil;
import util.ServletUtil;

import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 图片上传接口，映射 /plant/imageUpload。
 * 两个页面共用这一个地址：
 * 1. 详情页只传 id，文件名由后端按 id 查出拉丁名再拼，防止前端指定任意路径；
 * 2. 新增页传 latin，照片先按拉丁名存盘，等表单提交入库时再写 image_path。
 * 上传的内容统一转成 JPG，同名直接覆盖，所以每株植物始终只有一张图。
 */
// 限制单张图片 10MB、整个请求 12MB，超了容器直接拒绝，不会进到方法里
@MultipartConfig(maxFileSize = 10 * 1024 * 1024L, maxRequestSize = 12 * 1024 * 1024L)
public class ImageUploadServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        PrintWriter out = ServletUtil.json(resp);

        Map<String, Object> r = new LinkedHashMap<String, Object>();
        try {
            String idStr = req.getParameter("id");
            String latin = req.getParameter("latin");

            // 详情页模式：拉丁名由服务端按 id 查库得到，避免前端伪造
            if (latin == null && idStr != null && idStr.matches("\\d+")) {
                try (Connection conn = DBUtil.getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                             "SELECT latin_name FROM dbo.plant WHERE id=?")) {
                    ps.setInt(1, Integer.parseInt(idStr));
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) latin = rs.getString(1);
                    }
                }
            }
            if (latin == null || latin.trim().isEmpty()) {
                r.put("ok", false);
                r.put("message", "请先填写拉丁名（照片将自动按拉丁名命名）");
                out.print(JsonUtil.toJson(r));
                return;
            }

            // 取表单里 name=file 的文件项
            Part part = req.getPart("file");
            if (part == null || part.getSize() == 0) {
                r.put("ok", false);
                r.put("message", "没有收到图片文件");
                out.print(JsonUtil.toJson(r));
                return;
            }
            // 先按 MIME 类型挡一层，真正的格式在 ImageIO 解码时还会再判断一次
            String ct = part.getContentType();
            if (ct == null || !ct.toLowerCase().startsWith("image/")) {
                r.put("ok", false);
                r.put("message", "请拖入图片文件（jpg / png / gif / bmp）");
                out.print(JsonUtil.toJson(r));
                return;
            }
            String fileName = ImageStore.fileName(latin.trim());
            if (fileName == null) {
                r.put("ok", false);
                r.put("message", "拉丁名不合法，无法作为文件名");
                out.print(JsonUtil.toJson(r));
                return;
            }

            List<File> dirs = ImageStore.imageDirs(getServletContext());
            if (dirs.isEmpty()) {
                r.put("ok", false);
                r.put("message", "服务器 image 目录不可用");
                out.print(JsonUtil.toJson(r));
                return;
            }

            InputStream in = part.getInputStream();
            try { ImageStore.saveJpg(in, fileName, dirs); }
            finally { in.close(); }

            // 详情页模式：把数据库路径同步成实际文件名（与新增页的自动命名规则一致）
            if (idStr != null && idStr.matches("\\d+")) {
                try (Connection conn = DBUtil.getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                             "UPDATE dbo.plant SET image_path=? WHERE id=?")) {
                    ps.setString(1, "image/" + fileName);
                    ps.setInt(2, Integer.parseInt(idStr));
                    ps.executeUpdate();
                }
            }

            List<String> saved = new ArrayList<String>();
            for (File d : dirs) saved.add(d.getAbsolutePath());
            r.put("ok", true);
            r.put("fileName", fileName);
            r.put("path", "image/" + fileName);
            r.put("savedTo", saved);
            r.put("message", "照片已导入，自动命名为 " + fileName);
        } catch (Exception e) {
            r.put("ok", false);
            r.put("message", "上传失败：" + e.getMessage());
        }
        out.print(JsonUtil.toJson(r));
    }
}
