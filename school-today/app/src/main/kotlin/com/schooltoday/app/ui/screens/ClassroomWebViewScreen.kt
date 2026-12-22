package com.schooltoday.app.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.schooltoday.app.R
import com.schooltoday.app.ui.components.DetailTopBar

/**
 * Вбудований WebView-переглядач для авторизації в Google Classroom,
 * презентацій (Google Slides), документів, форм та здачі робіт.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ClassroomWebViewScreen(
    url: String,
    title: String,
    onBack: () -> Unit,
    onAuthCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var wasOnLogin by remember { mutableStateOf(false) }

    val isExternalMeetOrIntent = remember(url) {
        ClassroomUrlUtils.isIntentScheme(url) || ClassroomUrlUtils.isMeetUrl(url)
    }

    LaunchedEffect(url, isExternalMeetOrIntent) {
        if (isExternalMeetOrIntent) {
            ClassroomUrlUtils.launchExternalUrl(context, url)
            onBack()
        }
    }

    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            CookieManager.getInstance().flush()
            webView.destroy()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DetailTopBar(
                title = title.ifBlank { stringResource(R.string.tab_classroom) },
                onBack = onBack,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { webView.reload() }) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.classroom_refresh),
                )
            }
        }

        if (isLoading && progress < 100) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        AndroidView(
            factory = {
                webView.apply {
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                            isLoading = newProgress < 100
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            if (target.isBlank()) return false
                            if (ClassroomUrlUtils.isIntentScheme(target) ||
                                ClassroomUrlUtils.isMeetUrl(target)
                            ) {
                                ClassroomUrlUtils.launchExternalUrl(context, target)
                                return true
                            }
                            if (!ClassroomUrlUtils.isAllowedWebViewUrl(target)) {
                                ClassroomUrlUtils.launchExternalUrl(context, target)
                                return true
                            }
                            return false
                        }

                        override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                            val current = loadedUrl.orEmpty()
                            if (ClassroomUrlUtils.isHost(current, "accounts.google.com")) {
                                wasOnLogin = true
                            } else if (wasOnLogin && ClassroomUrlUtils.isHost(current, "classroom.google.com")) {
                                wasOnLogin = false
                                CookieManager.getInstance().flush()
                                onAuthCompleted()
                            }
                        }
                    }
                    if (!isExternalMeetOrIntent) {
                        loadUrl(url)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}
