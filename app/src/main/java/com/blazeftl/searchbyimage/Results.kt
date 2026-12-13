@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.blazeftl.searchbyimage

import android.annotation.SuppressLint
import android.content.*
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import android.view.ViewGroup
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayOutputStream
import java.io.File

enum class Engine(val label: String, val home: String) {
    Lens("Google Lens", "https://lens.google.com/"),
    Yandex("Yandex", "https://yandex.com/"),
    Lenso("Lenso.ai", "https://lenso.ai/"),
    Bing("Bing", "https://www.bing.com/")
}

private fun safeCookies(adult: Boolean) = CookieManager.getInstance().run {
    setCookie("https://www.google.com", "PREF=f2=${if (adult) "8000000" else "0"}; domain=.google.com")
    setCookie("https://yandex.com", "yp=2147483647.sp.family%3A${if (adult) 0 else 2}; domain=.yandex.com")
    setCookie("https://www.bing.com", "SRCHHPGUSR=ADLT=${if (adult) "OFF" else "STRICT"}; domain=.bing.com")
}

/** Auto-submitting upload form, loaded under the engine's own origin. */
private fun uploadPage(e: Engine, data: String, adult: Boolean): String {
    val safe = if (adult) "off" else "active"
    val (action, field) = when (e) {
        Engine.Lens -> "https://lens.google.com/v3/upload?ep=ccm&re=dcsp&safe=$safe&st=${System.currentTimeMillis()}" to "encoded_image"
        Engine.Yandex -> "https://yandex.com/images/search?rpt=imageview" to "upfile"
        else -> "https://www.bing.com/images/search?view=detailv2&iss=sbiupload&FORM=SBIIDP&sbisrc=ImgPaste&adlt=${if (adult) "off" else "strict"}" to "imageBin"
    }
    val fill = if (e == Engine.Bing) "i.type='hidden';i.value=d;"
    else "i.type='file';const t=new DataTransfer();t.items.add(new File([Uint8Array.from(atob(d),c=>c.charCodeAt(0))],'image.jpg',{type:'image/jpeg'}));i.files=t.files;"
    return """<meta name="viewport" content="width=device-width"><form method="post" enctype="multipart/form-data" action="${action.replace("&", "&amp;")}"></form>
<script>const d='$data',f=document.forms[0],i=document.createElement('input');i.name='$field';${fill}f.appendChild(i);f.submit()</script>"""
}

private fun injectFile(data: String) = """(()=>{let n=0;const t=setInterval(()=>{const i=document.querySelector('input[type=file]');
if(i){const x=new DataTransfer();x.items.add(new File([Uint8Array.from(atob('$data'),c=>c.charCodeAt(0))],'image.jpg',{type:'image/jpeg'}));
i.files=x.files;i.dispatchEvent(new Event('change',{bubbles:true}));clearInterval(t)}if(++n>40)clearInterval(t)},500)})()"""

@SuppressLint("SetJavaScriptEnabled")
private fun createWeb(c: Context, e: Engine, data: String, file: Uri, adult: Boolean, progress: (Int) -> Unit) =
    WebView(c).apply {
        layoutParams = ViewGroup.LayoutParams(-1, -1)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.userAgentString = settings.userAgentString.replace("; wv", "").replace("Version/4.0 ", "")
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        var done = false
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) =
                r.url.scheme != "http" && r.url.scheme != "https"

            override fun onPageFinished(v: WebView, url: String) {
                if (done) return
                if (e == Engine.Lenso) { done = true; v.evaluateJavascript(injectFile(data), null) }
                else if (url.startsWith("http") && url != e.home) { done = true; v.clearHistory() }
            }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView, p: Int) = progress(p)
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                cb.onReceiveValue(arrayOf(file)); return true
            }
        }
        if (e == Engine.Lenso) loadUrl(e.home)
        else loadDataWithBaseURL(e.home, uploadPage(e, data, adult), "text/html", "utf-8", null)
    }

@Composable
fun Results(image: Bitmap, first: Engine, adult: Boolean, back: () -> Unit) {
    val context = LocalContext.current
    val tabs = remember { listOf(first) + Engine.entries.filter { it != first } }
    var tab by remember { mutableStateOf(first) }
    val progress = remember { mutableStateMapOf<Engine, Int>() }
    val webs = remember { mutableMapOf<Engine, WebView>() }
    val data = remember {
        safeCookies(adult)
        val bytes = ByteArrayOutputStream().also { image.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        File(context.cacheDir, "search.jpg").writeBytes(bytes)
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
    DisposableEffect(Unit) { onDispose { webs.values.forEach { it.destroy() } } }
    BackHandler { webs[tab]?.takeIf { it.canGoBack() }?.goBack() ?: back() }

    fun url() = webs[tab]?.url?.takeIf { it.startsWith("http") } ?: tab.home

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tab.label) },
                navigationIcon = { IconButton(back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                actions = {
                    IconButton({
                        context.getSystemService(ClipboardManager::class.java)
                            .setPrimaryClip(ClipData.newPlainText("link", url()))
                    }) { Icon(Icons.Outlined.ContentCopy, "Copy link") }
                    IconButton({
                        context.startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url()), null))
                    }) { Icon(Icons.Outlined.Share, "Share link") }
                    IconButton({
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url()))) }
                    }) { Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Open in browser") }
                })
        },
        bottomBar = {
            ShortNavigationBar {
                tabs.forEach { e ->
                    ShortNavigationBarItem(
                        selected = tab == e, onClick = { tab = e }, label = { Text(e.label, maxLines = 1) },
                        icon = {
                            Icon(when (e) {
                                Engine.Lens -> Icons.Outlined.CenterFocusStrong
                                Engine.Yandex -> Icons.Outlined.TravelExplore
                                Engine.Lenso -> Icons.Outlined.Face
                                Engine.Bing -> Icons.Outlined.Search
                            }, null)
                        })
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            key(tab) {
                AndroidView({ c ->
                    webs.getOrPut(tab) {
                        val e = tab
                        createWeb(c, e, data, cacheUri(c, "search.jpg"), adult) { progress[e] = it }
                    }.also { (it.parent as? ViewGroup)?.removeView(it) }
                }, Modifier.fillMaxSize())
            }
            val p = progress[tab] ?: 0
            if (p < 100) LinearWavyProgressIndicator(progress = { p / 100f }, modifier = Modifier.fillMaxWidth())
            if (p < 60) LoadingIndicator(Modifier.align(Alignment.Center).size(72.dp))
        }
    }
}
