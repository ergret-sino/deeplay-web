package service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import util.ApiUtil;
import util.DBUtil;
import util.InputUtil;

/**
 * 植物业务层。
 * 所有对 dbo.plant 的读写都放在这里，Servlet、JSP 和 AI 接口共用同一份实现，
 * 好处是校验规则、查重逻辑和向量生成只有一处，改规则不用到处改。
 */
public final class PlantService {

    // 12 个字段的固定顺序：表单读取、SQL 参数、向量文本拼接都按这个顺序走，不能随意调换
    public static final String[] FIELDS = {"cn_name", "latin_name", "aliases",
            "kingdom", "phylum", "klass", "order", "family", "genus", "species",
            "distribution", "habit"};

    /** 简单结果对象：ok 表示成功，msg 为提示，id 为新增记录编号 */
    public static class Result {
        public boolean ok;
        public String msg;
        public int id;
        Result(boolean ok, String msg, int id) {
            this.ok = ok; this.msg = msg; this.id = id;
        }
        public static Result fail(String msg) { return new Result(false, msg, 0); }
        public static Result done(String msg, int id) { return new Result(true, msg, id); }
    }

    private PlantService() {}

    private static boolean blank(String s) { return s == null || s.trim().isEmpty(); }
    private static String nullIfEmpty(String s) { return blank(s) ? null : s.trim(); }

    /**
 * 校验 12 个字段：中文名、拉丁名必填，拉丁名格式要合法，界到种七级分类都要有值。
 * 返回 null 表示通过，否则返回第一处错误的中文提示。
 */
    public static String validate(String[] v, int selfId) {
        if (v == null || blank(v[0]) || blank(v[1])) return "中文名和拉丁名不能为空";
        if (!InputUtil.isLatinName(v[1])) return "拉丁名只能包含英文字母、空格、连字符和点号，例如 Ginkgo biloba";
        for (int i = 3; i <= 9; i++) if (blank(v[i])) return "界、门、纲、目、科、属、种均不能为空";
        return null;
    }

