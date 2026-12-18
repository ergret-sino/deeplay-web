package util;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 模型接口工具。
 * 两个模型都通过云端 API 调用，不需要本地装任何东西：
 * chat 调 DeepSeek，把用户的一句话整理成 JSON；
 * embed 调硅基流动的 bge-m3，把文本转成 1024 维向量；
 * 另外提供余弦相似度计算，以及向量在 double[] 和字符串之间的转换。
 * 别人拿到项目后，只需要在下面填两个密钥就能跑，接口地址和模型名一般不用动。
 */
public final class ApiUtil {

    /* ========== 只需要改下面两个密钥，其他都不用动 ========== */

    // 1) DeepSeek 对话密钥：https://platform.deepseek.com 申请，形如 sk-xxxx
    private static final String DEEPSEEK_KEY = "";

    // 2) 向量服务密钥：https://cloud.siliconflow.cn 申请，形如 sk-xxxx
    private static final String EMBED_KEY = "";

    /* ======================================================== */

    // 不想把密钥写进代码，也可以设置环境变量 DEEPSEEK_API_KEY / SILICONFLOW_API_KEY，上面留空时自动读取

    private static final String DEEPSEEK_URL = "https://api.deepseek.com/chat/completions";
    // 官方模型名是 deepseek-chat；如果用的是第三方中转，按服务商给的模型名改这一行
    private static final String DEEPSEEK_MODEL = "deepseek-chat";

    private static final String EMBED_URL = "https://api.siliconflow.cn/v1/embeddings";
    // bge-m3 输出 1024 维，和库里 full_vec 的维度一致；换别的向量模型必须先确认维度，否则相似度算不对
    private static final String EMBED_MODEL = "BAAI/bge-m3";
    /** 4 位小数足够保持余弦排序，比 6 位省约 30% 存储 */
    private static final int VECTOR_DECIMALS = 4;

    private ApiUtil() {}

    // 优先用代码里填的密钥，没填就读同名环境变量
    private static String secret(String codeValue, String envName) {
        if (codeValue != null && !codeValue.trim().isEmpty()) return codeValue.trim();
        String v = System.getenv(envName);
        return v == null ? "" : v.trim();
    }

    /** 调用 DeepSeek 并返回 JSON 文本 */
    public static String chat(String systemPrompt, String userPrompt) throws Exception {
        String apiKey = secret(DEEPSEEK_KEY, "DEEPSEEK_API_KEY");
        if (apiKey.isEmpty()) {
            throw new Exception("未配置 DeepSeek 密钥：请在 ApiUtil 顶部的 DEEPSEEK_KEY 里填写");
        }
        Map<String, Object> sys = new LinkedHashMap<String, Object>();
        sys.put("role", "system");
        sys.put("content", systemPrompt);
        Map<String, Object> usr = new LinkedHashMap<String, Object>();
        usr.put("role", "user");
        usr.put("content", userPrompt);
        List<Object> messages = new ArrayList<Object>();
        messages.add(sys);
        messages.add(usr);

        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("model", DEEPSEEK_MODEL);
        body.put("messages", messages);
        body.put("temperature", 0.1);
        body.put("max_tokens", 1200);
        // 关闭思维链，避免 reasoning token 损耗（两个参数叠加才生效）
        body.put("reasoning_effort", "none");
        Map<String, Object> thinking = new LinkedHashMap<String, Object>();
        thinking.put("type", "disabled");
        body.put("thinking", thinking);
        // 强制合法 JSON，不靠提示词约束
        Map<String, Object> responseFormat = new LinkedHashMap<String, Object>();
        responseFormat.put("type", "json_object");
        body.put("response_format", responseFormat);

        String requestJson = JsonUtil.toJson(body);
        // JSON 模式偶发返回空白 content，重试
        String content = "";
        for (int attempt = 0; attempt < 3; attempt++) {
            String response = post(DEEPSEEK_URL, requestJson, "Bearer " + apiKey, 60000);
            Map<String, Object> root = JsonUtil.parseObj(response);
            List<Object> choices = JsonUtil.arr(root, "choices");
            if (choices == null || choices.isEmpty()) {
                throw new RuntimeException("DeepSeek 未返回内容：" + response);
            }
            Map<String, Object> message = JsonUtil.obj((Map<String, Object>) choices.get(0), "message");
            content = JsonUtil.str(message, "content");
            if (content != null && !content.trim().isEmpty()) break;
        }
        return content == null ? "" : content;
    }

