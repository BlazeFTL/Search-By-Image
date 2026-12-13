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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayOutputStream
import java.io.File

enum class Engine(val label: String, val home: String, val icon: ImageVector) {
    Lens("Google Lens", "https://lens.google.com/", Icons.Outlined.CenterFocusStrong),
    Yandex("Yandex", "https://yandex.com/", Icons.Outlined.TravelExplore),
    Lenso("Lenso.ai", "https://lenso.ai/", Icons.Outlined.Face),
    Bing("Bing", "https://www.bing.com/", Icons.Outlined.Search),
    TinEye("TinEye", "https://tineye.com/", Icons.Outlined.RemoveRedEye),
    DuckAI("Duck.ai", "https://duck.ai/", Icons.Outlined.SmartToy),
    Brave("Brave AI", "https://search.brave.com/ask", Icons.Outlined.Shield);

    val chat get() = this == DuckAI || this == Brave
}

private const val PROMPT = "Describe this image and suggest its source."

private fun safeCookies(adult: Boolean) = CookieManager.getInstance().run {
    setCookie("https://www.google.com", "PREF=f2=${if (adult) "8000000" else "0"}; domain=.google.com")
    setCookie("https://yandex.com", "yp=2147483647.sp.family%3A${if (adult) 0 else 2}; domain=.yandex.com")
    setCookie("https://www.bing.com", "SRCHHPGUSR=ADLT=${if (adult) "OFF" else "STRICT"}; domain=.bing.com")
}

/*
 * Upload page loaded under the engine's own origin.
 * Yandex, Bing, TinEye and the AI chat flows are adapted from AKS-Labs/CircleToSearch (GPL-3.0):
 * utils/ImageSearchUploader.kt and utils/AiChatUploader.kt. If an engine breaks, check those files first.
 */
private fun uploadPage(e: Engine, data: String, adult: Boolean): String {
    val run = when (e) {
        Engine.Lens -> "const f=form('https://lens.google.com/v3/upload?ep=ccm&re=dcsp&safe=${if (adult) "off" else "active"}&st='+Date.now()),i=add(f,'encoded_image');i.type='file';const t=new DataTransfer();t.items.add(file);i.files=t.files;f.submit()"
        Engine.Yandex -> """const r=await fetch('https://yandex.com/images-apphost/image-download?cbird=111&images_avatars_size=preview&images_avatars_namespace=images-cbir',{method:'POST',body:file});
if(!r.ok)throw Error('HTTP '+r.status);const j=await r.json();
location.replace('https://yandex.com/images/search?rpt=imageview&url='+encodeURIComponent(j.sizes.orig.path)+'&cbir_id='+encodeURIComponent(j.cbir_id)+'&cbir_page=search-by-image')"""
        Engine.TinEye -> """const b=new FormData();b.append('image',file);
const r=await fetch('https://tineye.com/api/v1/result_json/?sort=score&order=desc',{method:'POST',body:b,credentials:'include'});
if(!r.ok)throw Error('HTTP '+r.status);const j=await r.json();
location.replace('https://tineye.com/search/'+j.query_hash+'?sort=score&order=desc')"""
        // Bing needs both fields; without cbir=sbi it shows a page with no visual results.
        else -> "const f=form('https://www.bing.com/images/search?view=detailv2&iss=sbiupload&FORM=SBIIDP');add(f,'cbir','sbi');add(f,'imageBin',d);f.submit()"
    }
    return """<meta name="viewport" content="width=device-width"><body>Uploading…<script>
(async()=>{const d='$data',file=new File([Uint8Array.from(atob(d),c=>c.charCodeAt(0))],'image.jpg',{type:'image/jpeg'});
const form=a=>{const f=document.createElement('form');f.method='post';f.enctype='multipart/form-data';f.action=a;document.body.appendChild(f);return f};
const add=(f,n,v)=>{const i=document.createElement('input');i.type='hidden';i.name=n;if(v)i.value=v;f.appendChild(i);return i};
$run
})().catch(e=>document.body.textContent='Upload failed: '+e.message)</script>"""
}

/** AI chats: attach the image, type the prompt, press send. */
private fun chatScript(e: Engine, data: String): String {
    val send = if (e == Engine.Brave) "button[aria-label=\"Ask\"]" else "button[type=submit]"
    return """(()=>{if(window.sbi||sessionStorage.sbi)return;window.sbi=1;let n=0,a=0;const t=setInterval(()=>{if(++n>120)return clearInterval(t);
const i=document.querySelector('input[type=file]'),m=document.querySelector('textarea');if(!i||!m)return;
if(!a){const x=new DataTransfer();x.items.add(new File([Uint8Array.from(atob('$data'),c=>c.charCodeAt(0))],'image.jpg',{type:'image/jpeg'}));i.files=x.files;i.dispatchEvent(new Event('change',{bubbles:true}));a=n;return}
if(m.value!=='$PROMPT'){Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,'value').set.call(m,'$PROMPT');m.dispatchEvent(new Event('input',{bubbles:true}));return}
const s=[...document.querySelectorAll('$send')].find(b=>!b.disabled);
if(s&&n-a>4){s.click();sessionStorage.sbi=1;clearInterval(t)}else if(n-a>12)a=0},500)})()"""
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
                if (e.chat) { v.evaluateJavascript(chatScript(e, data), null); return }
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
        if (e == Engine.Lenso || e.chat) loadUrl(e.home)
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
            PrimaryScrollableTabRow(
                selectedTabIndex = tabs.indexOf(tab), modifier = Modifier.navigationBarsPadding(), edgePadding = 8.dp
            ) {
                tabs.forEach { e ->
                    Tab(selected = tab == e, onClick = { tab = e },
                        text = { Text(e.label, maxLines = 1) }, icon = { Icon(e.icon, null) })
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
