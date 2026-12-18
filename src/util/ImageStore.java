package util;

import javax.imageio.ImageIO;
import javax.servlet.ServletContext;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 图片存储工具。
 * 约定每株植物一张照片，文件名用拉丁名，例如 Ginkgo biloba.jpg，和数据库里的记录一一对应。
 * 这里负责把拉丁名转成合法文件名、把上传的图片统一转成白底 JPG 保存，
 * 以及删除植物时把对应的图片文件一起删掉。
 */
public final class ImageStore {

    private ImageStore() { }

    /** 拉丁名 -> 合法文件名：替换 Windows 非法字符，去掉 .. 防止路径穿越，超长截断到 120 个字符 */
    public static String safeName(String latin) {
        if (latin == null) return null;
        String s = latin.trim()
                .replace("\\", "_").replace("/", "_")
                .replace(":", "_").replace("*", "_").replace("?", "_")
                .replace("\"", "_").replace("<", "_").replace(">", "_")
                .replace("|", "_").replace("\r", "_").replace("\n", "_")
                .replace("..", "_");
        s = s.trim();
        if (s.isEmpty() || s.equals(".")) return null;
        if (s.length() > 120) s = s.substring(0, 120);
        return s;
    }

    /** 拉丁名 -> 图片文件名（固定 .jpg，与原有 20 张图一致） */
    public static String fileName(String latin) {
        String s = safeName(latin);
        return s == null ? null : s + ".jpg";
    }

    /** 拉丁名 -> 数据库 image_path 值 */
    public static String dbPath(String latin) {
        String f = fileName(latin);
        return f == null ? null : "image/" + f;
    }

    /**
     * 返回要写入的图片目录，去重后可能有 0~2 个：
     * 一个是 Tomcat 运行目录下的 image，保证刚上传就能访问；
     * 一个是源码目录 web/image，保证重新部署后图片还在。
     */
    public static List<File> imageDirs(ServletContext app) {
        Map<String, File> map = new LinkedHashMap<String, File>();
        String real = app.getRealPath("/image/");
        if (real != null) {
            File run = new File(real);
            if (!run.exists()) run.mkdirs();
            if (run.isDirectory()) map.put(key(run), run);
        }
        String rootStr = app.getRealPath("/");
        if (rootStr != null) {
            File cur = new File(rootStr).getAbsoluteFile();
            // 从部署路径向上找项目的 web/image
            for (int i = 0; i < 6 && cur != null; i++) {
                File cand = new File(cur, "web" + File.separator + "image");
                if (cand.isDirectory()) { map.put(key(cand), cand); break; }
                cur = cur.getParentFile();
            }
        }
        return new ArrayList<File>(map.values());
    }

    private static String key(File f) {
        try { return f.getCanonicalPath().toLowerCase(); }
        catch (Exception e) { return f.getAbsolutePath().toLowerCase(); }
    }

    /**
     * 把上传的图片统一转存成 JPG，写到每个目录下。
     * 先用白底画一张再贴原图，否则 PNG 的透明区域转 JPG 会变成黑块。
     */
    public static void saveJpg(InputStream in, String fileName, List<File> dirs) throws Exception {
        BufferedImage src = ImageIO.read(in);
        if (src == null) throw new Exception("文件不是可识别的图片（支持 jpg/png/gif/bmp）");
        BufferedImage flat = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = flat.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, flat.getWidth(), flat.getHeight());
        g.drawImage(src, 0, 0, null);
        g.dispose();
        for (File dir : dirs) {
            if (!dir.exists()) dir.mkdirs();
            FileOutputStream out = new FileOutputStream(new File(dir, fileName));
            try { ImageIO.write(flat, "jpg", out); }
            finally { out.close(); }
        }
    }

    /** 删除植物时，把所有目录下的同名图片一并删除 */
    public static int delete(String imagePath, List<File> dirs) {
        if (imagePath == null || imagePath.trim().isEmpty() || dirs == null) return 0;
        String f = imagePath.replace("\\", "/");
        f = f.substring(f.lastIndexOf('/') + 1);
        if (f.isEmpty() || f.contains("..")) return 0;
        int n = 0;
        for (File dir : dirs) {
            File target = new File(dir, f);
            if (target.exists() && target.delete()) n++;
        }
        return n;
    }
}
