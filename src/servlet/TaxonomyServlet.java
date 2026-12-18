package servlet;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import util.DBUtil;
import util.JsonUtil;
import util.ServletUtil;

/**
 * 分类数据接口，映射 /taxonomyData。有两种用法：
 * 1. action=tree：一次返回完整的界、门、纲、目、科、属分类树，
 *    每个节点带着自己下面的植物，分类浏览页点节点就能直接出列表；
 * 2. 带 field（可选 parentField、parentValue）：返回该字段的去重值，
 *    页面用它做级联下拉，选完上级再拉下一级。
 */
public class TaxonomyServlet extends HttpServlet {

    // 分类树的层级顺序，同时兼作字段白名单：不在这个数组里的字段一律拒绝
    private static final String[] FIELDS = {"kingdom", "phylum", "klass", "order", "family", "genus"};

    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        PrintWriter out = ServletUtil.json(resp);

        if ("tree".equals(req.getParameter("action"))) {
            try {
                out.print(JsonUtil.toJson(buildTree()));
            } catch (Exception e) {
                out.print(JsonUtil.toJson(result("查询失败：" + e.getMessage())));
            }
            return;
        }

        String field = req.getParameter("field");
        String parentField = req.getParameter("parentField");
        String parentValue = req.getParameter("parentValue");
        if (!valid(field)) { out.print(JsonUtil.toJson(result("错误：未知分类字段"))); return; }

        // 字段名是拼进 SQL 的，所以前面必须过白名单；值一律用 ? 占位，防止注入
        StringBuilder sql = new StringBuilder("SELECT DISTINCT [" + field + "] FROM dbo.plant WHERE 1=1");
        if (valid(parentField) && parentValue != null && !parentValue.trim().isEmpty()) {
            sql.append(" AND [").append(parentField).append("]=?");
        }
        sql.append(" ORDER BY [").append(field).append("]");

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (valid(parentField) && parentValue != null && !parentValue.trim().isEmpty()) {
                ps.setString(1, parentValue.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<Object> values = new ArrayList<Object>();
                while (rs.next()) values.add(rs.getString(1));
                Map<String, Object> map = new LinkedHashMap<String, Object>();
                map.put("values", values);
                out.print(JsonUtil.toJson(map));
            }
        } catch (Exception e) {
            out.print(JsonUtil.toJson(result("查询失败：" + e.getMessage())));
        }
    }

    /** 一次性返回完整分类树：每个节点带上该节点下的所有植物，供左侧树点选即出结果 */
    private Map<String, Object> buildTree() throws Exception {
        List<Map<String, Object>> all = new ArrayList<Map<String, Object>>();
        Map<String, Map<String, Object>> roots = new TreeMap<String, Map<String, Object>>();

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT id, cn_name, latin_name, family, kingdom, phylum, klass, [order], genus "
                     + "FROM dbo.plant ORDER BY kingdom, phylum, klass, [order], family, genus, cn_name");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> plant = new LinkedHashMap<String, Object>();
                plant.put("id", rs.getInt("id"));
                plant.put("cn_name", rs.getString("cn_name"));
                plant.put("latin_name", rs.getString("latin_name"));
                plant.put("family", rs.getString("family"));
                all.add(plant);

                // 一条记录从界一路走到属，每一级都挂到上一级的 children 里，节点自然形成树
                Map<String, Map<String, Object>> siblings = roots;
                for (String field : FIELDS) {
                    String name = trimToNull(rs.getString(field));
                    if (name == null) continue;
                    Map<String, Object> node = siblings.get(name);
                    if (node == null) {
                        node = new LinkedHashMap<String, Object>();
                        node.put("name", name);
                        node.put("plants", new ArrayList<Map<String, Object>>());
                        node.put("children", new TreeMap<String, Map<String, Object>>());
                        siblings.put(name, node);
                    }
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> nodePlants =
                            (List<Map<String, Object>>) node.get("plants");
                    nodePlants.add(plant);
                    @SuppressWarnings("unchecked")
                    Map<String, Map<String, Object>> children =
                            (Map<String, Map<String, Object>>) node.get("children");
                    siblings = children;
                }
            }
        }

        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("tree", toNodeList(roots));
        data.put("all", all);
        return data;
    }

    @SuppressWarnings("unchecked")
    // 把嵌套的 TreeMap 转成前端好用的数组：节点带 name、count、plants 和 children
    private static List<Object> toNodeList(Map<String, Map<String, Object>> map) {
        List<Object> list = new ArrayList<Object>();
        for (Map.Entry<String, Map<String, Object>> e : map.entrySet()) {
            Map<String, Object> node = e.getValue();
            List<Map<String, Object>> plants = (List<Map<String, Object>>) node.get("plants");
            Map<String, Map<String, Object>> childrenMap =
                    (Map<String, Map<String, Object>>) node.get("children");

            Map<String, Object> out = new LinkedHashMap<String, Object>();
            out.put("name", node.get("name"));
            out.put("count", plants.size());
            out.put("plants", plants);
            out.put("children", toNodeList(childrenMap));
            list.add(out);
        }
        return list;
    }

    // 空串当 null，分类树里就不会冒出空名字的节点
    private static String trimToNull(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        return s.trim();
    }

    // 字段白名单校验，只允许六个分类字段
    private static boolean valid(String field) {
        if (field == null) return false;
        for (String f : FIELDS) if (f.equals(field)) return true;
        return false;
    }

    // 统一错误返回：只有 error 一个字段，前端看到 error 就显示提示
    private static Map<String, Object> result(String msg) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("error", msg);
        return map;
    }
}
