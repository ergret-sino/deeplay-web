<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<%@ page import="service.PlantService" %>
<%
  String idStr = request.getParameter("id");
  int id = -1;
  try { id = Integer.parseInt(idStr); } catch (Exception e) {}
  String[] rawValues = (String[]) session.getAttribute("formValues");
  if (rawValues == null && id > 0) rawValues = PlantService.load(id);
  String[] v = new String[12];
  for (int i = 0; i < 12; i++) v[i] = (rawValues != null && rawValues.length > i && rawValues[i] != null) ? rawValues[i] : "";
  session.removeAttribute("formValues");
%>
<html>
<head>
  <meta charset="UTF-8">
  <title>修改植物 - 植物百科全书</title>
  <%@ include file="/common/inc_head.jsp" %>
</head>
<body>
  <main class="main">
  <h2>修改植物</h2>
  <% request.setAttribute("flashBanner", "true"); %>
  <%@ include file="/common/flash.jsp" %>
  <% if (rawValues == null) { %>
    <p class="msg">未找到该植物，<a href="plant_list.jsp">返回列表</a></p>
  <% } else { %>
    <p class="hint">图片请在详情页维护。</p>
    <form method="post" action="${pageContext.request.contextPath}/plantAction">
      <input type="hidden" name="op" value="edit">
      <input type="hidden" name="id" value="<%= id %>">
      <table>
        <tr><td class="label">中文名</td><td><input type="text" name="cn_name" size="30" value="<%= v[0] %>"></td>
            <td class="label">拉丁名</td><td><input type="text" name="latin_name" size="30" value="<%= v[1] %>" pattern="[A-Za-z]+([ .-]+[A-Za-z]+)*" title="拉丁名只能包含英文字母、空格、连字符和点号"></td></tr>
        <tr><td class="label">俗名</td><td colspan="3"><input type="text" name="aliases" size="70" value="<%= v[2] %>"></td></tr>
        <tr><td class="label">界</td><td><input type="text" name="kingdom" size="30" value="<%= v[3] %>"></td>
            <td class="label">门</td><td><input type="text" name="phylum" size="30" value="<%= v[4] %>"></td></tr>
        <tr><td class="label">纲</td><td><input type="text" name="klass" size="30" value="<%= v[5] %>"></td>
            <td class="label">目</td><td><input type="text" name="order" size="30" value="<%= v[6] %>"></td></tr>
        <tr><td class="label">科</td><td><input type="text" name="family" size="30" value="<%= v[7] %>"></td>
            <td class="label">属</td><td><input type="text" name="genus" size="30" value="<%= v[8] %>"></td></tr>
        <tr><td class="label">种</td><td colspan="3"><input type="text" name="species" size="70" value="<%= v[9] %>"></td></tr>
        <tr><td class="label">分布地</td><td colspan="3"><textarea name="distribution" rows="3" cols="70"><%= v[10] %></textarea></td></tr>
        <tr><td class="label">习性</td><td colspan="3"><textarea name="habit" rows="3" cols="70"><%= v[11] %></textarea></td></tr>
        <tr><td></td><td colspan="3">
          <input type="submit" value="提交">
          <input type="button" value="取消" onclick="location.href='plant_detail.jsp?id=<%= id %>'">
        </td></tr>
      </table>
    </form>
  <% } %>
  </main>
</body>
</html>
