<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<%
  /* 静态资源版本号：取文件最后修改时间，文件一改 URL 就变，浏览器不会再用旧缓存 */
  long assetVer = 0L;
  String[] assetPaths = {"/css/style.css", "/js/common.js", "/js/dropzone.js"};
  for (String assetPath : assetPaths) {
    String realPath = application.getRealPath(assetPath);
    if (realPath == null) continue;
    java.io.File assetFile = new java.io.File(realPath);
    if (assetFile.exists() && assetFile.lastModified() > assetVer) {
      assetVer = assetFile.lastModified();
    }
  }
  String assetQ = "?v=" + assetVer;
%>
<meta charset="UTF-8">
<link rel="icon" type="image/x-icon" href="${pageContext.request.contextPath}/favicon.ico">
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css<%=assetQ%>">
<script src="${pageContext.request.contextPath}/js/jquery.min.js"></script>
<script src="${pageContext.request.contextPath}/js/common.js<%=assetQ%>"></script>
<script src="${pageContext.request.contextPath}/js/dropzone.js<%=assetQ%>"></script>
<script>window.APP_CTX = "${pageContext.request.contextPath}";</script>
<% if (!Boolean.TRUE.equals(request.getAttribute("noSidebar"))) { %>
<aside class="sidebar">
  <div class="brand">植物百科全书</div>
  <nav>
    <a href="${pageContext.request.contextPath}/index.jsp">首页</a>
    <a href="${pageContext.request.contextPath}/plant/plant_list.jsp">植物检索</a>
    <a href="${pageContext.request.contextPath}/taxonomy.jsp">分类浏览</a>
    <a href="${pageContext.request.contextPath}/ai/ai_query.jsp">AI 查询</a>
    <a href="${pageContext.request.contextPath}/ai/ai_manage.jsp">AI 录入 / 删除</a>
  </nav>
  <div class="side-user">
    <% if (session.getAttribute("user") != null) { %>
      当前用户：<%= session.getAttribute("user") %><br>
      <a href="${pageContext.request.contextPath}/logout.jsp">退出登录</a>
    <% } else { %>
      <a href="${pageContext.request.contextPath}/login.jsp">登录</a>　<a href="${pageContext.request.contextPath}/register.jsp">注册</a>
    <% } %>
  </div>
</aside>
<% } %>
