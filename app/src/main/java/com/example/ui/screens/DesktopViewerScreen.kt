package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import com.example.data.model.ConnectionConfig
import com.example.ui.components.TimeFormatters
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTailDeskStatusColors
import com.example.ui.viewmodel.TailDeskUiState

private enum class ShortcutKey(
    val label: String,
    val jsKey: String,
    val jsCode: String,
    val keyCode: Int,
    val withCtrl: Boolean = false,
    val withAlt: Boolean = false
) {
    ESC("Esc", "Escape", "Escape", 27),
    TAB("Tab", "Tab", "Tab", 9),
    CTRL_C("Ctrl+C", "c", "KeyC", 67, withCtrl = true),
    CTRL_V("Ctrl+V", "v", "KeyV", 86, withCtrl = true),
    ALT_TAB("Alt+Tab", "Tab", "Tab", 9, withAlt = true),
    ARROW_UP("↑", "ArrowUp", "ArrowUp", 38),
    ARROW_DOWN("↓", "ArrowDown", "ArrowDown", 40),
    ARROW_LEFT("←", "ArrowLeft", "ArrowLeft", 37),
    ARROW_RIGHT("→", "ArrowRight", "ArrowRight", 39)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DesktopViewerScreen(
    uiState: TailDeskUiState,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val statusColors = LocalTailDeskStatusColors.current

    val targetUrl = uiState.config.tailscaleUrl.trim()
    val configuredHost = uiState.config.configuredHost
    val isValidUrl = ConnectionConfig.isValidTailscaleUrl(targetUrl)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isPageLoading by remember { mutableStateOf(true) }
    var connectionError by remember { mutableStateOf<String?>(null) }
    var showShortcutBar by remember { mutableStateOf(true) }
    var ctrlSticky by remember { mutableStateOf(false) }
    var altSticky by remember { mutableStateOf(false) }

    var trustedHostForSession by remember { mutableStateOf<String?>(null) }
    var pendingSslHandler by remember { mutableStateOf<SslErrorHandler?>(null) }
    var pendingSslHost by remember { mutableStateOf<String?>(null) }

    // Immersive full-screen mode while viewing the Ubuntu desktop
    DisposableEffect(view) {
        val activity = context.findActivity()
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingSslHandler?.cancel()
            pendingSslHandler = null
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    fun dispatchKeyToWebView(
        key: String,
        code: String,
        keyCode: Int,
        ctrl: Boolean,
        alt: Boolean
    ) {
        val script = """
            (function() {
              var target = document.activeElement || document.querySelector('canvas') || document.body;
              if (target && target.focus) { target.focus(); }
              var opts = {
                key: '$key',
                code: '$code',
                keyCode: $keyCode,
                which: $keyCode,
                ctrlKey: $ctrl,
                altKey: $alt,
                bubbles: true,
                cancelable: true
              };
              target.dispatchEvent(new KeyboardEvent('keydown', opts));
              target.dispatchEvent(new KeyboardEvent('keyup', opts));
            })();
        """.trimIndent()
        webViewRef?.evaluateJavascript(script, null)
    }

    fun dispatchModifierState(isCtrl: Boolean, pressed: Boolean) {
        val key = if (isCtrl) "Control" else "Alt"
        val code = if (isCtrl) "ControlLeft" else "AltLeft"
        val keyCode = if (isCtrl) 17 else 18
        val eventName = if (pressed) "keydown" else "keyup"
        val script = """
            (function() {
              var target = document.activeElement || document.querySelector('canvas') || document.body;
              if (target && target.focus) { target.focus(); }
              target.dispatchEvent(new KeyboardEvent('$eventName', {
                key: '$key',
                code: '$code',
                keyCode: $keyCode,
                which: $keyCode,
                ctrlKey: ${isCtrl && pressed},
                altKey: ${!isCtrl && pressed},
                bubbles: true,
                cancelable: true
              }));
            })();
        """.trimIndent()
        webViewRef?.evaluateJavascript(script, null)
    }

    fun toggleSoftKeyboard() {
        val wv = webViewRef ?: return
        wv.requestFocus()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(wv, InputMethodManager.SHOW_IMPLICIT)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (!isValidUrl) {
            ViewerErrorOverlay(
                errorDetail = "Địa chỉ Tailscale không hợp lệ: $targetUrl",
                onRetry = {},
                onBack = onNavigateBack,
                showRetry = false
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.BLACK)
                        isFocusable = true
                        isFocusableInTouchMode = true

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            builtInZoomControls = true
                            displayZoomControls = false
                            setSupportZoom(true)
                            mediaPlaybackRequiresUserGesture = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            allowFileAccess = false
                            allowContentAccess = false
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                                if (newProgress >= 100) {
                                    isPageLoading = false
                                }
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return true
                                val scheme = uri.scheme?.lowercase()
                                if (scheme != "https" && scheme != "http") {
                                    return true
                                }
                                val reqHost = uri.host?.lowercase()
                                return configuredHost != null && reqHost != configuredHost
                            }

                            override fun onPageStarted(
                                view: WebView?,
                                url: String?,
                                favicon: Bitmap?
                            ) {
                                isPageLoading = true
                                connectionError = null
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isPageLoading = false
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    isPageLoading = false
                                    connectionError = error?.description?.toString()
                                        ?: "Không thể kết nối tới $targetUrl"
                                }
                            }

                            @SuppressLint("WebViewClientOnReceivedSslError")
                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: SslError?
                            ) {
                                if (handler == null) return
                                val errorHost = runCatching {
                                    Uri.parse(error?.url.orEmpty()).host?.lowercase()
                                }.getOrNull()

                                // Strictly scope self-signed Webtop cert confirmation to the configured Tailscale host
                                if (errorHost == null || configuredHost == null || errorHost != configuredHost) {
                                    handler.cancel()
                                    connectionError = "Chứng chỉ HTTPS không hợp lệ cho máy chủ ngoài danh sách tin cậy."
                                    return
                                }

                                if (trustedHostForSession == errorHost) {
                                    handler.proceed()
                                } else {
                                    pendingSslHost = errorHost
                                    pendingSslHandler = handler
                                }
                            }
                        }

                        webViewRef = this
                        loadUrl(targetUrl)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("desktop_webview")
            )
        }

        if (isPageLoading && connectionError == null && isValidUrl) {
            LinearProgressIndicator(
                progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            )
        }

        if (connectionError != null && isValidUrl) {
            ViewerErrorOverlay(
                errorDetail = connectionError.orEmpty(),
                onRetry = {
                    connectionError = null
                    isPageLoading = true
                    webViewRef?.loadUrl(targetUrl)
                },
                onBack = onNavigateBack,
                showRetry = true
            )
        }

        // Compact floating toggle pill when shortcut bar is collapsed
        if (!showShortcutBar) {
            Surface(
                color = statusColors.viewerBarSurface,
                contentColor = statusColors.viewerBarOnSurface,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    if (uiState.activeRun != null) {
                        Text(
                            text = TimeFormatters.formatCountdown(uiState.remainingSeconds),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isExpiringSoon) statusColors.warning else statusColors.online,
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = { showShortcutBar = true },
                        modifier = Modifier.testTag("viewer_expand_shortcuts_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = stringResource(R.string.viewer_toggle_shortcuts)
                        )
                    }
                }
            }
        }

        // Collapsible Touch Shortcut Bar
        AnimatedVisibility(
            visible = showShortcutBar,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Surface(
                color = statusColors.viewerBarSurface,
                contentColor = statusColors.viewerBarOnSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    // Top utility strip: Back, Countdown status, Keyboard, Reload, Collapse
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.testTag("viewer_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.viewer_back),
                                    tint = statusColors.viewerBarOnSurface
                                )
                            }
                            if (uiState.activeRun != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (uiState.isExpiringSoon) {
                                        Icon(
                                            imageVector = Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = statusColors.warning,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = TimeFormatters.formatCountdown(uiState.remainingSeconds),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (uiState.isExpiringSoon) {
                                            statusColors.warning
                                        } else {
                                            statusColors.online
                                        }
                                    )
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.viewer_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = statusColors.viewerBarOnSurface
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { toggleSoftKeyboard() },
                                modifier = Modifier.testTag("viewer_keyboard_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Keyboard,
                                    contentDescription = stringResource(R.string.viewer_keyboard),
                                    tint = statusColors.viewerBarOnSurface
                                )
                            }
                            IconButton(
                                onClick = {
                                    connectionError = null
                                    isPageLoading = true
                                    webViewRef?.reload()
                                },
                                modifier = Modifier.testTag("viewer_reload_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.viewer_reload),
                                    tint = statusColors.viewerBarOnSurface
                                )
                            }
                            IconButton(
                                onClick = { showShortcutBar = false },
                                modifier = Modifier.testTag("viewer_collapse_shortcuts_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.viewer_toggle_shortcuts),
                                    tint = statusColors.viewerBarOnSurface
                                )
                            }
                        }
                    }

                    // Bottom touch shortcut keys strip (Ctrl, Alt sticky + Esc, Tab, combos, arrows)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        ModifierKeyChip(
                            label = "Ctrl",
                            active = ctrlSticky,
                            onClick = {
                                ctrlSticky = !ctrlSticky
                                dispatchModifierState(isCtrl = true, pressed = ctrlSticky)
                            },
                            testTagName = "shortcut_ctrl"
                        )
                        ModifierKeyChip(
                            label = "Alt",
                            active = altSticky,
                            onClick = {
                                altSticky = !altSticky
                                dispatchModifierState(isCtrl = false, pressed = altSticky)
                            },
                            testTagName = "shortcut_alt"
                        )

                        ShortcutKey.entries.forEach { key ->
                            ShortcutActionChip(
                                label = key.label,
                                onClick = {
                                    val useCtrl = key.withCtrl || ctrlSticky
                                    val useAlt = key.withAlt || altSticky
                                    dispatchKeyToWebView(
                                        key = key.jsKey,
                                        code = key.jsCode,
                                        keyCode = key.keyCode,
                                        ctrl = useCtrl,
                                        alt = useAlt
                                    )
                                    if (ctrlSticky) {
                                        ctrlSticky = false
                                        dispatchModifierState(isCtrl = true, pressed = false)
                                    }
                                    if (altSticky) {
                                        altSticky = false
                                        dispatchModifierState(isCtrl = false, pressed = false)
                                    }
                                },
                                testTagName = "shortcut_${key.name.lowercase()}"
                            )
                        }
                    }
                }
            }
        }

        // Self-signed Webtop HTTPS certificate trust dialog (strictly scoped to configured Tailscale host)
        val sslHandler = pendingSslHandler
        val sslHost = pendingSslHost
        if (sslHandler != null && sslHost != null) {
            AlertDialog(
                onDismissRequest = {
                    sslHandler.cancel()
                    pendingSslHandler = null
                    pendingSslHost = null
                    connectionError = "Đã hủy kết nối chứng chỉ tự ký tới $sslHost."
                },
                title = { Text(stringResource(R.string.viewer_ssl_title)) },
                text = { Text(stringResource(R.string.viewer_ssl_message, sslHost)) },
                confirmButton = {
                    Button(
                        onClick = {
                            trustedHostForSession = sslHost
                            sslHandler.proceed()
                            pendingSslHandler = null
                            pendingSslHost = null
                        },
                        modifier = Modifier.testTag("viewer_ssl_trust_button")
                    ) {
                        Text(stringResource(R.string.viewer_ssl_trust))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            sslHandler.cancel()
                            pendingSslHandler = null
                            pendingSslHost = null
                            connectionError = "Đã hủy kết nối chứng chỉ tự ký tới $sslHost."
                        },
                        modifier = Modifier.testTag("viewer_ssl_cancel_button")
                    ) {
                        Text(stringResource(R.string.viewer_ssl_cancel))
                    }
                }
            )
        }
    }
}

@Composable
private fun ModifierKeyChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    val containerColor = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        Color.White.copy(alpha = 0.12f)
    }
    val contentColor = if (active) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        Color.White
    }

    Surface(
        onClick = onClick,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.18f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .testTag(testTagName)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ShortcutActionChip(
    label: String,
    onClick: () -> Unit,
    testTagName: String
) {
    Surface(
        onClick = onClick,
        color = Color.White.copy(alpha = 0.10f),
        contentColor = Color.White,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .testTag(testTagName)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ViewerErrorOverlay(
    errorDetail: String,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    showRetry: Boolean
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 380.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = stringResource(R.string.viewer_error_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = errorDetail,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.viewer_error_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onBack,
                    contentPadding = PaddingValues(vertical = 13.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("viewer_error_back_button")
                ) {
                    Text(text = stringResource(R.string.viewer_back))
                }
                if (showRetry) {
                    Button(
                        onClick = onRetry,
                        contentPadding = PaddingValues(vertical = 13.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("viewer_error_retry_button")
                    ) {
                        Text(text = stringResource(R.string.viewer_retry))
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
