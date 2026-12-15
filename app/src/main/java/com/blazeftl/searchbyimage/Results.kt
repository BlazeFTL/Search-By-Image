@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.blazeftl.searchbyimage

import android.annotation.SuppressLint
import android.content.*
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

enum class Engine(val label: String, val home: String, val icon: ImageVector) {
    Lens("Google Lens", "https://lens.google.com/", Icons.Outlined.CenterFocusStrong),
    Yandex("Yandex", "https://yandex.com/", Icons.Outlined.TravelExplore),
    Lenso("Lenso.ai", "https://lenso.ai/en", Icons.Outlined.Face),
    Bing("Bing", "https://www.bing.com/", Icons.Outlined.Search),
    TinEye("TinEye", "https://tineye.com/", Icons.Outlined.RemoveRedEye),
    DuckAI("Duck.ai", "https://duck.ai/", Icons.Outlined.SmartToy),
    Brave("Brave AI", "https://search.brave.com/ask", Icons.Outlined.Shield);

    val chat get() = this == DuckAI || this == Brave
}

private val OWN = mapOf(
    Engine.Lens to Regex("""(^|\.)(google\.[a-z.]{2,6}|gstatic\.com|googleapis\.com)$"""),
    Engine.Yandex to Regex("""(^|\.)(yandex\.[a-z.]{2,6}|ya\.ru|yastatic\.net)$"""),
    Engine.Lenso to Regex("""(^|\.)lenso\.ai$"""),
    Engine.Bing to Regex("""(^|\.)(bing\.com|microsoft\.com|live\.com|microsoftonline\.com)$"""),
    Engine.TinEye to Regex("""(^|\.)tineye\.com$"""),
    Engine.DuckAI to Regex("""(^|\.)(duck\.ai|duckduckgo\.com)$"""),
    Engine.Brave to Regex("""(^|\.)brave\.com$"""))

private val AUTH = Regex("""(^|\.)(accounts\.google\.com|accounts\.youtube\.com|appleid\.apple\.com|login\.live\.com|login\.microsoftonline\.com)$""")

private const val PAUSE_MEDIA = "document.querySelectorAll('video,audio').forEach(m=>m.pause())"

// Requests and elements uBlock Origin blocks in a browser (from its logger). Sub-resources only.
private val BLOCKED = Regex(
    """//([a-z0-9-]+\.)*(googletagmanager\.com|google-analytics\.com|bzrcdn\.openai\.com|bat\.bing\.com|clarity\.ms|browser\.events\.data\.microsoft\.com|improving\.duckduckgo\.com|mc\.yandex\.(ru|com)|csp\.yandex\.net|p\.typekit\.net)/|//([a-z0-9-]+\.)*yandex\.(com|ru)/(clck/|ads/system/context\.js)|[?&]sentry_version=|/particles(\.min)?\.js|^https://lenso\.ai/[a-z0-9]{4}/$""",
    RegexOption.IGNORE_CASE)

private const val ANALYTICS_STUB = "(()=>{const w=window,n=()=>{};w.ga=w.ga||n;w.gtag=w.gtag||n;const d=w.dataLayer=w.dataLayer||[];d.push=o=>{if(o&&typeof o.eventCallback==='function'){setTimeout(o.eventCallback,1);o.eventCallback=n}}})()"

private fun blocked(url: String): WebResourceResponse {
    val (type, body) = when {
        "googletagmanager.com" in url || "google-analytics.com" in url -> "text/javascript" to ANALYTICS_STUB
        "p.typekit.net" in url -> "text/css" to ""
        else -> "text/javascript" to ""
    }
    return WebResourceResponse(type, "utf-8", ByteArrayInputStream(body.toByteArray()))
}

