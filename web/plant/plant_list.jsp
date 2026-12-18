<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<%@ page import="java.util.List, service.PlantService" %>
<%
  String keyword = request.getParameter("keyword");
  String taxField = request.getParameter("taxField");
  String taxValue = request.getParameter("taxValue");
  String showAll = request.getParameter("showAll");
  String[] allowed = {"kingdom","phylum","klass","order","family","genus"};
  boolean okField = false;
  if (taxField != null) for (String f : allowed) if (f.equals(taxField)) okField = true;
  boolean hasKeyword = keyword != null && !keyword.trim().isEmpty();
  boolean hasTax = okField && taxValue != null && !taxValue.trim().isEmpty();
  boolean hasQuery = hasKeyword || hasTax || "1".equals(showAll);

  List<String[]> rows = null;
  String errMsg = "";
  if (hasQuery) {
    try { rows = PlantService.search(keyword, taxField, taxValue, true); }
    catch (Exception e) { errMsg = e.getMessage(); rows = new java.util.ArrayList<String[]>(); }
  }
%>
<html>
<head>
  <meta charset="UTF-8">
  <title>植物检索 - 植物百科全书</title>
  <%@ include file="/common/inc_head.jsp" %>
</head>
<body>
  <main class="main">
  <h2>植物检索</h2>
  <%@ include file="/common/flash.jsp" %>
  <form class="search-bar" method="get" action="plant_list.jsp">
    <label for="kw">模糊检索（中文名 / 拉丁名 / 俗名 / 科 / 属）：</label>
    <input type="text" id="kw" name="keyword" value="<%= keyword == null ? "" : keyword.replace("\"", "&quot;") %>" placeholder="输入关键词后查询">
    <input type="submit" value="查询">
    <a class="btn-plain" href="plant_list.jsp?showAll=1">显示全部记录</a>
  </form>
  <% if (hasTax) { %>
    <p class="hint">当前分类筛选：<%= taxField %> = <%= taxValue %>　<a href="plant_list.jsp">清除筛选</a></p>
  <% } %>
  <div class="toolbar">
    <a href="plant_add.jsp">＋ 新增植物</a>
    <a href="../taxonomy.jsp">按分类浏览</a>
  </div>
  <% if (!errMsg.isEmpty()) { %><p class="msg"><%= errMsg %></p><% } %>
  <% if (!hasQuery) { %>
    <div class="empty-tip">
      输入关键词点击「查询」，结果显示在这里。<br>
      <span class="hint">「分类浏览」查看或点击「显示全部记录」查看数据。</span>
    </div>
  <% } else { %>
    <p class="hint">共 <%= rows.size() %> 条记录<%= hasKeyword ? "，关键词：" + keyword.trim() : "" %></p>
    <% if (rows.isEmpty()) { %>
      <div class="empty-tip">没有符合条件的植物，请换个关键词再试。</div>
    <% } else { %>
      <table class="list-table">
        <tr><th>中文名</th><th>拉丁名</th><th>俗名</th><th>科</th><th>属</th><th>分布地（摘要）</th><th>操作</th></tr>
        <% for (String[] r : rows) { %>
          <tr>
            <td><a href="plant_detail.jsp?id=<%= r[0] %>"><%= r[1] %></a></td>
            <td><%= r[2] %></td>
            <td><%= r[3] %></td>
            <td><span class="chip gold"><%= r[4] %></span></td>
            <td><span class="chip blue"><%= r[5] %></span></td>
            <td><%= r[6].length() > 24 ? r[6].substring(0, 24) + "…" : r[6] %></td>
            <td>
              <a href="plant_edit.jsp?id=<%= r[0] %>">修改</a>　
              <a href="javascript:void(0)" onclick="del(<%= r[0] %>,'<%= r[1].replace("'", "\\'") %>')">删除</a>
            </td>
          </tr>
        <% } %>
      </table>
    <% } %>
  <% } %>
</main>
<script>
function del(id, name) {
  if (!confirm('确定删除植物「' + name + '」吗？')) return;
  location.href = '${pageContext.request.contextPath}/plantAction?op=delete&id=' + id;
}
</script>
</body>
</html>
