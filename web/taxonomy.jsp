<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<html>
<head>
  <meta charset="UTF-8">
  <title>分类浏览 - 植物百科全书</title>
  <%@ include file="/common/inc_head.jsp" %>
</head>
<body>
  <main class="main">
  <h2>分类浏览</h2>
  <p class="hint">点击左侧分类，右侧显示该分类下的植物。</p>

  <div class="tax-layout">
    <div class="card tax-tree-panel">
      <div class="tax-tree-tools">
        <input type="text" id="treeFilter" placeholder="筛选分类名称">
        <input type="button" id="btnAll" value="全部">
      </div>
      <div id="taxTree" class="tax-tree"></div>
    </div>
    <div class="card tax-result-panel">
      <div id="resultHead" class="tax-result-head">全部植物</div>
      <div id="resultBody"></div>
    </div>
  </div>

</main>
<script>
var TREE = [], ALL = [], NODE_MAP = {}, keySeq = 0;

function indexNodes(nodes, path) {
  $.each(nodes || [], function (_, n) {
    var key = 'node' + (++keySeq);
    NODE_MAP[key] = { name: n.name, path: path.concat([n.name]).join(' / '), plants: n.plants || [] };
    n._key = key;
    indexNodes(n.children, path.concat([n.name]));
  });
}

function nodeHtml(n, depth) {
  var filter = $('#treeFilter').val().trim().toLowerCase();
  var kids = '';
  $.each(n.children || [], function (_, c) { kids += nodeHtml(c, depth + 1); });
  var selfMatch = (n.name || '').toLowerCase().indexOf(filter) >= 0;
  if (filter && !selfMatch && !kids) return '';

  var hasKids = !!(n.children && n.children.length);
  var expanded = filter ? true : (depth === 0);
  var caret = hasKids
    ? '<span class="tax-caret" onclick="toggleCaret(this)">' + (expanded ? '▼' : '▶') + '</span>'
    : '<span class="tax-caret">&nbsp;</span>';
  var name = '<span class="tax-name" data-key="' + n._key + '" onclick="pickNode(\'' + n._key + '\')">'
           + esc(n.name) + '<em>' + n.count + '</em></span>';
  var childHtml = hasKids
    ? '<div class="tax-children"' + (expanded ? '' : ' style="display:none"') + '>' + kids + '</div>'
    : '';
  return '<div class="tax-node"><div class="tax-node-row">' + caret + name + '</div>' + childHtml + '</div>';
}

function renderTree() {
  var html = '';
  $.each(TREE, function (_, n) { html += nodeHtml(n, 0); });
  $('#taxTree').html(html || '<p class="tax-empty">没有匹配的分类</p>');
}

function toggleCaret(el) {
  var $el = $(el);
  var $box = $el.closest('.tax-node').children('.tax-children');
  $box.toggle();
  $el.text($box.is(':visible') ? '▼' : '▶');
}

function pickNode(key) {
  var n = NODE_MAP[key];
  if (!n) return;
  $('.tax-name').removeClass('active');
  $('.tax-name[data-key="' + key + '"]').addClass('active');
  renderPlants(n.path, n.plants);
}

function renderPlants(title, plants) {
  $('#resultHead').text(title + '（' + plants.length + ' 条）');
  if (!plants.length) {
    $('#resultBody').html('<p class="tax-empty">该分类下暂无植物。</p>');
    return;
  }
  var html = '<table><tr><th>中文名</th><th>拉丁名</th><th>科</th><th>操作</th></tr>';
  $.each(plants, function (_, p) {
    html += '<tr><td>' + esc(p.cn_name) + '</td><td>' + esc(p.latin_name) + '</td><td>'
          + esc(p.family) + '</td><td><a href="' + ctx()
          + '/plant/plant_detail.jsp?id=' + p.id + '">查看详情</a></td></tr>';
  });
  html += '</table>';
  $('#resultBody').html(html);
}

$(function () {
  getJson('/taxonomyData', { action: 'tree' }, function (r) {
    if (r.error) { $('#taxTree').html('<p class="tax-empty">' + esc(r.error) + '</p>'); return; }
    TREE = r.tree || [];
    ALL = r.all || [];
    NODE_MAP = {};
    keySeq = 0;
    indexNodes(TREE, []);
    renderTree();
    renderPlants('全部植物', ALL);
  });
  $('#treeFilter').on('input keyup', renderTree);
  $('#btnAll').click(function () {
    $('.tax-name').removeClass('active');
    renderPlants('全部植物', ALL);
  });
});
</script>
</body>
</html>
