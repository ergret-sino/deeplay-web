<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<% request.setAttribute("noSidebar", Boolean.TRUE); %>
<html>
<head>
  <meta charset="UTF-8">
  <title>用户注册 - 植物百科全书</title>
  <%@ include file="/common/inc_head.jsp" %>
</head>
<body>
  <main class="auth-main">
    <div class="frost-panel">
  <h2>用户注册</h2>
  <table>
    <tr><td class="label">用户名：</td><td>
      <input type="text" id="username" size="24" autocomplete="off"> <span id="checkMsg" class="hint"></span>
    </td></tr>
    <tr><td class="label">密码：</td><td><input type="password" id="password" size="24"></td></tr>
    <tr><td class="label">确认密码：</td><td><input type="password" id="password2" size="24"></td></tr>
    <tr><td></td><td>
      <input type="button" id="btnReg" value="提交">
      <input type="button" id="btnCancel" value="取消">
    </td></tr>
  </table>
  <div class="msg" id="msg"></div>
  <p>已有账号？<a href="login.jsp">去登录</a></p>
    </div>
  </main>
<script>
initAuth('#btnCancel', '/login.jsp');
$(function () {
  /* 用户名输入完立即 ajax 查重（统一走 common.js 的 getText） */
  $('#username').on('blur', function () {
    var u = $(this).val().trim();
    if (!u) { $('#checkMsg').text(''); return; }
    $('#checkMsg').text('检查中...');
    getText('/registerCheck', { username: u }, function (t) {
      t = $.trim(t);
      $('#checkMsg').text(t).css('color', t === '用户名可用' ? 'var(--accent-deep)' : 'var(--status)');
    });
  });

  $('#btnReg').click(function () {
    var u = $('#username').val().trim(), p = $('#password').val(), p2 = $('#password2').val();
    if (!u || !p) { authMsg('#msg', '用户名和密码不能为空', false); return; }
    if (p !== p2) { authMsg('#msg', '两次密码不一致', false); return; }
    authMsg('#msg', '提交中...', false);
    postText('/registerCheck', { username: u, password: p }, function (text) {
      text = $.trim(text);
      var ok = text === '注册成功';
      authMsg('#msg', text, ok);
      if (ok) setTimeout(function () { location.href = ctx() + '/login.jsp'; }, 1200);
    });
  });
});
</script>
</body>
</html>