    /** 提取 {..} 片段，兼容旧模型的代码块围栏 */
    public static String extractJson(String text) {
        if (text == null) return "{}";
        String s = text.trim();
        int start = s.indexOf('{');
        int end = s.lastIndexOf('}');
        if (start >= 0 && end > start) return s.substring(start, end + 1);
        return "{}";
    }

    /**
     * 调用向量接口，把文本转成 1024 维向量。
     * 走的是 OpenAI 兼容的 /v1/embeddings：请求体传 model 和 input，返回 data[0].embedding。
     */
    public static double[] embed(String text) throws Exception {
        if (text == null || text.trim().isEmpty()) text = "无";
        String apiKey = secret(EMBED_KEY, "SILICONFLOW_API_KEY");
        if (apiKey.isEmpty()) {
            throw new Exception("未配置向量服务密钥：请在 ApiUtil 顶部的 EMBED_KEY 里填写");
        }

        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("model", EMBED_MODEL);
        body.put("input", text);
        body.put("encoding_format", "float");

        String response = post(EMBED_URL, JsonUtil.toJson(body), "Bearer " + apiKey, 30000);
        Map<String, Object> root = JsonUtil.parseObj(response);
        List<Object> data = JsonUtil.arr(root, "data");
        if (data == null || data.isEmpty()) {
            throw new RuntimeException("向量服务未返回数据：" + response);
        }
        Object first = data.get(0);
        if (!(first instanceof Map)) {
            throw new RuntimeException("向量服务返回格式不对：" + response);
        }
        @SuppressWarnings("unchecked")
        List<Object> vec = JsonUtil.arr((Map<String, Object>) first, "embedding");
        if (vec == null || vec.isEmpty()) {
            throw new RuntimeException("向量服务返回格式不对：" + response);
        }
        return toArray(vec);
    }

    // 把 JSON 里的数字数组转成 double[]，非数字一律当 0
    private static double[] toArray(List<Object> list) {
        double[] arr = new double[list.size()];
        for (int i = 0; i < list.size(); i++) {
            Object o = list.get(i);
            arr[i] = o instanceof Number ? ((Number) o).doubleValue() : 0;
        }
        return arr;
    }

    /** 拼接完整档案文本用于向量比对，名称/分类/分布/习性全部参与 */
    public static String fullText(String cn, String latin, String aliases,
            String kingdom, String phylum, String klass, String ordr,
            String family, String genus, String species,
            String dist, String habit) {
        return "中文名：" + n(cn) + "；拉丁名：" + n(latin) + "；俗名：" + n(aliases)
             + "；分类：" + n(kingdom) + " " + n(phylum) + " " + n(klass) + " "
             + n(ordr) + " " + n(family) + " " + n(genus) + " " + n(species)
             + "；分布地：" + n(dist) + "；习性：" + n(habit);
    }

    // 空值统一成空串，拼档案文本时不会出现 null
    private static String n(String s) { return s == null ? "" : s.trim(); }

    /** 余弦相似度 */
    public static double cosine(double[] a, double[] b) {
        if (a == null || b == null) return 0;
        int n = Math.min(a.length, b.length);
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < n; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        if (na == 0 || nb == 0) return 0;
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    /** 存库用：按精度截断小数，Locale.ROOT 保证小数点恒为 '.' */
    public static String vectorText(double[] v) {
        if (v == null) return "[]";
        String fmt = "%." + VECTOR_DECIMALS + "f";
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < v.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(String.format(Locale.ROOT, fmt, v[i]));
        }
        return sb.append(']').toString();
    }

    /** 从数据库向量列还原 double[] */
    public static double[] parseVector(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        List<Object> list = JsonUtil.parseArr(text);
        double[] v = new double[list.size()];
        for (int i = 0; i < list.size(); i++) {
            Object o = list.get(i);
            v[i] = o instanceof Number ? ((Number) o).doubleValue() : 0;
        }
        return v;
    }

    // 发一个 POST 请求：把 JSON 写进请求体，读完整响应返回。
    // 请求失败时改读错误流，这样 Ollama 或 DeepSeek 的报错原文能直接带出来，方便排查。
    private static String post(String urlStr, String json, String auth, int timeout) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(timeout);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        if (auth != null) conn.setRequestProperty("Authorization", auth);
        OutputStream os = conn.getOutputStream();
        os.write(json.getBytes(StandardCharsets.UTF_8));
        os.flush();
        os.close();

        InputStream is;
        try {
            is = conn.getInputStream();
        } catch (Exception e) {
            is = conn.getErrorStream();
            if (is == null) throw e;
        }
        BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        conn.disconnect();
        return sb.toString();
    }
}