private const val HIDE = """#usage-metrics-notice,.download-cta,[data-test="cookie-banner"],#wcp-consent-banner,img[width="728"][height="90"],a.HeaderNav-Tab[href$="&promo=force_neuro"],button.btn[data-openuri*="/4/"],[href^="https://wap4dollar.com/ad/nonadult/serve.php"],.nav-item[href^="https://candyai.gg/"],.kln>a[href^="https://www.polybuzz.ai/"],.gliaplayer-container,.advboxemb,#zdn-adblock-overlay,#TapatalkFooterDesktopAds{display:none!important}"""

private val PAGE_JS = """(()=>{const c=${JSONObject.quote(HIDE)};
try{const s=new CSSStyleSheet();s.replaceSync(c);document.adoptedStyleSheets=[...document.adoptedStyleSheets,s]}catch(x){const s=document.createElement('style');s.textContent=c;(document.head||document.documentElement).appendChild(s)}
if(!window.chrome)window.chrome={app:{isInstalled:false},loadTimes:function(){return{}},csi:function(){return{}}}})();"""

const val DEFAULT_PROMPT = "Describe this image and suggest its source."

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
    return """<meta name="viewport" content="width=device-width"><body><script>
(async()=>{const d='$data',file=new File([Uint8Array.from(atob(d),c=>c.charCodeAt(0))],'image.jpg',{type:'image/jpeg'});
const form=a=>{const f=document.createElement('form');f.style.display='none';f.method='post';f.enctype='multipart/form-data';f.action=a;document.body.appendChild(f);return f};
const add=(f,n,v)=>{const i=document.createElement('input');i.type='hidden';i.name=n;if(v)i.value=v;f.appendChild(i);return i};
$run
})().catch(e=>document.body.textContent='Upload failed: '+e.message)</script>"""
}

/** AI chats: attach the image as soon as the composer exists, type the prompt, press send. */
private fun chatScript(e: Engine, data: String, prompt: String): String {
    val send = if (e == Engine.Brave) "button[aria-label=\"Ask\"]" else "button[type=submit]"
    // An early attach can be lost before the page is interactive, so retry until the page reacts to it.
    return """(()=>{if(window.sbi||sessionStorage.sbi)return;window.sbi=1;
const f=new File([Uint8Array.from(atob('$data'),c=>c.charCodeAt(0))],'image.jpg',{type:'image/jpeg'});
const seen=()=>document.querySelectorAll('img[src^="blob:"],img[src^="data:image/jpeg"],img[src^="data:image/webp"]').length;
const q=${JSONObject.quote(prompt)};
let n=0,a=0,ok=0,el,base=0,late=0;const t=setInterval(()=>{if(++n>600)return clearInterval(t);
const m=document.querySelector('textarea'),s=[...document.querySelectorAll('$send')].find(b=>!b.disabled);
if(!ok){const i=document.querySelector('input[type=file]');
if(a&&(seen()>base||(i===el&&!i.files.length)||(late&&s&&n-a>=20))){ok=1;console.log('sbi attached')}
else if(i&&document.readyState!=='loading'&&(!a||n-a>=25)){if(!a)base=seen();el=i;late=document.readyState==='complete';
const x=new DataTransfer();x.items.add(f);i.files=x.files;i.dispatchEvent(new Event('change',{bubbles:true}));a=n;console.log('sbi attach')}
return}
if(!m)return;
if(m.value!==q){Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,'value').set.call(m,q);m.dispatchEvent(new Event('input',{bubbles:true}));return}
if(s&&n-a>=15){s.click();sessionStorage.sbi=1;clearInterval(t);console.log('sbi sent')}},100)})()"""
}

private fun injectFile(data: String) = """(()=>{let n=0;const t=setInterval(()=>{const i=document.querySelector('input[type=file]');
if(i){const x=new DataTransfer();x.items.add(new File([Uint8Array.from(atob('$data'),c=>c.charCodeAt(0))],'image.jpg',{type:'image/jpeg'}));
i.files=x.files;i.dispatchEvent(new Event('change',{bubbles:true}));clearInterval(t)}if(++n>40)clearInterval(t)},500)})()"""

private val logs = mutableMapOf<Engine, StringBuffer>()

