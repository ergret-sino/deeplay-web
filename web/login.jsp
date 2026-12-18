<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<% request.setAttribute("noSidebar", Boolean.TRUE); %>
<html>
<head>
  <meta charset="UTF-8">
  <title>用户登录 - 植物百科全书</title>
  <%@ include file="/common/inc_head.jsp" %>
</head>
<body>
  <main class="auth-main">
    <div class="frost-panel">
  <h2>用户登录</h2>
  <table>
    <tr><td class="label">用户名：</td><td><input type="text" id="username" size="24"></td></tr>
    <tr><td class="label">密码：</td><td><input type="password" id="password" size="24"></td></tr>
    <tr><td></td><td>
      <input type="button" id="btnLogin" value="登录">
      <input type="button" id="btnCancel" value="取消">
    </td></tr>
  </table>
  <div class="msg" id="msg"></div>
  <p>还没有账号？<a href="register.jsp">去注册</a></p>
    </div>
  </main>
<script>
initAuth('#btnCancel', '/index.jsp', '#password', '#btnLogin');
$(function () {
  $('#btnLogin').click(function () {
    var u = $('#username').val().trim(), p = $('#password').val();
    if (!u || !p) { authMsg('#msg', '用户名和密码不能为空', false); return; }
    authMsg('#msg', '登录中...', false);
    postText('/loginCheck', { username: u, password: p }, function (text) {
      text = $.trim(text);
      if (text === '登录成功') {
        authMsg('#msg', '登录成功，正在跳转...', true);
        location.href = ctx() + '/plant/plant_list.jsp';
      } else if (text === 'NOT_LOGIN') {
        location.href = ctx() + '/login.jsp';
      } else {
        authMsg('#msg', text, false);
      }
    });
  });
});
</script>
</body>
</html>
