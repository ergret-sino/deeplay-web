<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<%@ page import="util.JsonUtil" %>
<%
  // 统一处理操作结果提示：读取后立即清除，避免刷新重复弹出
  String msg = (String) session.getAttribute("listMsg");
  boolean ok = Boolean.TRUE.equals(session.getAttribute("listMsgOk"));
  session.removeAttribute("listMsg");
  session.removeAttribute("listMsgOk");
  // 需要在页面顶部显示常驻横幅时，由引入方先设置 flashBanner=true
  boolean showBanner = "true".equals(request.getAttribute("flashBanner"));
%>
<% if (showBanner && msg != null) { %>
  <p class="msg <%= ok ? "ok" : "" %>"><%= msg %></p>
<% } %>
<% if (msg != null) { %>
  <script>$(function () { showToast(<%= JsonUtil.toJson(msg) %>, <%= ok %>); });</script>
<% } %>
