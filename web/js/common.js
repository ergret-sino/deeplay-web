/* 应用根路径由 inc_head.jsp 注入，避免按 URL 推断导致 ajax 404 */
function ctx() {
  return (typeof window.APP_CTX === 'string') ? window.APP_CTX : '';
}

function postText(url, data, done) {
  $.ajax({
    url: ctx() + url,
    type: 'POST',
    data: data,
    dataType: 'text',
    success: done,
    error: function () { done('请求失败，请稍后重试'); }
  });
}

function postJson(url, data, done) {
  $.ajax({
    url: ctx() + url,
    type: 'POST',
    data: data,
    dataType: 'json',
    success: done,
    error: function (xhr) { done({ ok: false, message: '请求失败：' + xhr.status }); }
  });
}

function getJson(url, data, done) {
  $.ajax({
    url: ctx() + url,
    type: 'GET',
    data: data,
    dataType: 'json',
    success: done,
    error: function (xhr) { done({ error: '请求失败：' + xhr.status }); }
  });
}

/* 纯文本接口（如注册查重）：失败时返回固定提示，页面无需再写 $.ajax */
function getText(url, data, done) {
  $.ajax({
    url: ctx() + url,
    type: 'GET',
    data: data,
    dataType: 'text',
    success: done,
    error: function () { done('检查失败'); }
  });
}

function esc(s) {
  if (s == null) return '';
  return $('<div>').text(String(s)).html();
}

function imgSrc(path) {
  if (!path) return '';
  return ctx() + '/' + String(path).replace(/ /g, '%20');
}

/* 结果缓存：详情页返回后恢复上一次查询，两处 AI 页共用 */
function cacheResult(key, question, result) {
  try { sessionStorage.setItem(key, JSON.stringify({ question: question, r: result })); } catch (e) {}
}
function restoreResult(key, restore) {
  try {
    var cached = JSON.parse(sessionStorage.getItem(key) || 'null');
    if (cached && cached.r) { restore(cached.question, cached.r); return true; }
  } catch (e) {}
  return false;
}
function clearResult(key) {
  try { sessionStorage.removeItem(key); } catch (e) {}
}

/* AI 候选表格：两页同一结构，from 决定返回链接，renderExtra 生成额外操作列 */
function renderMatches(results, from, renderExtra) {
  var html = '<table><tr><th>相似度</th><th>中文名</th><th>拉丁名</th><th>操作</th></tr>';
  $.each(results || [], function (_, item) {
    var ops = '<a href="' + ctx() + '/plant/plant_detail.jsp?id=' + item.id + '&from=' + from + '">查看详情</a>';
    if (renderExtra) ops += '　' + renderExtra(item);
    html += '<tr><td>' + item.score + '</td><td>' + esc(item.cn_name)
          + '</td><td>' + esc(item.latin_name) + '</td><td>' + ops + '</td></tr>';
  });
  html += '</table>';
  if (!results || !results.length) html += '<p class="hint">没有找到符合条件的植物。</p>';
  return html;
}

/* 统一登录/注册的取消按钮与提示状态 */
function initAuth(cancelSelector, cancelUrl, enterSelector, submitSelector) {
  $(function () {
    $(cancelSelector).click(function () { location.href = ctx() + cancelUrl; });
    if (enterSelector && submitSelector) $(enterSelector).keydown(function (e) {
      if (e.keyCode === 13) $(submitSelector).click();
    });
  });
}
function authMsg(selector, text, ok) {
  $(selector).removeClass('ok').text(text);
  if (ok) $(selector).addClass('ok');
  $(selector).css('color', ok ? '' : 'var(--status)');
}

/* 成功横幅自动淡出，失败保持到点击关闭 */
function showToast(message, ok) {
  if (!message) return;
  var $t = $('#appToast');
  if (!$t.length) {
    $t = $('<div id="appToast" class="app-toast"></div>').appendTo('body');
    $t.click(function () { $t.removeClass('show'); });
  }
  $t.removeClass('ok err show').addClass(ok ? 'ok' : 'err').text(message);
  void $t[0].offsetWidth;
  $t.addClass('show');
  if ($t.data('timer')) { clearTimeout($t.data('timer')); $t.removeData('timer'); }
  if (ok) $t.data('timer', setTimeout(function () { $t.removeClass('show'); }, 3200));
}
