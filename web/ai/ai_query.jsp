<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<html>
<head>
  <meta charset="UTF-8">
  <title>AI 智能查询 - 植物百科全书</title>
  <%@ include file="/common/inc_head.jsp" %>
</head>
<body>
  <main class="main">
  <h2>AI 智能查询</h2>
  <p class="hint">输入一段植物描述，按类群与相似度找出最相近的几种植物。</p>
  <table>
    <tr><td class="label">描述：</td><td><textarea id="question" rows="4" placeholder="请输入植物描述，不可为空"></textarea></td></tr>
    <tr><td></td><td>
      <input type="button" id="btnQuery" value="AI 查询">
      <input type="button" id="btnClear" value="清空">
    </td></tr>
  </table>
  <div id="msg" class="msg"></div>
  <div id="result"></div>
</main>
<script>
var CACHE_KEY = 'plantAiQueryLast';

function renderResult(r) {
  var html = '';
  if (r.fallback) html += '<p class="hint">未能整理出档案字段，已用原始描述直接比对。</p>';
  html += renderMatches(r.results, 'aiQuery');
  $('#result').html(html);
}

$(function () {
  restoreResult(CACHE_KEY, function (question, r) {
    $('#question').val(question || '');
    renderResult(r);
    $('#msg').addClass('ok').text('已恢复上次的查询结果。');
  });

  $('#btnQuery').click(function () {
    var q = $('#question').val().trim();
    if (!q) { $('#msg').text('对话输入不能为空'); return; }
    $('#msg').removeClass('ok').addClass('progress').text('正在查找，请稍候...');
    $('#result').empty();
    postJson('/aiAction', { action: 'query', question: q }, function (r) {
      $('#msg').removeClass('progress').text('');
      if (r.ok === false) { $('#msg').text(r.message || '查询失败'); return; }
      cacheResult(CACHE_KEY, q, r);
      renderResult(r);
    });
  });

  $('#btnClear').click(function () {
    $('#question').val('');
    $('#result').empty();
    $('#msg').removeClass('progress ok').text('');
    clearResult(CACHE_KEY);
  });
});
</script>
</body>
</html>
