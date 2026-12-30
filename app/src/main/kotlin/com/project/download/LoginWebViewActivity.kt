package com.project.download

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.project.download.ui.theme.AppearanceStore
import com.project.download.ui.theme.ProjectDownloadTheme
import androidx.compose.runtime.collectAsState

/**
 * Minimal on-demand login WebView (NOT a full browser).
 * Opens a login page, captures cookies via Android's CookieManager into EncryptedCookieStore, and closes.
 */
class LoginWebViewActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URL = "extra_url"
        const val DEFAULT_URL = "https://accounts.google.com"
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as ProjectDownloadApp
        val startUrl = intent.getStringExtra(EXTRA_URL)?.takeIf { it.startsWith("http") } ?: DEFAULT_URL

        CookieManager.getInstance().setAcceptCookie(true)

        AppearanceStore.load(this)
        setContent {
            val appearance = AppearanceStore.state.collectAsState().value
            ProjectDownloadTheme(appearance = appearance) {
                var currentUrl by remember { mutableStateOf(startUrl) }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                                }
                            },
                            title = {
                                Column {
                                    Text("Sign in for cookies", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = currentUrl,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                        )
                    },
                    bottomBar = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Log in above, then save cookies securely.",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val cm = CookieManager.getInstance()
                                    cm.flush()
                                    var saved = app.queueManager.cookieStore.saveFromCookieManager(
                                        currentUrl,
                                        cm.getCookie(currentUrl),
                                    )
                                    // Also capture Google Drive / Google root cookies when signing into Google
                                    if (currentUrl.contains("google.com", ignoreCase = true) ||
                                        startUrl.contains("google.com", ignoreCase = true)
                                    ) {
                                        saved += app.queueManager.cookieStore.saveFromCookieManager(
                                            "https://drive.google.com",
                                            cm.getCookie("https://drive.google.com"),
                                        )
                                        saved += app.queueManager.cookieStore.saveFromCookieManager(
                                            "https://drive.usercontent.google.com",
                                            cm.getCookie("https://drive.usercontent.google.com"),
                                        )
                                    }
                                    Toast.makeText(
                                        this@LoginWebViewActivity,
                                        if (saved > 0) "Saved $saved encrypted cookies" else "No cookies found for this page",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    if (saved > 0) finish()
                                },
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Save")
                            }
                        }
                    },
                ) { padding ->
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                webViewClient = object : WebViewClient() {
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        if (!url.isNullOrBlank()) currentUrl = url
                                    }
                                }
                                loadUrl(startUrl)
                            }
                        },
                    )
                }
            }
        }
    }
}
