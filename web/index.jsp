<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<%@ page import="service.PlantService" %>
<html>
<head>
  <meta charset="UTF-8">
  <title>植物百科全书</title>
  <%@ include file="/common/inc_head.jsp" %>
</head>
<body>
  <main class="main">
  <div class="hero">
    <h1>植物百科全书</h1>
    <p>植物资料检索与浏览</p>
    <% if (session.getAttribute("user") == null) { %>
      <p class="hint">登录后可使用全部功能。</p>
      <p>
        <a class="btn-plain" href="${pageContext.request.contextPath}/login.jsp">登录</a>
        <a class="btn-plain" href="${pageContext.request.contextPath}/register.jsp">注册账号</a>
      </p>
    <% } else { %>
      <p><a class="btn-plain" href="${pageContext.request.contextPath}/plant/plant_list.jsp">进入植物检索</a></p>
    <% } %>
  </div>
  <%
    String[] statLabels = {"植物总数", "界", "门", "纲", "目", "科", "属", "种"};
    int[] statNums = PlantService.stats();
    String[] statValues = new String[8];
    for (int i = 0; i < 8; i++) statValues[i] = statNums[i] > 0 ? String.valueOf(statNums[i]) : "—";
  %>
  <div class="stats" aria-label="植物收录统计">
    <% for (int i = 0; i < statLabels.length; i++) { %>
    <div class="stat">
      <span class="stat-num"><%= statValues[i] %></span>
      <span class="stat-label"><%= statLabels[i] %></span>
    </div>
    <% } %>
  </div>
    <h2>三大主要功能推荐</h2>
  <div class="feature">
    <div class="item"><b>植物检索</b><p class="hint">输入名称或关键词查找植物。</p></div>
    <div class="item"><b>分类浏览</b><p class="hint">按界门纲目科属逐层查看植物。</p></div>
    <div class="item"><b>智能查询</b><p class="hint">输入一段植物描述，找出最相近的三种植物。</p></div>
  </div>
  </main>
</body>
</html>