    /** 首页统计：总数、界、门、纲、目、科、属、种 */
    public static int[] stats() {
        int[] r = new int[8];
        String sql = "SELECT COUNT(*),COUNT(DISTINCT kingdom),COUNT(DISTINCT phylum),"
                + "COUNT(DISTINCT klass),COUNT(DISTINCT [order]),COUNT(DISTINCT family),"
                + "COUNT(DISTINCT genus),COUNT(DISTINCT species) FROM dbo.plant";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) for (int i = 0; i < 8; i++) r[i] = rs.getInt(i + 1);
        } catch (Exception e) { /* 统计失败保留 0，页面显示占位符 */ }
        return r;
    }

    /**
 * 列表检索：关键词和分类条件都是可选的。
 * 关键词同时匹配中文名、拉丁名、俗名、科、属五个字段；分类条件按字段精确等值。
 * 两个条件都不传时返回整表，按 id 排序。
 */
    public static List<String[]> search(String keyword, String taxField, String taxValue, boolean showAll) {
        List<String[]> rows = new ArrayList<String[]>();
        StringBuilder sql = new StringBuilder(
                "SELECT id,cn_name,latin_name,ISNULL(aliases,''),ISNULL(family,''),"
                + "ISNULL(genus,''),ISNULL(distribution,'') FROM dbo.plant WHERE 1=1");
        // 关键词和分类条件都可以不传，两个都空就是查全部
        boolean hasKw = !blank(keyword), hasTax = !blank(taxField) && !blank(taxValue);
        if (hasKw) sql.append(" AND (cn_name LIKE ? OR latin_name LIKE ? OR ISNULL(aliases,'') LIKE ?"
                + " OR family LIKE ? OR genus LIKE ?)");
        if (hasTax) sql.append(" AND [").append(taxField).append("]=?");
        sql.append(" ORDER BY id");
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int idx = 1;
            if (hasKw) for (int k = 0; k < 5; k++) ps.setString(idx++, "%" + keyword.trim() + "%");
            if (hasTax) ps.setString(idx++, taxValue.trim());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(new String[]{
                        String.valueOf(rs.getInt(1)), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7)});
            }
        } catch (Exception e) { throw new RuntimeException("查询失败：" + e.getMessage(), e); }
        return rows;
    }

    /** 按 id 读取 12 字段档案；不存在返回 null */
    public static String[] load(int id) {
        String sql = "SELECT cn_name,latin_name,ISNULL(aliases,''),kingdom,phylum,klass,[order],"
                + "family,genus,species,ISNULL(distribution,''),ISNULL(habit,'') FROM dbo.plant WHERE id=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String[] v = new String[12];
                    for (int i = 0; i < 12; i++) v[i] = rs.getString(i + 1);
                    return v;
                }
            }
        } catch (Exception e) { throw new RuntimeException("读取失败：" + e.getMessage(), e); }
        return null;
    }

    /** 详情页其他植物：同属、同科优先，最多 8 条。每行 {id, 中文名, 关系标签} */
    public static List<String[]> related(String[] d) {
        List<String[]> list = new ArrayList<String[]>();
        if (d == null) return list;
        String sql = "SELECT TOP 8 id,cn_name,genus,family,[order],klass,phylum FROM dbo.plant WHERE id<>? "
                + "ORDER BY CASE WHEN genus=? THEN 0 WHEN family=? THEN 1 WHEN [order]=? THEN 2 "
                + "WHEN klass=? THEN 3 WHEN phylum=? THEN 4 ELSE 5 END, id";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, Integer.parseInt(d[0]));
            ps.setString(2, d[9]); ps.setString(3, d[8]); ps.setString(4, d[7]);
            ps.setString(5, d[6]); ps.setString(6, d[5]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String g = rs.getString(3), f = rs.getString(4), o = rs.getString(5);
                    String k = rs.getString(6), ph = rs.getString(7);
                    String tag = eq(g, d[9]) ? "同属" : eq(f, d[8]) ? "同科" : eq(o, d[7]) ? "同目"
                               : eq(k, d[6]) ? "同纲" : eq(ph, d[5]) ? "同门" : "";
                    list.add(new String[]{String.valueOf(rs.getInt(1)), rs.getString(2), tag});
                }
            }
        } catch (Exception ignore) { }
        return list;
    }

    // 分类值可能带首尾空格，比较前统一 trim
    private static boolean eq(String a, String b) {
        return a != null && b != null && a.trim().equals(b.trim());
    }

    /** 详情展示用完整档案（含 id 与图片路径），p[0]=id，p[1..12]=12 字段，p[13]=image_path */
    public static String[] detail(int id) {
        String sql = "SELECT id,cn_name,latin_name,ISNULL(aliases,''),kingdom,phylum,klass,[order],"
                + "family,genus,species,ISNULL(distribution,''),ISNULL(habit,''),ISNULL(image_path,'') "
                + "FROM dbo.plant WHERE id=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String[] v = new String[14];
                    v[0] = String.valueOf(rs.getInt(1));
                    for (int i = 1; i < 14; i++) v[i] = rs.getString(i + 1);
                    return v;
                }
            }
        } catch (Exception e) { throw new RuntimeException("读取失败：" + e.getMessage(), e); }
        return null;
    }

    /** 中文名或拉丁名是否已被占用。selfId 大于 0 时排除这条记录自己（修改时用） */
    private static boolean duplicate(Connection c, String cn, String latin, int selfId) throws Exception {
        String sql = selfId > 0
                ? "SELECT COUNT(*) FROM dbo.plant WHERE (cn_name=? OR latin_name=?) AND id<>?"
                : "SELECT COUNT(*) FROM dbo.plant WHERE cn_name=? OR latin_name=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, cn); ps.setString(2, latin);
            if (selfId > 0) ps.setInt(3, selfId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1) > 0; }
        }
    }

    /**
 * 新增一株植物。
 * 顺序是：校验字段 -> 查中文名和拉丁名有没有重复 -> 取一个连续编号 -> 插入。
 * 插入时顺带生成向量写进 full_vec，所以新加的植物马上就能被 AI 查询检索到。
 */
    public static Result add(String[] v) {
        // 1. 校验必填项与拉丁名格式
        String err = validate(v, 0);
        if (err != null) return Result.fail(err);
        try (Connection c = DBUtil.getConnection()) {
            // 2. 中文名、拉丁名查重
            if (duplicate(c, v[0], v[1], 0)) return Result.fail("中文名或拉丁名已存在，禁止重复添加");
            // 3. 取连续编号并插入（insert 内部同步生成向量）
            int nextId = nextId(c);
            insert(c, nextId, v);
            return Result.done("添加成功", nextId);
        } catch (Exception e) { return Result.fail("添加失败：" + e.getMessage()); }
    }

    /**
 * 修改一株植物。
 * 校验和查重都要排除这条记录自己，否则一个字都没改也会被判成“已存在”。
 * 改完字段会重新生成向量，保证 AI 检索比的是最新内容。
 */
    public static Result edit(int id, String[] v) {
        // 1. 校验必填项与拉丁名格式
        String err = validate(v, id);
        if (err != null) return Result.fail(err);
        try (Connection c = DBUtil.getConnection()) {
            // 2. 排除自身后查重
            if (duplicate(c, v[0], v[1], id)) return Result.fail("中文名或拉丁名已被其他植物使用");
            // 3. 重新生成向量并更新整行
            String vec = vector(v);
            String sql = "UPDATE dbo.plant SET cn_name=?,latin_name=?,aliases=?,kingdom=?,phylum=?,"
                    + "klass=?,[order]=?,family=?,genus=?,species=?,distribution=?,habit=?,full_vec=? WHERE id=?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < 12; i++) ps.setString(i + 1, nullIfEmpty(v[i]));
                ps.setString(13, vec);
                ps.setInt(14, id);
                ps.executeUpdate();
            }
            return Result.done("修改成功", id);
        } catch (Exception e) { return Result.fail("修改失败：" + e.getMessage()); }
    }

    /**
 * 删除一株植物，并把剩余记录的 id 重排成连续值。
 * 删除和重排放在同一个事务里，任何一步出错都回滚，不会出现编号断档或者删了一半的情况。
 * 图片文件不参与事务，提交成功后由调用方用 imageOf 取到的路径去删。
 */
    public static Result delete(int id) {
        String imagePath = null;
        try (Connection c = DBUtil.getConnection()) {
            c.setAutoCommit(false); // 开启事务，删除与重排要么都成功要么都回滚
            // 1. 先取图片路径（删除后无法再查）
            try (PreparedStatement ps = c.prepareStatement("SELECT image_path FROM dbo.plant WHERE id=?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) imagePath = rs.getString(1); }
            }
            // 2. 删除该植物记录
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM dbo.plant WHERE id=?")) {
                ps.setInt(1, id); ps.executeUpdate();
            }
            // 3. 用窗口函数把剩余编号重排为连续值
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE p SET p.id=t.rn FROM dbo.plant p INNER JOIN "
                    + "(SELECT id,ROW_NUMBER() OVER (ORDER BY id) AS rn FROM dbo.plant) t ON p.id=t.id")) {
                ps.executeUpdate();
            }
            c.commit(); // 4. 提交事务
            return Result.done("删除成功", 0);
        } catch (Exception e) { return Result.fail("删除失败：" + e.getMessage()); }
    }

    /** 删除前取图片路径，供调用方删文件 */
    public static String imageOf(int id) {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT image_path FROM dbo.plant WHERE id=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) return rs.getString(1); }
        } catch (Exception ignore) { }
        return null;
    }

    // 取下一个编号：当前最大 id + 1。删除后会重排编号，所以 id 始终是连续的
    private static int nextId(Connection c) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("SELECT ISNULL(MAX(id),0)+1 FROM dbo.plant");
             ResultSet rs = ps.executeQuery()) {
            rs.next(); return rs.getInt(1);
        }
    }

    // 生成向量：12 个字段拼成档案文本，调云端向量接口，再截到 4 位小数存成字符串
    private static String vector(String[] v) throws Exception {
        return ApiUtil.vectorText(ApiUtil.embed(ApiUtil.fullText(
                v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11])));
    }

    // 插入一行。image_path 先按约定写成 image/拉丁名.jpg，之后上传照片也是同一个名字，直接覆盖
    private static void insert(Connection c, int id, String[] v) throws Exception {
        String sql = "INSERT INTO dbo.plant(id,cn_name,latin_name,aliases,kingdom,phylum,klass,[order],"
                + "family,genus,species,distribution,habit,image_path,full_vec) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            for (int i = 0; i < 12; i++) ps.setString(i + 2, nullIfEmpty(v[i]));
            ps.setString(14, "image/" + v[1].trim() + ".jpg");
            ps.setString(15, vector(v));
            ps.executeUpdate();
        }
    }
}
