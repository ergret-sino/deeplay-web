<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<html>
<head>
  <meta charset="UTF-8">
  <title>录入与删除 - 植物百科全书</title>
  <%@ include file="/common/inc_head.jsp" %>
</head>
<body>
  <main class="main">
  <h2>录入 / 删除</h2>

  <div class="card">
    <h3>新增植物</h3>
    <textarea id="addDesc" rows="4" placeholder="描述一种植物，例如：银杏，落叶乔木，叶扇形，喜光，分布在我国各地..."></textarea>
    <p><input type="button" id="btnParse" value="生成录入信息">　<span id="addMsg" class="msg"></span></p>
    <div id="addForm"></div>
  </div>

  <div class="card">
    <h3>删除植物</h3>
    <p class="hint">输入植物描述，最多显示三种候选。</p>
    <textarea id="delDesc" rows="3" placeholder="例如：睡莲，睡莲科睡莲属，多年生水生草本，叶浮于水面，分布在我国南北各省"></textarea>
    <p><input type="button" id="btnFind" value="查找候选植物">　<span id="delMsg" class="msg"></span></p>
    <div id="delResult"></div>
  </div>

<script>
var fieldMap = {
  '中文名':'cn_name','拉丁名':'latin_name','俗名':'aliases','界':'kingdom','门':'phylum',
  '纲':'klass','目':'order','科':'family','属':'genus','种':'species','分布地':'distribution','习性':'habit'
};
var areaFields = ['分布地','习性'];
var DEL_CACHE = 'plantAiDeleteLast';

function renderDelete(r) {
  var html = '<p class="hint">请选择要删除的一条：</p>'
        + renderMatches(r.results, 'aiManage', function (item) {
            return '<a href="javascript:void(0)" onclick="doDelete('
                 + item.id + ',\'' + esc(item.cn_name) + '\')">选定删除</a>';
          });
  $('#delResult').html(html);
}

$(function () {
  /* ---------- 录入：AI 出 JSON -> 人工核对补填 -> 确认入库 ---------- */
  $('#btnParse').click(function () {
    var desc = $('#addDesc').val().trim();
    if (!desc) { $('#addMsg').text('描述内容不能为空'); return; }
    $('#addMsg').addClass('progress').text('正在生成录入信息，请稍候...');
    $('#addForm').empty();
    postJson('/aiAction', { action: 'addParse', description: desc }, function (r) {
      $('#addMsg').removeClass('progress').text('');
      if (r.ok === false) { $('#addMsg').text(r.message || '解析失败'); return; }
      var rec = r.record || {}, missing = r.missing || [];
      var html = '<p class="hint">请核对并补全标红字段后提交；俗名、分布地、习性可留空。</p>'
               + '<form id="confirmForm"><table>';
      $.each(fieldMap, function (cnName, param) {
        var val = rec[cnName];
        if (cnName === '俗名' && $.isArray(val)) val = val.join('、');
        if (val == null) val = '';
        var isMissing = $.inArray(cnName, missing) >= 0;
        var cls = isMissing ? ' class="missing-input"' : '';
        var input = $.inArray(cnName, areaFields) >= 0
          ? '<textarea name="' + param + '" rows="2"' + cls + '>' + esc(val) + '</textarea>'
          : '<input type="text" name="' + param + '" size="40" value="' + esc(val) + '"' + cls + '>';
        html += '<tr><td class="label">' + (isMissing ? '<span class="req-star">*</span>' : '') + cnName
             + '</td><td>' + input + '</td></tr>';
      });
      html += '<tr><td></td><td><input type="button" id="btnConfirm" value="确认录入">'
           + '<input type="button" class="btn-plain" value="清空对话" onclick="clearAdd()"></td></tr></table></form>';
      $('#addForm').html(html);
      $('#btnConfirm').click(function () {
        var data = $('#confirmForm').serialize() + '&action=addConfirm';
        $('#addMsg').text('正在写入数据库...');
        postJson('/aiAction', data, function (res) {
          $('#addMsg').text('');
          showToast(res.message || (res.ok ? '录入成功' : '录入失败'), res.ok);
          if (res.ok) { $('#addDesc').val(''); $('#addForm').empty(); }
        });
      });
    });
  });

  /* ---------- 删除：完整档案 JSON -> 全字段相似度前三 -> 选定 ---------- */
  restoreResult(DEL_CACHE, function (question, r) {
    $('#delDesc').val(question || '');
    renderDelete(r);
    $('#delMsg').addClass('ok').text('已恢复上次的候选结果。');
  });

  $('#btnFind').click(function () {
    var desc = $('#delDesc').val().trim();
    if (!desc) { $('#delMsg').text('对话输入不能为空'); return; }
    $('#delMsg').removeClass('ok').addClass('progress').text('正在查找候选植物...');
    $('#delResult').empty();
    postJson('/aiAction', { action: 'deleteQuery', question: desc }, function (r) {
      $('#delMsg').removeClass('progress').text('');
      if (r.ok === false) { $('#delMsg').text(r.message || '查询失败'); return; }
      cacheResult(DEL_CACHE, desc, r);
      renderDelete(r);
    });
  });
});

function clearAdd() { $('#addDesc').val(''); $('#addForm').empty(); $('#addMsg').text(''); }
function doDelete(id, name) {
  if (!confirm('确定删除「' + name + '」吗？')) return;
  postJson('/aiAction', { action: 'deleteConfirm', id: id }, function (r) {
    $('#delMsg').text('');
    showToast(r.message || (r.ok ? '删除成功' : '删除失败'), r.ok);
    if (r.ok) {
      $('#delResult').empty();
      clearResult(DEL_CACHE);
    }
  });
}
</script>
</main>
</body>
</html>