private val CHROME = Regex("""Chrome/(\d+)""")

private fun probe(ua: String, log: (String) -> Unit) = Thread {
    val t = SystemClock.elapsedRealtime()
    runCatching {
        val ip = java.net.InetAddress.getAllByName("lenso.ai").joinToString { it.hostAddress.orEmpty() }
        val dns = SystemClock.elapsedRealtime() - t
        val c = java.net.URL("https://lenso.ai/en").openConnection() as java.net.HttpURLConnection
        c.setRequestProperty("User-Agent", ua)
        c.connectTimeout = 30_000
        c.readTimeout = 90_000
        c.instanceFollowRedirects = false
        val code = c.responseCode
        log("sbi probe dns ${dns}ms [$ip] http $code ${SystemClock.elapsedRealtime() - t - dns}ms")
        c.disconnect()
    }.onFailure { log("sbi probe fail $it ${SystemClock.elapsedRealtime() - t}ms") }
}.start()

private fun disguise(w: WebView, desktop: Boolean, log: (String) -> Unit) {
    val s = w.settings
    val major = CHROME.find(s.userAgentString)?.groupValues?.get(1) ?: "140"
    s.userAgentString = if (desktop) "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.0.0 Safari/537.36"
    else "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.0.0 Mobile Safari/537.36"
    val full = WebViewCompat.getCurrentWebViewPackage(w.context)?.versionName ?: "$major.0.0.0"
    fun brand(n: String, v: String, f: String) =
        UserAgentMetadata.BrandVersion.Builder().setBrand(n).setMajorVersion(v).setFullVersion(f).build()
    runCatching {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
            val m = UserAgentMetadata.Builder().setBrandVersionList(listOf(
                brand("Chromium", major, full), brand("Not.A/Brand", "24", "24.0.0.0"), brand("Google Chrome", major, full)))
            if (desktop) m.setPlatform("Windows").setPlatformVersion("10.0.0").setMobile(false)
            WebSettingsCompat.setUserAgentMetadata(s, m.build())
            log("sbi ch ok")
        } else log("sbi ch unsupported")
    }.onFailure { log("sbi ch fail $it") }
    runCatching {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(s, emptySet())
            log("sbi xrw ok")
        } else log("sbi xrw unsupported")
    }.onFailure { log("sbi xrw fail $it") }
    runCatching {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(w, PAGE_JS, setOf("*"))
            log("sbi js ok")
        } else log("sbi js unsupported")
    }.onFailure { log("sbi js fail $it") }
    log("sbi ua ${s.userAgentString}")
}


