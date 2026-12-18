<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<%@ page import="java.util.List, service.PlantService" %>
<%
  String idStr = request.getParameter("id");
  String from = request.getParameter("from");
  if (!"aiQuery".equals(from) && !"aiManage".equals(from)) from = null;
  String fromParam = from == null ? "" : "&from=" + from;
  String[] d = null;
  int id = -1;
  try { id = Integer.parseInt(idStr); d = PlantService.detail(id); } catch (Exception e) { }
  String img = d == null ? "" : d[13].replace(" ", "%20");
  List<String[]> others = PlantService.related(d);
%>
<html>
<head>
  <meta charset="UTF-8">
  <title><%= d == null ? "未找到" : d[1] %> - 植物详情</title>
  <%@ include file="/common/inc_head.jsp" %>
</head>
<body>
  <main class="main">
  <h2>植物详情</h2>
  <%@ include file="/common/flash.jsp" %>
  <% if (d == null) { %>
    <p class="msg">未找到该植物，<a href="plant_list.jsp">返回列表</a></p>
  <% } else { %>
    <div class="layout">
      <div class="left">
        <table>
          <tr><td class="label">中文名</td><td><%= d[1] %></td></tr>
          <tr><td class="label">拉丁名</td><td><%= d[2] %></td></tr>
          <tr><td class="label">俗名</td><td><%= d[3].isEmpty() ? "—" : d[3] %></td></tr>
          <tr><td class="label">界</td><td><span class="chip"><%= d[4] %></span></td></tr>
          <tr><td class="label">门</td><td><span class="chip"><%= d[5] %></span></td></tr>
          <tr><td class="label">纲</td><td><span class="chip"><%= d[6] %></span></td></tr>
          <tr><td class="label">目</td><td><span class="chip gold"><%= d[7] %></span></td></tr>
          <tr><td class="label">科</td><td><span class="chip gold"><%= d[8] %></span></td></tr>
          <tr><td class="label">属</td><td><span class="chip blue"><%= d[9] %></span></td></tr>
          <tr><td class="label">种</td><td><span class="chip blue"><%= d[10] %></span></td></tr>
          <tr><td class="label">分布地</td><td><%= d[11].isEmpty() ? "—" : d[11] %></td></tr>
          <tr><td class="label">习性</td><td><%= d[12].isEmpty() ? "—" : d[12] %></td></tr>
        </table>
        <p>
          <a href="plant_edit.jsp?id=<%= id %>">修改</a>　
          <a href="javascript:void(0)" onclick="if(confirm('确定删除吗？')) location.href='${pageContext.request.contextPath}/plantAction?op=delete&id=<%= id %>'">删除</a>　
          <% if ("aiQuery".equals(from)) { %>
            <a href="../ai/ai_query.jsp">← 返回 AI 查询结果</a>　
          <% } else if ("aiManage".equals(from)) { %>
            <a href="../ai/ai_manage.jsp">← 返回 AI 录入 / 删除</a>　
          <% } %>
          <a href="plant_list.jsp">返回列表</a>
        </p>
      </div>
      <div class="right">
        <div class="photo-panel <%= img.isEmpty() ? "" : "has-photo" %>" id="photoPanel">
          <div class="photo-view">
            <% if (!img.isEmpty()) { %>
              <img class="dz-preview" id="photoPreview" alt="<%= d[1] %>" src="../<%= img %>"
                   onerror="$(this).closest('.photo-panel').removeClass('has-photo');">
            <% } else { %>
              <img class="dz-preview" id="photoPreview" alt="">
            <% } %>
            <div id="noimg" class="photo-placeholder">暂无照片，拖入图片即可显示。</div>
          </div>
          <div class="dropzone" id="photoDrop">
            <div class="dz-icon">＋</div>
            <div class="dz-title">把照片拖到这个框里</div>
            <p class="hint">或点击选择图片 · 每株植物最多一张，拖入新图会覆盖旧图</p>
            <input type="file" id="photoFile" accept="image/*">
            <div class="dz-status" id="photoStatus"></div>
          </div>
        </div>
        <div class="card side-list">
          <h3>其他植物</h3>
          <ul>
            <% for (String[] o : others) { %>
              <li>
                <a href="plant_detail.jsp?id=<%= o[0] %><%= fromParam %>"><%= o[1] %></a>
                <% if (o[2] != null && !o[2].isEmpty()) { %><span class="tag"><%= o[2] %></span><% } %>
              </li>
            <% } %>
          </ul>
          <% if (others.isEmpty()) { %><p class="hint">暂无其他植物</p><% } %>
        </div>
      </div>
    </div>
    <script>
      $(function () {
        initPhotoDrop({
          zone: '#photoDrop', file: '#photoFile', status: '#photoStatus',
          preview: '#photoPreview', id: '<%= id %>'
        });
      });
    </script>
  <% } %>
</main>
</body>
</html>
