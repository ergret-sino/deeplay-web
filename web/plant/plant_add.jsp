<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<%
  String[] rawValues = (String[]) session.getAttribute("formValues");
  String[] v = new String[12];
  for (int i = 0; i < 12; i++) v[i] = (rawValues != null && rawValues.length > i && rawValues[i] != null) ? rawValues[i] : "";
  session.removeAttribute("formValues");
%>
<html>
<head>
  <meta charset="UTF-8">
  <title>新增植物 - 植物百科全书</title>
  <%@ include file="/common/inc_head.jsp" %>
</head>
<body>
  <main class="main">
  <h2>新增植物</h2>
  <% request.setAttribute("flashBanner", "true"); %>
  <%@ include file="/common/flash.jsp" %>
  <p class="hint">带 * 为必填。俗名用顿号分隔。可拖入照片，每株植物最多一张。</p>
  <div class="form-layout">
  <div class="form-main">
  <form method="post" action="${pageContext.request.contextPath}/plantAction">
    <input type="hidden" name="op" value="add">
    <table>
      <tr><td class="label">* 中文名</td><td><input type="text" name="cn_name" value="<%= v[0] %>"></td></tr>
      <tr><td class="label">* 拉丁名</td><td><input type="text" id="latinInput" name="latin_name" value="<%= v[1] %>" pattern="[A-Za-z]+([ .-]+[A-Za-z]+)*" title="拉丁名只能包含英文字母、空格、连字符和点号"></td></tr>
      <tr><td class="label">俗名</td><td><input type="text" name="aliases" value="<%= v[2] %>"></td></tr>
      <tr><td class="label">* 界</td><td><input type="text" name="kingdom" value="<%= v[3] %>"></td></tr>
      <tr><td class="label">* 门</td><td><input type="text" name="phylum" value="<%= v[4] %>"></td></tr>
      <tr><td class="label">* 纲</td><td><input type="text" name="klass" value="<%= v[5] %>"></td></tr>
      <tr><td class="label">* 目</td><td><input type="text" name="order" value="<%= v[6] %>"></td></tr>
      <tr><td class="label">* 科</td><td><input type="text" name="family" value="<%= v[7] %>"></td></tr>
      <tr><td class="label">* 属</td><td><input type="text" name="genus" value="<%= v[8] %>"></td></tr>
      <tr><td class="label">* 种</td><td><input type="text" name="species" value="<%= v[9] %>"></td></tr>
      <tr><td class="label">分布地</td><td><textarea name="distribution" rows="3"><%= v[10] %></textarea></td></tr>
      <tr><td class="label">习性</td><td><textarea name="habit" rows="3"><%= v[11] %></textarea></td></tr>
      <tr><td></td><td>
        <input type="submit" value="提交">
        <input type="button" value="取消" onclick="location.href='plant_list.jsp'">
      </td></tr>
    </table>
  </form>
  </div>
  <div class="form-side">
    <div class="photo-panel" id="photoPanel">
      <div class="photo-view">
        <img class="dz-preview" id="photoPreview" alt="">
        <div class="photo-placeholder">暂无照片，拖入图片即可显示。</div>
      </div>
      <div class="dropzone" id="photoDrop">
        <div class="dz-icon">＋</div>
        <div class="dz-title">把照片拖到这个框里</div>
        <p class="hint">或点击选择图片 · 填写拉丁名后拖入</p>
        <input type="file" id="photoFile" accept="image/*">
        <div class="dz-status" id="photoStatus"></div>
      </div>
    </div>
    <div class="card">
      <h3>植物照片</h3>
      <p class="hint">照片将作为该植物的配图显示在详情页，每株植物保留一张。</p>
    </div>
  </div>
  </div>
  <script>
    $(function () {
      initPhotoDrop({
        zone: '#photoDrop', file: '#photoFile', status: '#photoStatus',
        preview: '#photoPreview', latinField: '#latinInput'
      });
    });
  </script>
  </main>
</body>
</html>