@SuppressLint("SetJavaScriptEnabled")
private fun createWeb(c: Context, e: Engine, data: String, file: Uri, adult: Boolean, prompt: String, progress: (Int) -> Unit, open: (String) -> Unit) =
    WebView(c).apply {
        layoutParams = ViewGroup.LayoutParams(-1, -1)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        // Brave's mobile /ask page has no image composer, so it gets a desktop identity.
        if (e == Engine.Brave) {
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
        }
        var done = false
        var gesture = 0L
        val start = SystemClock.elapsedRealtime()
        val buffer = StringBuffer().also { logs[e] = it }
        fun log(m: String) {
            if (buffer.length < 40_000 || "sbi " in m) buffer.append("+${SystemClock.elapsedRealtime() - start} ${m.take(160)}\n")
        }
        disguise(this, e == Engine.Brave) { log(it) }
        if (e == Engine.Lenso) probe(settings.userAgentString) { log(it) }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                val u = r.url
                if (u.scheme != "http" && u.scheme != "https") return true
                if (!r.isForMainFrame) return false
                val now = SystemClock.elapsedRealtime()
                if (r.hasGesture()) gesture = now
                val host = u.host.orEmpty()
                if (host.endsWith("google.com") && u.path == "/url") {
                    val t = u.getQueryParameter("q") ?: u.getQueryParameter("url")
                    if (t != null && t.startsWith("http")) { open(t); return true }
                }
                if (OWN.getValue(e).containsMatchIn(host) || AUTH.containsMatchIn(host)) return false
                if (r.hasGesture() || now - gesture < 5000) { open(u.toString()); return true }
                return false
            }

            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                val u = r.url.toString()
                val block = !r.isForMainFrame && BLOCKED.containsMatchIn(u)
                log("${if (block) "BLOCK" else r.method} $u")
                return if (block) blocked(u) else null
            }

            override fun onPageStarted(v: WebView, url: String, favicon: Bitmap?) = log("START $url")
            override fun onPageCommitVisible(v: WebView, url: String) {
                log("VISIBLE $url")
                // Don't wait for every resource to finish before attaching.
                if (e.chat) v.evaluateJavascript(chatScript(e, data, prompt), null)
            }
            override fun onReceivedError(v: WebView, r: WebResourceRequest, error: WebResourceError) =
                log("ERROR ${error.description} ${r.url}")
            override fun onReceivedHttpError(v: WebView, r: WebResourceRequest, res: WebResourceResponse) =
                log("HTTP ${res.statusCode} ${r.url}")

            override fun onPageFinished(v: WebView, url: String) {
                log("DONE $url")
                if (e.chat) { v.evaluateJavascript(chatScript(e, data, prompt), null); return }
                if (done) return
                if (e == Engine.Lenso) { done = true; v.evaluateJavascript(injectFile(data), null) }
                else if (url.startsWith("http") && url != e.home) { done = true; v.clearHistory() }
            }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                log("CONSOLE ${m.message()}")
                return false
            }

            override fun onProgressChanged(v: WebView, p: Int) {
                val u = v.url
                // Keep the top bar up while the upload page is still sending.
                val sending = !e.chat && e != Engine.Lenso && (u == null || u == e.home || !u.startsWith("http"))
                progress(if (sending) p.coerceAtMost(30) else p)
            }
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                cb.onReceiveValue(arrayOf(file)); return true
            }
        }
        if (e == Engine.Lenso || e.chat) loadUrl(e.home)
        else loadDataWithBaseURL(e.home, uploadPage(e, data, adult), "text/html", "utf-8", null)
    }

@SuppressLint("SetJavaScriptEnabled")
private fun createOverlay(c: Context, url: String, bg: Int, progress: (Int) -> Unit) =
    WebView(c).apply {
        layoutParams = ViewGroup.LayoutParams(-1, -1)
        setBackgroundColor(bg)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        disguise(this, false) {}
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) =
                r.url.scheme != "http" && r.url.scheme != "https"

            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                val u = r.url.toString()
                return if (!r.isForMainFrame && BLOCKED.containsMatchIn(u)) blocked(u) else null
            }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView, p: Int) = progress(p)
        }
        loadUrl(url)
    }

