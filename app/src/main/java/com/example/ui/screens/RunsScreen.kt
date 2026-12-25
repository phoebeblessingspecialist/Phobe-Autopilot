package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.core.ContentComparator
import com.example.core.DomainAllowlist
import com.example.core.MonitorStatus
import com.example.core.ViewportMode
import com.example.data.db.CheckResultEntity
import com.example.data.db.MonitorEntity
import com.example.network.PHOBE_USER_AGENT
import com.example.ui.LiveInspectionSnapshot
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatShortTime
import com.example.ui.theme.LocalStatusPalette
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val READ_ONLY_EXTRACT_JS = """
(function() {
  try {
    var title = document.title || "";
    var metaEl = document.querySelector('meta[name="description"]');
    var meta = metaEl ? (metaEl.getAttribute('content') || "") : "";
    var hs = [];
    var nodes = document.querySelectorAll('h1, h2, h3');
    for (var i = 0; i < Math.min(nodes.length, 20); i++) {
      var t = (nodes[i].innerText || "").trim().replace(/\s+/g, " ");
      if (t) hs.push(nodes[i].tagName + ": " + t);
    }
    var links = document.querySelectorAll('a[href]').length;
    var text = (document.body && document.body.innerText) ? document.body.innerText.replace(/\s+/g, " ").trim().slice(0, 8000) : "";
    return JSON.stringify({ title: title, meta: meta, headings: hs, links: links, text: text });
  } catch (e) {
    return JSON.stringify({ title: "", meta: "", headings: [], links: 0, text: "" });
  }
})();
"""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunsScreen(
    monitors: List<MonitorEntity>,
    selectedMonitorId: Long?,
    results: List<CheckResultEntity>,
    openLiveInitially: Boolean,
    isRunningBackgroundCheck: Boolean,
    onConsumeLiveRequest: () -> Unit,
    onSelectMonitor: (Long) -> Unit,
    onRunBackgroundCheck: (MonitorEntity) -> Unit,
    onRecordLiveSnapshot: (MonitorEntity, LiveInspectionSnapshot) -> Unit,
    onSaveScreenshot: suspend (Long, Bitmap) -> String?,
    onExportCsv: () -> Unit,
    onDeleteMonitor: (MonitorEntity) -> Unit,
    onNavigateToSetup: () -> Unit,
    onPostToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showLiveTab by remember { mutableStateOf(openLiveInitially) }
    var selectedRunDetail by remember { mutableStateOf<CheckResultEntity?>(null) }
    var confirmDeleteMonitor by remember { mutableStateOf<MonitorEntity?>(null) }

    LaunchedEffect(openLiveInitially) {
        if (openLiveInitially) {
            showLiveTab = true
            onConsumeLiveRequest()
        }
    }

    val activeMonitor = monitors.firstOrNull { it.id == selectedMonitorId } ?: monitors.firstOrNull()
    val filteredResults = if (activeMonitor != null) {
        results.filter { it.monitorId == activeMonitor.id }
    } else {
        results
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
        ) {
            // Controls row: Live/History toggle + Export CSV
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                    SegmentedButton(
                        selected = showLiveTab,
                        onClick = { showLiveTab = true },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("runs_tab_live"),
                        icon = {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(stringResource(R.string.runs_tab_live), maxLines = 1) },
                    )
                    SegmentedButton(
                        selected = !showLiveTab,
                        onClick = { showLiveTab = false },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("runs_tab_history"),
                        icon = {
                            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(stringResource(R.string.runs_tab_history), maxLines = 1) },
                    )
                }

                OutlinedButton(
                    onClick = onExportCsv,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("runs_export_csv_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("CSV", maxLines = 1)
                }
            }

            if (monitors.isEmpty()) {
                EmptyRunsPlaceholder(
                    onAction = onNavigateToSetup,
                    showCta = true,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                // Monitor selector chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    monitors.forEach { m ->
                        FilterChip(
                            selected = m.id == activeMonitor?.id,
                            onClick = { onSelectMonitor(m.id) },
                            modifier = Modifier.testTag("runs_monitor_chip_${m.id}"),
                            label = { Text(m.name, maxLines = 1) },
                        )
                    }
                }

                if (showLiveTab && activeMonitor != null) {
                    LiveBrowserPane(
                        monitor = activeMonitor,
                        isRunningBackgroundCheck = isRunningBackgroundCheck,
                        onRunBackgroundCheck = { onRunBackgroundCheck(activeMonitor) },
                        onRecordSnapshot = { snap -> onRecordLiveSnapshot(activeMonitor, snap) },
                        onSaveScreenshot = { bmp -> onSaveScreenshot(activeMonitor.id, bmp) },
                        onRequestDelete = { confirmDeleteMonitor = activeMonitor },
                        onPostToast = onPostToast,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    )
                } else {
                    if (filteredResults.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (activeMonitor != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onRunBackgroundCheck(activeMonitor) },
                                        enabled = !isRunningBackgroundCheck,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("runs_run_background_check"),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.runs_run_check_now))
                                    }
                                    OutlinedButton(
                                        onClick = { showLiveTab = true },
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text(stringResource(R.string.runs_tab_live))
                                    }
                                }
                            }
                            if (isRunningBackgroundCheck) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            EmptyRunsPlaceholder(
                                onAction = { showLiveTab = true },
                                showCta = false,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (activeMonitor != null) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Button(
                                            onClick = { onRunBackgroundCheck(activeMonitor) },
                                            enabled = !isRunningBackgroundCheck,
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("runs_run_background_check"),
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.runs_run_check_now))
                                        }
                                        IconButton(
                                            onClick = { confirmDeleteMonitor = activeMonitor },
                                            modifier = Modifier.testTag("runs_delete_monitor_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.runs_delete_monitor),
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                            if (isRunningBackgroundCheck) {
                                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                            }
                            items(filteredResults, key = { it.id }) { run ->
                                HistoryRunCard(
                                    run = run,
                                    onClick = { selectedRunDetail = run },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedRunDetail?.let { detail ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedRunDetail = null },
            sheetState = sheetState,
        ) {
            RunDetailSheetContent(
                run = detail,
                onClose = { selectedRunDetail = null },
            )
        }
    }

    confirmDeleteMonitor?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteMonitor = null },
            title = { Text(stringResource(R.string.runs_delete_confirm_title)) },
            text = { Text(stringResource(R.string.runs_delete_confirm_body, target.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMonitor(target)
                        confirmDeleteMonitor = null
                    },
                    modifier = Modifier.testTag("confirm_delete_monitor_button"),
                ) {
                    Text(
                        stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteMonitor = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LiveBrowserPane(
    monitor: MonitorEntity,
    isRunningBackgroundCheck: Boolean,
    onRunBackgroundCheck: () -> Unit,
    onRecordSnapshot: (LiveInspectionSnapshot) -> Unit,
    onSaveScreenshot: suspend (Bitmap) -> String?,
    onRequestDelete: () -> Unit,
    onPostToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val palette = LocalStatusPalette.current
    var isLoading by remember(monitor.id) { mutableStateOf(false) }
    var isStopped by remember(monitor.id) { mutableStateOf(false) }
    var startedAt by remember(monitor.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var lastStatusCode by remember(monitor.id) { mutableIntStateOf(monitor.lastStatusCode ?: 200) }
    var liveStatus by remember(monitor.id) {
        mutableStateOf(
            MonitorStatus.entries.firstOrNull { it.name == monitor.lastStatus } ?: MonitorStatus.PENDING,
        )
    }
    var blockedDomain by remember(monitor.id) { mutableStateOf<String?>(null) }
    var webViewRef by remember(monitor.id) { mutableStateOf<WebView?>(null) }

    val viewportEnum = ViewportMode.entries.firstOrNull { it.name == monitor.viewport } ?: ViewportMode.MOBILE
    var activeViewport by remember(monitor.id) {
        mutableStateOf(if (viewportEnum == ViewportMode.BOTH) ViewportMode.MOBILE else viewportEnum)
    }

    DisposableEffect(monitor.id) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Column(modifier = modifier) {
        // Live header card directly above the WebView
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = monitor.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = monitor.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge(status = liveStatus)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MetaTagText(stringResource(R.string.runs_live_viewport, activeViewport.label))
                    MetaTagText(stringResource(R.string.runs_live_started, formatShortTime(startedAt)))
                    MetaTagText(stringResource(R.string.runs_live_count, monitor.runCount))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isStopped) {
                        Button(
                            onClick = {
                                isStopped = false
                                startedAt = System.currentTimeMillis()
                                webViewRef?.loadUrl(monitor.url)
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("live_start_button"),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.runs_start_live))
                        }
                    } else {
                        Button(
                            onClick = {
                                isStopped = true
                                isLoading = false
                                webViewRef?.stopLoading()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.failedContainer,
                                contentColor = palette.failed,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("live_stop_button"),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.runs_stop_live))
                        }
                    }

                    IconButton(
                        onClick = {
                            val wv = webViewRef ?: return@IconButton
                            if (wv.width <= 0 || wv.height <= 0) {
                                onPostToast("Wait for the page to render before capturing.")
                                return@IconButton
                            }
                            scope.launch {
                                val bmp = Bitmap.createBitmap(
                                    wv.width.coerceAtMost(1080),
                                    wv.height.coerceAtMost(1920),
                                    Bitmap.Config.ARGB_8888,
                                )
                                val canvas = Canvas(bmp)
                                wv.draw(canvas)
                                val path = onSaveScreenshot(bmp)
                                if (path != null) {
                                    wv.evaluateJavascript(READ_ONLY_EXTRACT_JS) { raw ->
                                        val snap = parseJsSnapshot(raw, 0L, lastStatusCode, activeViewport.label, path)
                                        onRecordSnapshot(snap)
                                    }
                                    onPostToast("Screenshot saved to run history.")
                                } else {
                                    onPostToast("Could not capture screenshot.")
                                }
                            }
                        },
                        modifier = Modifier.testTag("live_screenshot_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CameraAlt,
                            contentDescription = stringResource(R.string.runs_capture_snapshot),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            isStopped = false
                            startedAt = System.currentTimeMillis()
                            webViewRef?.reload()
                        },
                        modifier = Modifier.testTag("live_reload_button"),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Reload page", modifier = Modifier.size(20.dp))
                    }

                    if (viewportEnum == ViewportMode.BOTH) {
                        FilterChip(
                            selected = activeViewport == ViewportMode.DESKTOP,
                            onClick = {
                                activeViewport = if (activeViewport == ViewportMode.MOBILE) {
                                    ViewportMode.DESKTOP
                                } else {
                                    ViewportMode.MOBILE
                                }
                                webViewRef?.let { wv ->
                                    wv.settings.userAgentString = buildViewportUserAgent(activeViewport)
                                    wv.reload()
                                }
                            },
                            label = { Text(activeViewport.label) },
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    IconButton(
                        onClick = onRequestDelete,
                        modifier = Modifier.testTag("live_delete_monitor_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.runs_delete_monitor),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = blockedDomain != null) {
            Surface(
                color = palette.slowContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = palette.slow,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.runs_live_blocked_banner, blockedDomain.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.slow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (isLoading || isRunningBackgroundCheck) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Embedded allowlisted WebView
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("live_webview"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.userAgentString = buildViewportUserAgent(activeViewport)

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                startedAt = System.currentTimeMillis()
                                isLoading = true
                                blockedDomain = null
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                                isLoading = false
                                val computedStatus = ContentComparator.classifyStatus(lastStatusCode, elapsed)
                                liveStatus = computedStatus

                                if (DomainAllowlist.isAllowedUrl(url, monitor.host)) {
                                    view.evaluateJavascript(READ_ONLY_EXTRACT_JS) { raw ->
                                        val snap = parseJsSnapshot(
                                            rawJson = raw,
                                            loadTimeMs = elapsed,
                                            statusCode = lastStatusCode,
                                            viewportLabel = activeViewport.label,
                                            screenshotPath = null,
                                        )
                                        onRecordSnapshot(snap)
                                    }
                                }
                            }

                            override fun onReceivedHttpError(
                                view: WebView,
                                request: WebResourceRequest,
                                errorResponse: WebResourceResponse,
                            ) {
                                if (request.isForMainFrame) {
                                    lastStatusCode = errorResponse.statusCode
                                    liveStatus = MonitorStatus.FAILED
                                }
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError,
                            ) {
                                if (request.isForMainFrame) {
                                    lastStatusCode = 0
                                    liveStatus = MonitorStatus.FAILED
                                    isLoading = false
                                }
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest,
                            ): Boolean {
                                val host = request.url.host
                                val allowed = DomainAllowlist.isAllowedDomain(host, monitor.host)
                                if (!allowed) {
                                    blockedDomain = host ?: request.url.toString()
                                }
                                return !allowed
                            }
                        }
                        if (DomainAllowlist.isAllowedUrl(monitor.url, monitor.host)) {
                            loadUrl(monitor.url)
                        }
                        webViewRef = this
                    }
                },
                update = { wv ->
                    webViewRef = wv
                },
            )

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.runs_readonly_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun MetaTagText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun HistoryRunCard(
    run: CheckResultEntity,
    onClick: () -> Unit,
) {
    val status = MonitorStatus.entries.firstOrNull { it.name == run.status } ?: MonitorStatus.PENDING
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("history_run_card_${run.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = run.title.ifBlank { formatDateTime(run.checkedAt) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${formatDateTime(run.checkedAt)} · HTTP ${run.statusCode} · ${run.responseTimeMs} ms",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (run.contentChanged) {
                    Text(
                        text = stringResource(R.string.runs_detail_content_changed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadge(status = status)
        }
    }
}

@Composable
private fun RunDetailSheetContent(
    run: CheckResultEntity,
    onClose: () -> Unit,
) {
    val status = MonitorStatus.entries.firstOrNull { it.name == run.status } ?: MonitorStatus.PENDING
    val headings = remember(run.headingsJson) { parseJsonStringList(run.headingsJson) }
    val brokenLinks = remember(run.brokenLinksJson) { parseJsonStringList(run.brokenLinksJson) }
    val screenshotBitmap = remember(run.screenshotPath) {
        run.screenshotPath?.let { path ->
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.runs_detail_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusBadge(status = status)
            Text(
                text = stringResource(R.string.runs_detail_response, run.responseTimeMs, run.statusCode),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        DetailRow(stringResource(R.string.runs_detail_page_title), run.title.ifBlank { stringResource(R.string.runs_detail_none) })
        DetailRow(stringResource(R.string.runs_detail_meta_desc), run.metaDescription.ifBlank { stringResource(R.string.runs_detail_none) })
        DetailRow(
            stringResource(R.string.runs_detail_content_status),
            run.contentSummary.ifBlank {
                if (run.contentChanged) stringResource(R.string.runs_detail_content_changed)
                else stringResource(R.string.runs_detail_content_unchanged)
            },
        )

        if (!run.errorMessage.isNullOrBlank()) {
            DetailRow(stringResource(R.string.runs_detail_error), run.errorMessage)
        }

        DetailSectionHeader(stringResource(R.string.runs_detail_headings))
        if (headings.isEmpty()) {
            Text(stringResource(R.string.runs_detail_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            headings.forEach { h ->
                Text(
                    text = "• $h",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        DetailSectionHeader(stringResource(R.string.runs_detail_broken_links, brokenLinks.size))
        if (brokenLinks.isEmpty()) {
            Text(
                text = stringResource(R.string.runs_detail_no_broken_links),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            brokenLinks.forEach { link ->
                Text(
                    text = "• $link",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        if (screenshotBitmap != null) {
            DetailSectionHeader(stringResource(R.string.runs_detail_screenshot))
            Image(
                bitmap = screenshotBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.runs_detail_screenshot),
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun DetailSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        DetailSectionHeader(label)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun EmptyRunsPlaceholder(
    onAction: () -> Unit,
    showCta: Boolean,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_runs)
    } else {
        null
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = R.drawable.img_empty_runs,
                contentDescription = stringResource(R.string.runs_empty_title),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Text(
                text = stringResource(R.string.runs_empty_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.runs_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (showCta) {
                Button(onClick = onAction, modifier = Modifier.height(48.dp)) {
                    Text(stringResource(R.string.home_empty_cta))
                }
            }
        }
    }
}

private fun parseJsSnapshot(
    rawJson: String?,
    loadTimeMs: Long,
    statusCode: Int,
    viewportLabel: String,
    screenshotPath: String?,
): LiveInspectionSnapshot {
    return try {
        // evaluateJavascript wraps string return values in quotes and escapes inner chars
        val unescaped = if (rawJson != null && rawJson.startsWith("\"") && rawJson.endsWith("\"")) {
            JSONArray("[$rawJson]").getString(0)
        } else {
            rawJson ?: "{}"
        }
        val obj = JSONObject(unescaped)
        val hsArr = obj.optJSONArray("headings") ?: JSONArray()
        val headings = buildList {
            for (i in 0 until hsArr.length()) {
                add(hsArr.optString(i))
            }
        }
        LiveInspectionSnapshot(
            title = obj.optString("title"),
            metaDescription = obj.optString("meta"),
            headings = headings,
            linksCount = obj.optInt("links", 0),
            loadTimeMs = loadTimeMs,
            statusCode = statusCode,
            viewportLabel = viewportLabel,
            contentText = obj.optString("text"),
            screenshotPath = screenshotPath,
        )
    } catch (_: Exception) {
        LiveInspectionSnapshot(
            title = "",
            metaDescription = "",
            headings = emptyList(),
            linksCount = 0,
            loadTimeMs = loadTimeMs,
            statusCode = statusCode,
            viewportLabel = viewportLabel,
            contentText = "",
            screenshotPath = screenshotPath,
        )
    }
}

private fun parseJsonStringList(raw: String): List<String> {
    return try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) add(arr.optString(i))
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun buildViewportUserAgent(viewport: ViewportMode): String {
    return if (viewport == ViewportMode.DESKTOP) {
        "$PHOBE_USER_AGENT DesktopView/1280"
    } else {
        "$PHOBE_USER_AGENT MobileView/412"
    }
}
