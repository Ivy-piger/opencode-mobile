package com.ivypiger.dshmobile

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.JsResult
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONTokener

private class WebViewHolder {
    var webView: WebView? = null
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebScreen(
    url: String,
    showPairingHint: Boolean,
    onEditConnection: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val context = LocalContext.current
    val holder = remember { WebViewHolder() }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var scriptFailure by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var pairingHintVisible by remember(url) { mutableStateOf(showPairingHint) }
    val compatScript = remember {
        context.assets.open("webview-compat.js").bufferedReader().use { it.readText() }
    }
    val webViewVersion = remember {
        WebView.getCurrentWebViewPackage()?.versionName ?: "未知"
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        callback?.onReceiveValue(selectedUris(result.resultCode, result.data))
    }

    val chromeClient = remember {
        object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                isLoading = newProgress < 100
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams,
            ): Boolean {
                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = filePathCallback
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    if (fileChooserParams.mode == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                }
                return try {
                    filePicker.launch(intent)
                    true
                } catch (_: ActivityNotFoundException) {
                    pendingFileCallback = null
                    filePathCallback.onReceiveValue(null)
                    false
                }
            }

            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?,
            ): Boolean {
                val jsResult = result ?: return true
                android.app.AlertDialog.Builder(view?.context ?: context)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok) { _, _ -> jsResult.confirm() }
                    .setOnCancelListener { jsResult.cancel() }
                    .show()
                return true
            }

            override fun onJsConfirm(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?,
            ): Boolean {
                val jsResult = result ?: return true
                android.app.AlertDialog.Builder(view?.context ?: context)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok) { _, _ -> jsResult.confirm() }
                    .setNegativeButton(android.R.string.cancel) { _, _ -> jsResult.cancel() }
                    .setOnCancelListener { jsResult.cancel() }
                    .show()
                return true
            }
        }
    }

    BackHandler(enabled = canGoBack) {
        holder.webView?.goBack()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            text = Uri.parse(url).authority ?: url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { menuOpen = true }) {
                        Text(stringResource(R.string.menu))
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.refresh)) },
                            onClick = {
                                menuOpen = false
                                loadError = null
                                scriptFailure = null
                                holder.webView?.reload()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.open_in_browser)) },
                            onClick = {
                                menuOpen = false
                                openExternal(context, url)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.change_address)) },
                            onClick = {
                                menuOpen = false
                                onEditConnection()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.disconnect)) },
                            onClick = {
                                menuOpen = false
                                onDisconnect()
                            },
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            if (pairingHintVisible) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.manual_pairing_hint),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        TextButton(onClick = { pairingHintVisible = false }) {
                            Text(stringResource(R.string.got_it))
                        }
                    }
                }
            }
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                key(url) {
                    DisposableEffect(Unit) {
                        onDispose {
                            pendingFileCallback?.onReceiveValue(null)
                            pendingFileCallback = null
                            holder.webView?.stopLoading()
                            holder.webView?.destroy()
                            holder.webView = null
                        }
                    }
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { viewContext ->
                            WebView(viewContext).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.javaScriptCanOpenWindowsAutomatically = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.allowFileAccess = false
                                settings.allowContentAccess = true
                                settings.cacheMode = WebSettings.LOAD_DEFAULT
                                val cookies = CookieManager.getInstance()
                                cookies.setAcceptCookie(true)
                                cookies.setAcceptThirdPartyCookies(this, true)
                                if (BuildConfig.DEBUG) {
                                    WebView.setWebContentsDebuggingEnabled(true)
                                }
                                var documentStartSupported = false
                                try {
                                    documentStartSupported =
                                        WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
                                    if (documentStartSupported) {
                                        WebViewCompat.addDocumentStartJavaScript(
                                            this,
                                            compatScript,
                                            setOf("*"),
                                        )
                                    }
                                } catch (_: RuntimeException) {
                                    documentStartSupported = false
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                        loadError = null
                                        scriptFailure = null
                                        isLoading = true
                                        canGoBack = view?.canGoBack() == true
                                        if (!documentStartSupported) {
                                            view?.evaluateJavascript(compatScript, null)
                                        }
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        val loadedView = view ?: return
                                        isLoading = false
                                        canGoBack = loadedView.canGoBack()
                                        CookieManager.getInstance().flush()
                                        loadedView.postDelayed({
                                            if (holder.webView !== loadedView) return@postDelayed
                                            loadedView.evaluateJavascript(PAGE_HEALTH_SCRIPT) { raw ->
                                                if (holder.webView !== loadedView) return@evaluateJavascript
                                                val message = try {
                                                    if (raw == null || raw == "null") null
                                                    else JSONTokener(raw).nextValue() as? String
                                                } catch (_: Exception) {
                                                    null
                                                }
                                                if (!message.isNullOrBlank()) scriptFailure = message
                                            }
                                        }, PAGE_HEALTH_DELAY_MS)
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            loadError = error?.description?.toString()
                                                ?: view?.context?.getString(R.string.web_load_failed)
                                            isLoading = false
                                        }
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val target = request?.url ?: return false
                                        val targetScheme = target.scheme?.lowercase()
                                        if (targetScheme == "http" || targetScheme == "https") {
                                            val initial = Uri.parse(url)
                                            val sameOrigin = targetScheme == initial.scheme?.lowercase() &&
                                                target.host.equals(initial.host, ignoreCase = true) &&
                                                target.port == initial.port
                                            if (sameOrigin) return false
                                            openExternal(context, target.toString())
                                            return true
                                        }
                                        if (targetScheme == "mailto" || targetScheme == "tel") {
                                            openExternal(context, target.toString())
                                            return true
                                        }
                                        return false
                                    }
                                }
                                webChromeClient = chromeClient
                                setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
                                    startDownload(
                                        context = context,
                                        url = downloadUrl,
                                        userAgent = userAgent,
                                        contentDisposition = contentDisposition,
                                        mimeType = mimeType,
                                    )
                                }
                                holder.webView = this
                                loadUrl(url)
                            }
                        },
                    )
                }

                val pageError = loadError ?: scriptFailure
                pageError?.let { message ->
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.web_error_title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            if (scriptFailure != null) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.web_script_error_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.webview_version, webViewVersion),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(20.dp))
                            Button(
                                onClick = {
                                    loadError = null
                                    scriptFailure = null
                                    holder.webView?.reload()
                                },
                            ) {
                                Text(stringResource(R.string.retry))
                            }
                            TextButton(onClick = onEditConnection) {
                                Text(stringResource(R.string.change_address))
                            }
                            TextButton(onClick = { openExternal(context, url) }) {
                                Text(stringResource(R.string.open_in_browser))
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val PAGE_HEALTH_DELAY_MS = 10000L

private const val PAGE_HEALTH_SCRIPT = """
(function () {
  try {
    var root = document.getElementById('root');
    var text = root ? (root.innerText || root.textContent || '') : (document.body ? document.body.innerText : '');
    if (text && text.replace(/\s+/g, '').length > 0) return '';
    var errors = window.__dshMobileErrors || [];
    if (errors.length > 0) return errors.slice(-2).join(' | ').slice(0, 500);
    return '页面已加载，但没有可显示的内容。';
  } catch (error) {
    return '';
  }
})()
"""

private fun selectedUris(resultCode: Int, data: Intent?): Array<Uri>? {
    if (resultCode != android.app.Activity.RESULT_OK || data == null) return null
    val clip = data.clipData
    if (clip != null && clip.itemCount > 0) {
        return Array(clip.itemCount) { index -> clip.getItemAt(index).uri }
    }
    return data.data?.let { arrayOf(it) }
}

private fun openExternal(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.external_browser_unavailable), Toast.LENGTH_SHORT).show()
    } catch (_: IllegalArgumentException) {
        Toast.makeText(context, context.getString(R.string.external_browser_unavailable), Toast.LENGTH_SHORT).show()
    }
}

private fun startDownload(
    context: Context,
    url: String,
    userAgent: String?,
    contentDisposition: String?,
    mimeType: String?,
) {
    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
    if (manager == null) {
        Toast.makeText(context, context.getString(R.string.download_failed), Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val request = DownloadManager.Request(Uri.parse(url))
            .setMimeType(mimeType)
            .setTitle(fileName)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        userAgent?.takeIf { it.isNotBlank() }?.let { request.addRequestHeader("User-Agent", it) }
        CookieManager.getInstance().getCookie(url)?.let { request.addRequestHeader("Cookie", it) }
        manager.enqueue(request)
        Toast.makeText(context, context.getString(R.string.download_started), Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, context.getString(R.string.download_failed), Toast.LENGTH_SHORT).show()
    }
}