@Composable
fun Results(image: Bitmap, config: Config, back: () -> Unit) {
    val context = LocalContext.current
    val first = remember { Engine.valueOf(config.preferred) }
    val adult = remember { config.adult }
    val prompt = remember { config.prompt.ifBlank { DEFAULT_PROMPT } }
    val tabs = remember { listOf(first) + Engine.entries.filter { it != first && it.name !in config.hiddenEngines } }
    var tab by remember { mutableStateOf(first) }
    val progress = remember { mutableStateMapOf<Engine, Int>() }
    val webs = remember { mutableMapOf<Engine, WebView>() }
    val data = remember {
        safeCookies(adult)
        val bytes = ByteArrayOutputStream().also { image.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        File(context.cacheDir, "search.jpg").writeBytes(bytes)
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
    // AI chats get a smaller copy so it uploads faster.
    val small = remember {
        lazy {
            val max = maxOf(image.width, image.height)
            val b = if (max <= 1024) image else Bitmap.createScaledBitmap(
                image, (image.width * 1024 / max).coerceAtLeast(1), (image.height * 1024 / max).coerceAtLeast(1), true)
            val out = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }
    }
    val loaded = remember { mutableStateListOf(first) }
    // Preload the tabs chosen in Settings, each one some seconds after the previous has loaded.
    LaunchedEffect(Unit) {
        var previous = first
        for (e in tabs.drop(1).filter { it.name in config.preload }) {
            if (config.delaySec > 0) {
                withTimeoutOrNull(20_000) { snapshotFlow { progress[previous] }.first { it == 100 } }
                delay(config.delaySec * 1000L)
            }
            if (e !in loaded) loaded.add(e)
            previous = e
        }
    }
    val overlays = remember { mutableStateListOf<String>() }
    val ovWebs = remember { mutableMapOf<String, WebView>() }
    val ovProgress = remember { mutableStateMapOf<String, Int>() }
    var shown by remember { mutableStateOf<String?>(null) }
    val bg = MaterialTheme.colorScheme.surface.toArgb()
    DisposableEffect(Unit) { onDispose { webs.values.forEach { it.destroy() } } }

    fun openOverlay(u: String) {
        if (u !in overlays) {
            if (overlays.size >= 2) ovWebs.remove(overlays.removeAt(0))
            overlays.add(u)
        }
        shown = u
    }

    fun closeOverlay() {
        shown?.let { ovWebs[it] }?.run { evaluateJavascript(PAUSE_MEDIA, null); onPause() }
        shown = null
    }

    BackHandler {
        val o = shown?.let { ovWebs[it] }
        if (o != null) { if (o.canGoBack()) o.goBack() else closeOverlay() }
        else webs[tab]?.takeIf { it.canGoBack() }?.goBack() ?: back()
    }

    fun url() = (shown?.let { ovWebs[it] } ?: webs[tab])?.url?.takeIf { it.startsWith("http") } ?: tab.home

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(shown?.let { Uri.parse(it).host } ?: tab.label, Modifier.combinedClickable(onLongClick = {
                        context.getSystemService(ClipboardManager::class.java)
                            .setPrimaryClip(ClipData.newPlainText("log", "${tab.label}\n${logs[tab]}"))
                        Toast.makeText(context, "Log copied", Toast.LENGTH_SHORT).show()
                    }) {})
                },
                navigationIcon = {
                    IconButton({ if (shown != null) closeOverlay() else back() }) {
                        if (shown != null) Icon(Icons.Outlined.Close, "Close") else Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                    }
                },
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
                    Tab(selected = tab == e, onClick = { if (shown != null) closeOverlay(); tab = e; if (e !in loaded) loaded.add(e) },
                        text = { Text(e.label, maxLines = 1) }, icon = { Icon(e.icon, null) })
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            // Hidden tabs stay attached at alpha 0 so their pages keep loading.
            loaded.forEach { e ->
                key(e) {
                    AndroidView(
                        factory = { c ->
                            createWeb(c, e, if (e.chat) small.value else data, cacheUri(c, "search.jpg"), adult, prompt, { progress[e] = it }, { openOverlay(it) }).also { webs[e] = it }
                        },
                        update = { it.alpha = if (e == tab) 1f else 0f },
                        modifier = Modifier.fillMaxSize().zIndex(if (e == tab) 1f else 0f))
                }
            }
            overlays.forEach { u ->
                key(u) {
                    AndroidView(
                        factory = { c -> createOverlay(c, u, bg) { ovProgress[u] = it }.also { ovWebs[u] = it } },
                        update = {
                            if (u == shown) { it.visibility = View.VISIBLE; it.onResume() } else it.visibility = View.GONE
                        },
                        onRelease = { it.destroy() },
                        modifier = Modifier.fillMaxSize().zIndex(if (u == shown) 3f else 0f))
                }
            }
            val p = shown?.let { ovProgress[it] ?: 0 } ?: progress[tab] ?: 0
            if (p < 100) LinearWavyProgressIndicator(progress = { p / 100f }, modifier = Modifier.fillMaxWidth().zIndex(4f))
        }
    }
}
