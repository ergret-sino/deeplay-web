/* 照片拖放上传，依赖 common.js 的 ctx()。用法：
   initPhotoDrop({ zone, file, status, preview,
                   id: '12',            // 详情页按 id 命名
                   latinField: '#..' }) // 新增页从输入框取拉丁名（二选一）
*/
function initPhotoDrop(cfg) {
  var $z = $(cfg.zone);
  var $file = $(cfg.file);
  var $status = $(cfg.status);
  var $preview = cfg.preview ? $(cfg.preview) : $();
  var $panel = $z.closest('.photo-panel');
  if (!$z.length) return;

  function msg(text, good) {
    $status.removeClass('ok err').addClass(good ? 'ok' : 'err').text(text);
  }

  function send(file) {
    if (!file) return;
    if (file.type && file.type.indexOf('image/') !== 0) {
      msg('请拖入图片文件', false);
      return;
    }
    if (file.size > 10 * 1024 * 1024) {
      msg('图片不能超过 10MB', false);
      return;
    }
    var fd = new FormData();
    fd.append('file', file);
    if (cfg.id) {
      fd.append('id', cfg.id);
    } else {
      var latin = cfg.latinField ? $.trim($(cfg.latinField).val() || '') : (cfg.latin || '');
      if (!latin) {
        msg('请先填写拉丁名，再拖入照片', false);
        return;
      }
      fd.append('latin', latin);
    }

    $z.addClass('busy');
    msg('正在上传并自动命名…', true);
    $.ajax({
      url: ctx() + '/plant/imageUpload',
      type: 'POST',
      data: fd,
      processData: false,
      contentType: false,
      dataType: 'json',
      headers: { 'X-Requested-With': 'XMLHttpRequest' },
      success: function (r) {
        $z.removeClass('busy');
        if (r && r.ok) {
          msg(r.message || '照片已导入', true);
          showToast(r.message || '照片已导入', true);
          if ($preview.length) {
            $preview.attr('src', imgSrc(r.path) + '?t=' + Date.now());
          }
          $panel.addClass('has-photo');
          if (cfg.onDone) cfg.onDone(r);
        } else {
          var errText = (r && r.message) || '上传失败';
          msg(errText, false);
          showToast(errText, false);
        }
      },
      error: function (xhr) {
        $z.removeClass('busy');
        var t = xhr.responseText || '';
        if (t.indexOf('NOT_LOGIN') >= 0) {
          msg('登录已失效，请重新登录后再导入照片', false);
        } else {
          msg('上传失败：HTTP ' + xhr.status, false);
        }
      }
    });
  }

  // 拖入高亮 + 接收文件
  $z.on('dragenter.photo dragover.photo', function (e) {
    e.preventDefault(); e.stopPropagation();
    $z.addClass('dragover');
    if (e.originalEvent && e.originalEvent.dataTransfer) {
      e.originalEvent.dataTransfer.dropEffect = 'copy';
    }
  });
  $z.on('dragleave.photo', function (e) {
    e.preventDefault(); e.stopPropagation();
    $z.removeClass('dragover');
  });
  $z.on('drop.photo', function (e) {
    e.preventDefault(); e.stopPropagation();
    $z.removeClass('dragover');
    var dt = e.originalEvent && e.originalEvent.dataTransfer;
    if (dt && dt.files && dt.files.length) send(dt.files[0]);
  });

  // 拖到页面其它位置时，阻止浏览器直接打开图片
  $(document).on('dragover.photo drop.photo', function (e) { e.preventDefault(); });

  // 点击框也能选文件（不方便拖拽时的兜底）
  $z.on('click', function (e) {
    if ($(e.target).is('input[type=file]') || $(e.target).closest('a, button').length) return;
    $file.trigger('click');
  });
  $file.on('change', function () {
    if (this.files && this.files.length) send(this.files[0]);
    this.value = '';
  });
}
