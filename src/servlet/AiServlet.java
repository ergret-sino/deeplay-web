package servlet;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import service.PlantService;
import util.ApiUtil;
import util.DBUtil;
import util.InputUtil;
import util.JsonUtil;
import util.ServletUtil;

/**
 * AI 功能接口，映射 /aiAction。
 * 页面用 action 参数指定要做的事，一共五个：
 * query 智能查询、deleteQuery 删除前找候选、addParse 录入前解析描述、
 * addConfirm 确认录入、deleteConfirm 确认删除。
 * 模型在这里只负责把自然语言整理成 JSON 档案，向量化、比对排序、圈候选和写库都由程序完成，
 * 模型不直接碰数据库，这是这一层最重要的一条边界。
 */
public class AiServlet extends HttpServlet {

    /** 兜底阈值：池内第一比全表第一低这么多，就认为分类过滤把对的人挡在了池外 */
    private static final double POOL_SCORE_GAP = 0.05;
    /** 页面一次展示的候选条数 */
    private static final int TOP_N = 3;

    // 查询提示词：先判类群，再按类群补分类层级；名称能确定到哪一级就填到哪一级，宁可少填也不要编
    private static final String QUERY_SYSTEM =
            "你是植物检索助手。把用户描述转换成一条用于向量检索的植物档案 JSON，字段为："
            + "中文名、拉丁名、俗名(数组)、界、门、纲、目、科、属、种、分布地、习性、类群。"
            + "只输出 JSON，不要任何解释文字。\n"
            + "按下面顺序处理：\n"
            + "1. 先判断类群（地衣、苔藓、藻类、蕨类、裸子植物、被子植物之一），写入\"类群\"。\n"
            + "2. 按该类群填写分类层级：能确定到种就填到种，只能确定到科必须填到科，"
            + "只能确定到目就填到目。宁可少填几级，也不要把整段分类留空。\n"
            + "3. 中文名：能确定物种就写物种名；只能确定到属或科时写属名或科名（如\"石蕊属\"），不要留空。\n"
            + "4. 俗名：把描述中的别称、类群俗称都填进去（如\"地衣\"\"驯鹿苔\"）。\n"
            + "5. 分布地、习性：把描述里的地点、颜色、形态、生境原样保留，并按该类群常识适当补全。\n"
            + "6. 只有完全没有任何线索的字段才输出空字符串（俗名输出空数组）。\n"
            + "判断提示：地衣按共生的真菌归类，界为真菌界、门为子囊菌门、纲为茶渍纲、目为茶渍目；"
            + "灰白色、珊瑚状或树枝状丛生、生于高寒山地或冻原的地衣，多为石蕊科石蕊属；"
            + "丝状悬垂、挂在针叶树枝上的地衣，多为梅衣科松萝属。\n"
            + "输出格式严格参照下面样例（键名与类型保持一致）：\n"
            + "{\"中文名\":\"银杏\",\"拉丁名\":\"Ginkgo biloba\",\"俗名\":[\"白果\"],"
            + "\"界\":\"植物界\",\"门\":\"维管植物门\",\"纲\":\"松纲\",\"目\":\"银杏目\","
            + "\"科\":\"银杏科\",\"属\":\"银杏属\",\"种\":\"Ginkgo biloba\","
            + "\"分布地\":\"浙江天目山\",\"习性\":\"落叶乔木，叶扇形，秋季变黄\",\"类群\":\"裸子植物\"}。";

