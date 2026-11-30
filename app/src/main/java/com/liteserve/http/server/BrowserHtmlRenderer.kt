package com.liteserve.http.server

import com.liteserve.http.AppMetadata
import com.liteserve.http.i18n.AppStrings
import com.liteserve.http.i18n.StringsRegistry
import com.liteserve.http.model.BrowserSortBy
import com.liteserve.http.model.BrowserTheme
import com.liteserve.http.model.ServerConfig
import com.liteserve.http.model.VirtualFileItem
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BrowserHtmlRenderer {

    private val dateFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)
    }

    fun renderDirectory(
        relativePath: String,
        items: List<VirtualFileItem>,
        config: ServerConfig,
        strings: AppStrings = StringsRegistry.resolve(config.appLanguage)
    ): String {
        val sorted = sortItems(items, config.browserSortBy)
        val displayPath = if (relativePath.isEmpty()) "/" else "/$relativePath/"
        val title = escapeHtml(config.browserTitle)
        val allowUpload = config.effectiveAllowUpload
        val allowMkdir = config.effectiveAllowCreateFolder
        val allowDelete = config.effectiveAllowDelete
        val allowZip = config.allowZipDownload && sorted.isNotEmpty()
        val showToolbar = config.browserShowSearch || allowUpload || allowMkdir || allowZip
        val encodedBase = encodePathSegments(relativePath)
        val colCount = 3 + (if (allowZip) 1 else 0) + (if (allowDelete) 1 else 0)

        val itemWord = if (sorted.size == 1) strings.webItemSingular else strings.webItemsSuffix

        val sb = StringBuilder(4096)
        sb.append("<!doctype html>\n<html lang=\"").append(strings.langCode).append("\"")
        when (config.browserTheme) {
            BrowserTheme.LIGHT -> sb.append(" data-theme=\"light\"")
            BrowserTheme.DARK -> sb.append(" data-theme=\"dark\"")
            BrowserTheme.AUTO -> Unit
        }
        sb.append(">\n<head>\n")
        sb.append("<meta charset=\"utf-8\">\n")
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n")
        sb.append("<title>").append(title).append(" — ").append(escapeHtml(displayPath)).append("</title>\n")
        sb.append("<style>\n")
        sb.append(MINIMAL_CSS)
        sb.append("</style>\n</head>\n<body>\n")
        sb.append("<main class=\"wrap\">\n")

        // Header
        sb.append("<header class=\"head\">\n")
        sb.append("<div class=\"head-row\">\n")
        sb.append("<h1>").append(title).append("</h1>\n")
        sb.append("<span class=\"meta\">").append(sorted.size).append(' ').append(escapeHtml(itemWord)).append("</span>\n")
        sb.append("</div>\n")
        sb.append(renderBreadcrumbs(relativePath))
        sb.append("</header>\n")

        // Minimal toolbar
        if (showToolbar) {
            sb.append("<div class=\"bar\">\n")
            if (config.browserShowSearch) {
                sb.append("<input id=\"q\" class=\"search\" type=\"search\" placeholder=\"")
                    .append(escapeAttr(strings.webSearchPlaceholder))
                    .append("\" autocomplete=\"off\">\n")
            } else {
                sb.append("<div class=\"spacer\"></div>\n")
            }
            if (allowUpload || allowMkdir || allowZip) {
                sb.append("<div class=\"actions\">\n")
                if (allowZip) {
                    sb.append("<button type=\"button\" class=\"btn btn-primary\" id=\"btn-zip\" hidden>")
                        .append(escapeHtml(strings.webBtnZip)).append(" (0)</button>\n")
                    sb.append("<button type=\"button\" class=\"btn\" id=\"btn-clear-sel\" hidden>")
                        .append(escapeHtml(strings.webBtnClear)).append("</button>\n")
                }
                if (allowMkdir) {
                    sb.append("<button type=\"button\" class=\"btn\" id=\"btn-mkdir\">")
                        .append(escapeHtml(strings.webBtnFolder)).append("</button>\n")
                }
                if (allowUpload) {
                    sb.append("<button type=\"button\" class=\"btn btn-primary\" id=\"btn-upload\">")
                        .append(escapeHtml(strings.webBtnUpload)).append("</button>\n")
                    sb.append("<input id=\"file-input\" type=\"file\" multiple hidden>\n")
                }
                sb.append("</div>\n")
            }
            sb.append("</div>\n")
            if (allowUpload) {
                sb.append("<div id=\"progress-wrap\" class=\"progress-wrap\" hidden><div id=\"progress-bar\" class=\"progress-bar\"></div><span id=\"progress-text\" class=\"progress-text\"></span></div>\n")
            }
        }

        // File List
        sb.append("<section class=\"list-wrap\">\n")
        sb.append("<table class=\"files\" id=\"files\">\n")
        sb.append("<thead><tr>")
        if (allowZip) {
            sb.append("<th class=\"col-chk\"><input type=\"checkbox\" id=\"chk-all\" aria-label=\"")
                .append(escapeAttr(strings.webSelectAllAria)).append("\"></th>")
        }
        sb.append("<th class=\"col-name\" data-sort=\"name\">").append(escapeHtml(strings.webColName)).append("</th>")
        sb.append("<th class=\"col-size\" data-sort=\"size\">").append(escapeHtml(strings.webColSize)).append("</th>")
        sb.append("<th class=\"col-date\" data-sort=\"date\">").append(escapeHtml(strings.webColModified)).append("</th>")
        if (allowDelete) {
            sb.append("<th class=\"col-act\"></th>")
        }
        sb.append("</tr></thead>\n<tbody>\n")

        // Parent link
        if (relativePath.isNotEmpty()) {
            val parentPath = relativePath.substringBeforeLast('/', "")
            val parentHref = if (parentPath.isEmpty()) "/" else "/${encodePathSegments(parentPath)}/"
            sb.append("<tr class=\"parent-row\" data-static=\"1\">")
            if (allowZip) sb.append("<td class=\"col-chk\"></td>")
            sb.append("<td class=\"col-name\" colspan=\"").append(colCount - (if (allowZip) 1 else 0)).append("\">")
            sb.append("<a class=\"item-link\" href=\"").append(parentHref).append("\">")
            sb.append(ICON_UP).append("<span>..</span></a></td></tr>\n")
        }

        if (sorted.isEmpty()) {
            sb.append("<tr class=\"empty-row\" data-static=\"1\"><td colspan=\"")
                .append(colCount)
                .append("\">").append(escapeHtml(strings.webEmptyFolder)).append("</td></tr>\n")
        } else {
            val fmt = dateFormatter.get()!!
            for (item in sorted) {
                val encodedName = encodeSegment(item.name)
                val href = buildString {
                    append('/')
                    if (encodedBase.isNotEmpty()) {
                        append(encodedBase).append('/')
                    }
                    append(encodedName)
                    if (item.isDirectory) append('/')
                }
                val safeName = escapeHtml(item.name)
                val sizeLabel = if (item.isDirectory) "—" else formatSize(item.size)
                val dateLabel = if (item.lastModified > 0L) fmt.format(Date(item.lastModified)) else "—"

                sb.append("<tr class=\"entry\" data-name=\"").append(escapeAttr(item.name.lowercase()))
                    .append("\" data-dir=\"").append(if (item.isDirectory) "1" else "0")
                    .append("\" data-size=\"").append(item.size)
                    .append("\" data-date=\"").append(item.lastModified).append("\">")

                if (allowZip) {
                    sb.append("<td class=\"col-chk\"><input type=\"checkbox\" class=\"row-chk\" value=\"")
                        .append(escapeAttr(item.name)).append("\" aria-label=\"")
                        .append(escapeAttr(item.name)).append("\"></td>")
                }

                sb.append("<td class=\"col-name\"><a class=\"item-link\" href=\"").append(href).append("\">")
                sb.append(if (item.isDirectory) ICON_FOLDER else ICON_FILE)
                sb.append("<span class=\"fname\">").append(safeName)
                if (item.isDirectory) sb.append('/')
                sb.append("</span></a></td>")

                sb.append("<td class=\"col-size\">").append(sizeLabel).append("</td>")
                sb.append("<td class=\"col-date\">").append(dateLabel).append("</td>")

                if (allowDelete) {
                    sb.append("<td class=\"col-act\"><button type=\"button\" class=\"del-btn\" title=\"")
                        .append(escapeAttr(strings.webDeleteTitle))
                        .append("\" data-del=\"").append(escapeAttr(item.name)).append("\">&times;</button></td>")
                }
                sb.append("</tr>\n")
            }
        }

        sb.append("</tbody>\n</table>\n</section>\n")

        if (config.browserShowFooter) {
            sb.append("<footer class=\"foot\">")
                .append(escapeHtml(config.serverHeaderValue.ifBlank { AppMetadata.DEFAULT_SERVER_HEADER }))
                .append(" &middot; ")
                .append(escapeHtml(strings.webFooterBy))
                .append(" <a href=\"").append(AppMetadata.REPO_URL)
                .append("\" target=\"_blank\" rel=\"noopener noreferrer\">")
                .append(escapeHtml(AppMetadata.DEVELOPER_NAME))
                .append("</a></footer>\n")
        }

        sb.append("</main>\n")
        sb.append("<script>\n")
        sb.append(buildClientScript(allowZip, allowUpload, allowMkdir, allowDelete, strings))
        sb.append("</script>\n</body>\n</html>")
        return sb.toString()
    }

    fun renderError(
        statusCode: Int,
        statusText: String,
        message: String,
        config: ServerConfig,
        strings: AppStrings = StringsRegistry.resolve(config.appLanguage)
    ): String {
        val themeAttr = when (config.browserTheme) {
            BrowserTheme.LIGHT -> " data-theme=\"light\""
            BrowserTheme.DARK -> " data-theme=\"dark\""
            BrowserTheme.AUTO -> ""
        }
        return """
            <!doctype html>
            <html lang="${strings.langCode}"$themeAttr>
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <title>$statusCode $statusText</title>
            <style>
            $MINIMAL_CSS
            .err{padding:56px 0;text-align:center}
            .err-code{font-size:40px;font-weight:600;letter-spacing:-0.03em;margin:0 0 8px}
            .err-msg{color:var(--muted);margin:0 0 20px;font-size:15px}
            </style>
            </head>
            <body>
            <main class="wrap err">
            <p class="err-code">$statusCode</p>
            <p class="err-msg">${escapeHtml(message)}</p>
            <a class="btn" href="/">${escapeHtml(strings.webBackHome)}</a>
            </main>
            </body>
            </html>
        """.trimIndent()
    }

    private fun renderBreadcrumbs(relativePath: String): String {
        val sb = StringBuilder()
        sb.append("<nav class=\"crumbs\" aria-label=\"Path\">")
        sb.append("<a href=\"/\">/</a>")
        if (relativePath.isNotEmpty()) {
            val segments = relativePath.split('/').filter { it.isNotEmpty() }
            val acc = StringBuilder()
            for ((index, seg) in segments.withIndex()) {
                if (acc.isNotEmpty()) acc.append('/')
                acc.append(encodeSegment(seg))
                sb.append("<span class=\"sep\">/</span>")
                if (index == segments.lastIndex) {
                    sb.append("<span class=\"cur\">").append(escapeHtml(seg)).append("</span>")
                } else {
                    sb.append("<a href=\"/").append(acc).append("/\">").append(escapeHtml(seg)).append("</a>")
                }
            }
        }
        sb.append("</nav>\n")
        return sb.toString()
    }

    private fun sortItems(items: List<VirtualFileItem>, sortBy: BrowserSortBy): List<VirtualFileItem> {
        val comparator = when (sortBy) {
            BrowserSortBy.NAME_ASC -> compareBy<VirtualFileItem>({ !it.isDirectory }, { it.name.lowercase() })
            BrowserSortBy.NAME_DESC -> compareBy<VirtualFileItem>({ !it.isDirectory }).thenByDescending { it.name.lowercase() }
            BrowserSortBy.SIZE_DESC -> compareBy<VirtualFileItem>({ !it.isDirectory }).thenByDescending { it.size }.thenBy { it.name.lowercase() }
            BrowserSortBy.MODIFIED_DESC -> compareBy<VirtualFileItem>({ !it.isDirectory }).thenByDescending { it.lastModified }.thenBy { it.name.lowercase() }
        }
        return items.sortedWith(comparator)
    }

    private fun encodePathSegments(relativePath: String): String {
        if (relativePath.isEmpty()) return ""
        return relativePath.split('/')
            .filter { it.isNotEmpty() }
            .joinToString("/") { encodeSegment(it) }
    }

    private fun encodeSegment(segment: String): String {
        return URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
    }

    private fun formatSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    private fun escapeHtml(input: String): String = buildString(input.length) {
        for (c in input) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(c)
            }
        }
    }

    private fun escapeAttr(input: String): String = escapeHtml(input)

    private fun escapeJs(input: String): String = buildString(input.length) {
        for (c in input) {
            when (c) {
                '\\' -> append("\\\\")
                '\'' -> append("\\'")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("")
                else -> append(c)
            }
        }
    }

    private fun buildClientScript(
        allowZip: Boolean,
        allowUpload: Boolean,
        allowMkdir: Boolean,
        allowDelete: Boolean,
        s: AppStrings
    ): String {
        val zipLabel = escapeJs(s.webBtnZip)
        val promptFolder = escapeJs(s.webPromptFolder)
        val actionFailed = escapeJs(s.webActionFailed)
        val connError = escapeJs(s.webConnError)
        val uploading = escapeJs(s.webUploading)
        val uploadFailed = escapeJs(s.webUploadFailed)
        val confirmDel = escapeJs(s.webConfirmDeletePrefix)

        return """
(function(){
  var q=document.getElementById('q');
  var tbody=document.querySelector('#files tbody');
  function syncSelUI(){}
  if(q&&tbody){
    q.addEventListener('input',function(){
      var term=q.value.trim().toLowerCase();
      tbody.querySelectorAll('tr.entry').forEach(function(tr){
        tr.hidden=term!==''&&tr.dataset.name.indexOf(term)===-1;
      });
      syncSelUI();
    });
  }
  var sortState={key:'',asc:true};
  document.querySelectorAll('#files thead th[data-sort]').forEach(function(th){
    th.addEventListener('click',function(){
      var key=th.dataset.sort;
      sortState.asc=(sortState.key===key)?!sortState.asc:true;
      sortState.key=key;
      var rows=Array.from(tbody.querySelectorAll('tr.entry'));
      rows.sort(function(a,b){
        var da=Number(a.dataset.dir),db=Number(b.dataset.dir);
        if(da!==db)return db-da;
        var cmp=0;
        if(key==='name')cmp=a.dataset.name.localeCompare(b.dataset.name);
        else if(key==='size')cmp=Number(a.dataset.size)-Number(b.dataset.size);
        else if(key==='date')cmp=Number(a.dataset.date)-Number(b.dataset.date);
        return sortState.asc?cmp:-cmp;
      });
      rows.forEach(function(r){tbody.appendChild(r);});
    });
  });
  ${if (allowZip) """
  var chkAll=document.getElementById('chk-all');
  var btnZip=document.getElementById('btn-zip');
  var btnClear=document.getElementById('btn-clear-sel');
  function getSelected(){
    return Array.from(document.querySelectorAll('.row-chk:checked')).map(function(c){return c.value;});
  }
  syncSelUI=function(){
    var allBoxes=Array.from(document.querySelectorAll('tr.entry:not([hidden]) .row-chk'));
    var checkedVisible=allBoxes.filter(function(c){return c.checked;});
    var selCount=getSelected().length;
    if(chkAll){
      chkAll.checked=allBoxes.length>0&&checkedVisible.length===allBoxes.length;
      chkAll.indeterminate=checkedVisible.length>0&&checkedVisible.length<allBoxes.length;
    }
    if(btnZip){
      btnZip.hidden=selCount===0;
      btnZip.textContent='$zipLabel ('+selCount+')';
    }
    if(btnClear){btnClear.hidden=selCount===0;}
  };
  document.querySelectorAll('.row-chk').forEach(function(c){
    c.addEventListener('change',syncSelUI);
  });
  if(chkAll){
    chkAll.addEventListener('change',function(){
      var on=chkAll.checked;
      document.querySelectorAll('tr.entry:not([hidden]) .row-chk').forEach(function(c){c.checked=on;});
      syncSelUI();
    });
  }
  if(btnClear){
    btnClear.addEventListener('click',function(){
      document.querySelectorAll('.row-chk').forEach(function(c){c.checked=false;});
      syncSelUI();
    });
  }
  if(btnZip){
    btnZip.addEventListener('click',function(){
      var names=getSelected();
      if(!names.length)return;
      var form=document.createElement('form');
      form.method='POST';
      form.action='?action=zip';
      form.style.display='none';
      names.forEach(function(n){
        var inp=document.createElement('input');
        inp.type='hidden';
        inp.name='item';
        inp.value=n;
        form.appendChild(inp);
      });
      document.body.appendChild(form);
      form.submit();
      setTimeout(function(){form.remove();},1000);
    });
  }
  """ else ""}
  ${if (allowMkdir) """
  var btnMkdir=document.getElementById('btn-mkdir');
  if(btnMkdir){
    btnMkdir.addEventListener('click',function(){
      var name=prompt('$promptFolder');
      if(!name||!name.trim())return;
      fetch('?action=mkdir&name='+encodeURIComponent(name.trim()),{method:'POST'})
        .then(function(r){if(r.ok)location.reload();else r.text().then(function(t){alert(t||'$actionFailed');});})
        .catch(function(){alert('$connError');});
    });
  }
  """ else ""}
  ${if (allowUpload) """
  var btnUpload=document.getElementById('btn-upload');
  var fileInput=document.getElementById('file-input');
  var pWrap=document.getElementById('progress-wrap');
  var pBar=document.getElementById('progress-bar');
  var pText=document.getElementById('progress-text');
  function uploadFiles(files){
    if(!files||!files.length)return;
    var fd=new FormData();
    for(var i=0;i<files.length;i++)fd.append('file',files[i],files[i].name);
    var xhr=new XMLHttpRequest();
    xhr.open('POST','?action=upload',true);
    pWrap.hidden=false;pBar.style.width='0%';pText.textContent='$uploading';
    xhr.upload.onprogress=function(e){
      if(e.lengthComputable){
        var pct=Math.round((e.loaded/e.total)*100);
        pBar.style.width=pct+'%';
        pText.textContent=pct+'%';
      }
    };
    xhr.onload=function(){
      if(xhr.status>=200&&xhr.status<300){location.reload();}
      else{pWrap.hidden=true;alert(xhr.responseText||('$uploadFailed ('+xhr.status+')'));}
    };
    xhr.onerror=function(){pWrap.hidden=true;alert('$uploadFailed');};
    xhr.send(fd);
  }
  if(btnUpload&&fileInput){
    btnUpload.addEventListener('click',function(){fileInput.click();});
    fileInput.addEventListener('change',function(){uploadFiles(fileInput.files);});
    document.body.addEventListener('dragover',function(e){e.preventDefault();document.body.classList.add('drag');});
    document.body.addEventListener('dragleave',function(){document.body.classList.remove('drag');});
    document.body.addEventListener('drop',function(e){
      e.preventDefault();document.body.classList.remove('drag');
      if(e.dataTransfer&&e.dataTransfer.files)uploadFiles(e.dataTransfer.files);
    });
  }
  """ else ""}
  ${if (allowDelete) """
  document.querySelectorAll('.del-btn').forEach(function(btn){
    btn.addEventListener('click',function(){
      var name=btn.dataset.del;
      if(!confirm('$confirmDel "'+name+'"?'))return;
      fetch('?action=delete&name='+encodeURIComponent(name),{method:'POST'})
        .then(function(r){if(r.ok)location.reload();else r.text().then(function(t){alert(t||'$actionFailed');});})
        .catch(function(){alert('$connError');});
    });
  });
  """ else ""}
})();
        """.trimIndent()
    }

    private const val ICON_FOLDER = "<svg class=\"ic ic-dir\" viewBox=\"0 0 20 20\" fill=\"currentColor\" aria-hidden=\"true\"><path d=\"M2 5.5A1.5 1.5 0 0 1 3.5 4h4.17a1.5 1.5 0 0 1 1.06.44l1.03 1.03c.14.14.33.22.53.22H16.5A1.5 1.5 0 0 1 18 7.19V14.5a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 2 14.5v-9z\"/></svg>"
    private const val ICON_FILE = "<svg class=\"ic ic-file\" viewBox=\"0 0 20 20\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.5\" aria-hidden=\"true\"><path d=\"M5.5 3.5h5.8l3.2 3.2v9.8a1 1 0 0 1-1 1h-8a1 1 0 0 1-1-1v-12a1 1 0 0 1 1-1z\"/><path d=\"M11 3.5v3.5h3.5\"/></svg>"
    private const val ICON_UP = "<svg class=\"ic ic-file\" viewBox=\"0 0 20 20\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.6\" aria-hidden=\"true\"><path d=\"M10 15V5m0 0-4 4m4-4 4 4\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/></svg>"

    private val MINIMAL_CSS = """
:root{--bg:#ffffff;--fg:#18181b;--muted:#71717a;--line:#e4e4e7;--hover:#f4f4f5;--accent:#2563eb;--danger:#dc2626}
@media(prefers-color-scheme:dark){
  :root:not([data-theme="light"]){--bg:#111214;--fg:#f4f4f5;--muted:#a1a1aa;--line:#27272a;--hover:#1c1d21;--accent:#60a5fa;--danger:#f87171}
}
:root[data-theme="dark"]{--bg:#111214;--fg:#f4f4f5;--muted:#a1a1aa;--line:#27272a;--hover:#1c1d21;--accent:#60a5fa;--danger:#f87171}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--fg);font:14px/1.5 system-ui,-apple-system,Segoe UI,Roboto,sans-serif;-webkit-font-smoothing:antialiased}
body.drag{outline:2px dashed var(--accent);outline-offset:-8px}
.wrap{max-width:860px;margin:0 auto;padding:24px 18px 40px}
.head{margin-bottom:16px}
.head-row{display:flex;align-items:baseline;justify-content:space-between;gap:12px}
h1{margin:0;font-size:18px;font-weight:600;letter-spacing:-0.01em}
.meta{color:var(--muted);font-size:12px}
.crumbs{margin-top:6px;font-size:13px;color:var(--muted);word-break:break-all}
.crumbs a{color:var(--muted);text-decoration:none}
.crumbs a:hover{color:var(--fg);text-decoration:underline}
.crumbs .sep{margin:0 5px;opacity:.5}
.crumbs .cur{color:var(--fg);font-weight:500}
.bar{display:flex;align-items:center;justify-content:space-between;gap:10px;margin-bottom:12px;flex-wrap:wrap}
.spacer{flex:1}
.search{flex:1;min-width:160px;max-width:280px;padding:7px 10px;border:1px solid var(--line);border-radius:6px;background:transparent;color:var(--fg);font:inherit;outline:none}
.search:focus{border-color:var(--accent)}
.actions{display:flex;gap:8px;flex-wrap:wrap}
.btn{display:inline-flex;align-items:center;padding:7px 12px;border:1px solid var(--line);border-radius:6px;background:transparent;color:var(--fg);font:inherit;font-size:13px;cursor:pointer;text-decoration:none}
.btn[hidden]{display:none}
.btn:hover{background:var(--hover)}
.btn-primary{border-color:var(--accent);color:var(--accent)}
.progress-wrap{position:relative;height:24px;border:1px solid var(--line);border-radius:6px;overflow:hidden;margin-bottom:12px;display:flex;align-items:center;justify-content:center}
.progress-wrap[hidden]{display:none}
.progress-bar{position:absolute;left:0;top:0;bottom:0;background:var(--accent);opacity:.2;width:0;transition:width .1s}
.progress-text{position:relative;font-size:12px;color:var(--fg)}
.list-wrap{border-top:1px solid var(--line)}
.files{width:100%;border-collapse:collapse}
.files th{text-align:left;font-weight:500;font-size:12px;color:var(--muted);padding:9px 8px;border-bottom:1px solid var(--line);cursor:pointer;user-select:none}
.files th.col-chk{cursor:default}
.files th:hover:not(.col-chk){color:var(--fg)}
.files td{padding:9px 8px;border-bottom:1px solid var(--line);vertical-align:middle}
.files tbody tr:hover{background:var(--hover)}
.col-chk{width:32px;text-align:center}
.col-chk input{width:15px;height:15px;accent-color:var(--accent);cursor:pointer;vertical-align:middle}
.item-link{display:flex;align-items:center;gap:9px;color:inherit;text-decoration:none;word-break:break-word}
.item-link:hover .fname{color:var(--accent)}
.ic{width:16px;height:16px;flex:0 0 16px}
.ic-dir{color:var(--accent)}
.ic-file{color:var(--muted)}
.col-size{width:96px;text-align:right;color:var(--muted);white-space:nowrap;font-variant-numeric:tabular-nums}
.col-date{width:148px;text-align:right;color:var(--muted);white-space:nowrap;font-variant-numeric:tabular-nums}
.col-act{width:36px;text-align:right}
.files th.col-size,.files th.col-date{text-align:right}
.del-btn{border:none;background:transparent;color:var(--muted);font-size:18px;line-height:1;cursor:pointer;padding:2px 6px;border-radius:4px}
.del-btn:hover{color:var(--danger);background:var(--hover)}
.empty-row td{text-align:center;color:var(--muted);padding:28px 8px}
.foot{margin-top:20px;font-size:12px;color:var(--muted);text-align:center}
.foot a{color:inherit;text-decoration:none}
.foot a:hover{color:var(--fg);text-decoration:underline}
@media(max-width:560px){
  .wrap{padding:16px 12px 28px}
  .col-date{display:none}
  .col-size{width:76px}
}
    """.trimIndent() + "\n"
}