    // 删除提示词：只做定位，描述里没给的字段一律留空，防止模型凭空补出名字导致删错
    private static final String DELETE_SYSTEM =
            "你是植物百科的删除定位助手。把用户描述中要删除的植物转换成 JSON，字段为："
            + "中文名、拉丁名、俗名(数组)、界、门、纲、目、科、属、种、分布地、习性。"
            + "只输出 JSON，不要任何解释文字。"
            + "输出格式严格参照下面样例（键名与类型保持一致）：\n"
            + "{\"中文名\":\"睡莲\",\"拉丁名\":\"Nymphaea tetragona\",\"俗名\":[\"子午莲\"],"
            + "\"界\":\"植物界\",\"门\":\"维管植物门\",\"纲\":\"木兰纲\",\"目\":\"睡莲目\","
            + "\"科\":\"睡莲科\",\"属\":\"睡莲属\",\"种\":\"Nymphaea tetragona\","
            + "\"分布地\":\"我国南北各省\",\"习性\":\"多年生水生草本\"}。\n"
            + "用户描述中没有给出的字段输出空字符串（俗名输出空数组），不要编造。"
            + "名称、分类、分布地、习性都会用于匹配，请尽量完整地把描述中的信息填入对应字段。";

    // 录入提示词：额外要求把缺失字段列进 extra_missing，页面据此提示用户还要补哪几项
    private static final String ADD_SYSTEM =
            "你是植物数据录入助手。把用户的植物描述转换成 JSON，字段为："
            + "中文名、拉丁名、俗名(数组)、界、门、纲、目、科、属、种、分布地、习性、extra_missing(数组)。"
            + "只输出 JSON，不要任何解释文字。"
            + "输出格式严格参照下面样例（键名与类型保持一致）：\n"
            + "{\"中文名\":\"银杏\",\"拉丁名\":\"Ginkgo biloba\",\"俗名\":[\"白果\"],"
            + "\"界\":\"植物界\",\"门\":\"维管植物门\",\"纲\":\"松纲\",\"目\":\"银杏目\","
            + "\"科\":\"银杏科\",\"属\":\"银杏属\",\"种\":\"Ginkgo biloba\","
            + "\"分布地\":\"浙江天目山\",\"习性\":\"落叶乔木，喜光\","
            + "\"extra_missing\":[]}。\n"
            + "用户描述中没有给出的字段输出空字符串（俗名输出空数组），"
            + "不要编造拉丁名和分类，并在 extra_missing 数组中列出缺失的字段名。"
            + "必填字段为：中文名、拉丁名、界、门、纲、目、科、属、种。";

    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String action = req.getParameter("action");
        PrintWriter out = ServletUtil.json(resp);
        try {
            // 智能查询：描述 -> 档案 JSON -> 向量比对 -> 前三名
            if ("query".equals(action)) {
                out.print(JsonUtil.toJson(query(req.getParameter("question"))));
            // 删除第一步：只找候选给用户确认，不真删
            } else if ("deleteQuery".equals(action)) {
                out.print(JsonUtil.toJson(deleteQuery(req.getParameter("question"))));
            // 录入第一步：把描述拆成 12 个字段，返回给页面预填
            } else if ("addParse".equals(action)) {
                out.print(JsonUtil.toJson(addParse(req.getParameter("description"))));
            // 录入第二步：页面确认之后才真正入库
            } else if ("addConfirm".equals(action)) {
                out.print(JsonUtil.toJson(addConfirm(req)));
            // 删除第二步：确认之后删记录、重排编号、删图片
            } else if ("deleteConfirm".equals(action)) {
                out.print(JsonUtil.toJson(deleteConfirm(req.getParameter("id"))));
            } else {
                out.print(JsonUtil.toJson(fail("未知操作：" + action)));
            }
        } catch (Exception e) {
            e.printStackTrace();
            out.print(JsonUtil.toJson(fail("处理失败：" + e.getMessage())));
        }
    }

    /**
     * 智能查询。
     * 先用模型把描述抽成档案 JSON，再拼成和库里 full_vec 同格式的文本去做向量比对。
     * 抽不出分类信息时（模型失败，或者只给到类群），退回用原始描述检索，
     * 同时把 fallback 置为 true，页面据此提示“按原文检索”。
     */
    private Map<String, Object> query(String question) throws Exception {
        if (blank(question)) return fail("对话输入不能为空");
        String q = question.trim();
        Map<String, Object> rec = extractProfile(QUERY_SYSTEM, q);
        boolean fallback = rec == null || taxonomyText(rec).isEmpty();
        String full = rec == null ? q : buildQueryText(rec, q);
        if (full == null) { full = q; fallback = true; }

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        result.put("fallback", fallback);
        result.put("queryText", full);
        result.put("results", searchTop3(full, rec));
        return result;
    }

    /** 三个 AI 功能共用：把用户文本强制转成档案 JSON；失败返回 null */
    private static Map<String, Object> extractProfile(String system, String text) {
        try {
            return JsonUtil.parseObj(ApiUtil.extractJson(ApiUtil.chat(system, text)));
        } catch (Exception e) {
            System.err.println("[AiServlet] 档案提取失败，改用原始描述：" + e.getMessage());
            return null;
        }
    }

    /** 三个 AI 功能共用：从档案 JSON 拼出与 full_vec 同格式的文本；空字段整段省略 */
    private static String profileText(Map<String, Object> rec) {
        String aliases = "";
        List<Object> al = JsonUtil.arr(rec, "俗名");
        if (al != null && !al.isEmpty()) {
            aliases = JsonUtil.join(al, "、");
        } else {
            String raw = JsonUtil.str(rec, "俗名");
            aliases = (raw == null || "[]".equals(raw.trim())) ? "" : raw;
        }

        StringBuilder sb = new StringBuilder();
        append(sb, "中文名", JsonUtil.str(rec, "中文名"));
        append(sb, "拉丁名", JsonUtil.str(rec, "拉丁名"));
        append(sb, "俗名", aliases);
        append(sb, "分类", taxonomyText(rec));
        append(sb, "分布地", JsonUtil.str(rec, "分布地"));
        append(sb, "习性", JsonUtil.str(rec, "习性"));
        return sb.length() == 0 ? null : sb.toString();
    }

    /** 界门纲目科属种按非空值拼接；全空返回空串 */
    private static String taxonomyText(Map<String, Object> rec) {
        String[] tax = {
            JsonUtil.str(rec, "界"), JsonUtil.str(rec, "门"), JsonUtil.str(rec, "纲"),
            JsonUtil.str(rec, "目"), JsonUtil.str(rec, "科"), JsonUtil.str(rec, "属"),
            JsonUtil.str(rec, "种")
        };
        StringBuilder sb = new StringBuilder();
        for (String s : tax) {
            if (blank(s)) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(s.trim());
        }
        return sb.toString();
    }

    // 拼“标签：值”，值为空直接跳过，避免出现“科：”这种空段落
    private static void append(StringBuilder sb, String label, String value) {
        if (blank(value)) return;
        if (sb.length() > 0) sb.append("；");
        sb.append(label).append('：').append(value.trim());
    }

    /**
     * 查询专用：分类能填出层级就用档案文本；只剩类群时用「原始描述 + 类群」，
     * 避免拿空标签模板去比对（实测会把无关植物排到前面）。
     */
    private static String buildQueryText(Map<String, Object> rec, String q) {
        if (rec == null) return q;
        if (!taxonomyText(rec).isEmpty()) {
            String text = profileText(rec);
            if (text != null) return text;
        }
        String group = JsonUtil.str(rec, "类群");
        return blank(group) ? q : q + "；类群：" + group.trim();
    }

    /**
     * 查询与删除共用：把文本向量化后与全表 full_vec 比对，返回 top3。
     * rec 非空时先按分类层级圈定候选（查询），删除传 null 不做过滤。
     */
    private static List<Map<String, Object>> searchTop3(String full, Map<String, Object> rec)
            throws Exception {
        // 查询文本只向量化一次，后面和表里每一行的向量比余弦相似度
        double[] qv = ApiUtil.embed(full);
        List<Row> rows = new ArrayList<Row>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT id, cn_name, latin_name, full_vec, kingdom, phylum, klass, family "
                     + "FROM dbo.plant");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                double[] v = ApiUtil.parseVector(rs.getString("full_vec"));
                if (v == null) continue;
                Row r = new Row();
                r.id = rs.getInt("id");
                r.cn = rs.getString("cn_name");
                r.latin = rs.getString("latin_name");
                r.kingdom = rs.getString("kingdom");
                r.phylum = rs.getString("phylum");
                r.klass = rs.getString("klass");
                r.family = rs.getString("family");
                r.score = ApiUtil.cosine(qv, v);
                rows.add(r);
            }
        }

        // 先按分类圈出候选池，池内和全表都排一次序，后面兜底时要用到两边第一名
        List<Row> pool = pickPool(rows, rec);
        sortDesc(rows);
        sortDesc(pool);
        // 查询才做兜底；删除传 rec=null，pool 就是全表
        if (rec != null) pool = applyPool(pool, rows);
        sortDesc(pool);

        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < Math.min(TOP_N, pool.size()); i++) {
            Row r = pool.get(i);
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("id", r.id);
            row.put("cn_name", r.cn);
            row.put("latin_name", r.latin);
            row.put("score", Math.round(r.score * 10000) / 10000.0);
            out.add(row);
        }
        return out;
    }

    /** 候选行，含分类字段用于类群过滤 */
    private static class Row {
        int id;
        String cn, latin, kingdom, phylum, klass, family;
        double score;
    }

    /**
     * 类群圈定候选：从最深(科)到最浅(界)找第一个能命中 2 条以上且不足全量的层级。
     * 层级值来自模型抽取的分类字段，不需要额外映射表；新录入的植物只要分类填对就自动落入。
     */
    private static List<Row> pickPool(List<Row> rows, Map<String, Object> rec) {
        if (rec == null || rows.isEmpty()) return rows;
        String[] values = {
            JsonUtil.str(rec, "科"), JsonUtil.str(rec, "纲"),
            JsonUtil.str(rec, "门"), JsonUtil.str(rec, "界")
        };
        for (int i = 0; i < values.length; i++) {
            if (blank(values[i])) continue;
            List<Row> sub = new ArrayList<Row>();
            String v = values[i].trim();
            for (Row r : rows) {
                String own = i == 0 ? r.family : i == 1 ? r.klass : i == 2 ? r.phylum : r.kingdom;
                if (own != null && own.trim().equals(v)) sub.add(r);
            }
            if (sub.size() >= 2 && sub.size() < rows.size()) return sub;
        }

        // 模型没给出界时，仅对"地衣"做一次硬常识兜底（其余类群映射不可靠，宁可不过滤）
        String kingdom = kingdomOfGroup(JsonUtil.str(rec, "类群"));
        if (!blank(kingdom)) {
            List<Row> sub = new ArrayList<Row>();
            for (Row r : rows) {
                if (r.kingdom != null && r.kingdom.trim().equals(kingdom)) sub.add(r);
            }
            if (sub.size() >= 2) return sub;
        }
        return rows;
    }

    // 类群到界的映射只保留“地衣 -> 真菌界”这一条；其余类群映射容易出错，宁可不映射
    private static String kingdomOfGroup(String group) {
        if (blank(group)) return null;
        String g = group.trim();
        if (g.contains("地衣")) return "真菌界";
        return null;
    }

    /**
     * 分类过滤的兜底：三层级圈出的池只在"可信"时才用。
     * 1) 池内第一比全表第一低 0.05 以上 —— 说明对的人被挡在池外，整池作废回退全表；
     * 2) 池内不足 3 条 —— 过滤太狠（如库里该科只有 2 条），按全表顺序补满，避免页面只显示 2 条；
     * 3) 正常情况（池内第一就是全表第一，差值恒为 0）保持过滤不变。
     */
    private static List<Row> applyPool(List<Row> pool, List<Row> rows) {
        if (pool.isEmpty()) return rows;
        if (pool.get(0).score < rows.get(0).score - POOL_SCORE_GAP) return rows;
        if (pool.size() >= TOP_N) return pool;

        List<Row> merged = new ArrayList<Row>(pool);
        HashSet<Integer> seen = new HashSet<Integer>();
        for (Row r : merged) seen.add(r.id);
        for (Row r : rows) {
            if (merged.size() >= TOP_N) break;
            if (seen.add(r.id)) merged.add(r);
        }
        return merged;
    }

    // 按相似度从高到低排，排完第一个就是最像的
    private static void sortDesc(List<Row> list) {
        list.sort(new Comparator<Row>() {
            public int compare(Row a, Row b) {
                return Double.compare(b.score, a.score);
            }
        });
    }

    /**
     * 删除第一步：把描述转成档案文本，和全表比对取前三名给用户确认。
     * 这里不做分类过滤（searchTop3 传 null）：删错的代价比查偏大，宁可多列几个候选。
     */
    private Map<String, Object> deleteQuery(String question) throws Exception {
        if (blank(question)) return fail("对话输入不能为空");
        String q = question.trim();
        Map<String, Object> rec = extractProfile(DELETE_SYSTEM, q);
        boolean fallback = rec == null;
        String full = fallback ? q : profileText(rec);
        if (full == null) { full = q; fallback = true; }

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        result.put("fallback", fallback);
        result.put("record", rec == null ? new LinkedHashMap<String, Object>() : rec);
        result.put("queryText", full);
        result.put("results", searchTop3(full, null));
        return result;
    }

    /**
     * 录入第一步：描述转成字段 JSON，同时把模型标出的缺失字段一起返回，页面据此标红提示。
     * 这一步不写库，用户还可以在页面上改。
     */
    private Map<String, Object> addParse(String description) throws Exception {
        if (blank(description)) return fail("描述内容不能为空");
        Map<String, Object> record = extractProfile(ADD_SYSTEM, description.trim());
        if (record == null) return fail("信息整理失败，请稍后重试");
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        result.put("record", record);
        List<Object> missing = JsonUtil.arr(record, "extra_missing");
        result.put("missing", missing == null ? new ArrayList<Object>() : missing);
        return result;
    }

    // 录入第二步：按 FIELDS 顺序读 12 个字段，交给 PlantService.add 统一做校验、查重和入库
    private Map<String, Object> addConfirm(HttpServletRequest req) {
        String[] v = new String[PlantService.FIELDS.length];
        for (int i = 0; i < v.length; i++) {
            String s = req.getParameter(PlantService.FIELDS[i]);
            v[i] = s == null ? "" : s.trim();
        }
        PlantService.Result r = PlantService.add(v);
        if (!r.ok) return fail(r.msg);
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("ok", true);
        result.put("id", r.id);
        result.put("message", "添加成功，编号 " + r.id);
        return result;
    }

    /**
     * 删除第二步：先记下图片路径，再删数据库（PlantService.delete 里带事务和编号重排），
     * 库删成功之后才删图片文件。图片删不掉只提示，不影响数据一致性。
     */
    private Map<String, Object> deleteConfirm(String idStr) {
        if (blank(idStr)) return fail("未指定要删除的植物");
        int id;
        try { id = Integer.parseInt(idStr.trim()); }
        catch (NumberFormatException e) { return fail("编号格式错误"); }
        String imagePath = PlantService.imageOf(id);
        PlantService.Result r = PlantService.delete(id);
        if (!r.ok) return fail(r.msg);
        if (imagePath != null && !imagePath.trim().isEmpty()) {
            String fileName = imagePath.substring(imagePath.lastIndexOf('/') + 1);
            File file = new File(getServletContext().getRealPath("/image/" + fileName));
            if (file.exists() && !file.delete()) return ok("删除成功，但图片文件未能删除：" + file.getAbsolutePath());
        }
        return ok("删除成功，编号已自动重排");
    }

    // 下面三个小工具：判空，以及统一构造失败/成功的结果 Map
    private static boolean blank(String s) { return s == null || s.trim().isEmpty(); }
    private static Map<String, Object> fail(String msg) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("ok", false);
        m.put("message", msg);
        return m;
    }
    private static Map<String, Object> ok(String msg) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("ok", true);
        m.put("message", msg);
        return m;
    }
}
