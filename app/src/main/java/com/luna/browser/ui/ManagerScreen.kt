package com.luna.browser.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaCodecList
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.luna.browser.AppState
import com.luna.browser.R
import com.luna.browser.browser.TvMemory
import com.luna.browser.data.K
import com.luna.browser.ui.components.*
import com.luna.browser.ui.theme.*
import kotlinx.coroutines.*

private data class TvApp(val name: String, val component: ComponentName, val icon: ImageBitmap?)
private data class Capability(val name: String, val level: String)

private fun tvIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)

@Suppress("DEPRECATION")
private fun apps(ctx: Context): List<TvApp> {
    val pm = ctx.packageManager
    return pm.queryIntentActivities(tvIntent(), 0).mapNotNull { item ->
        val a = item.activityInfo ?: return@mapNotNull null
        if (!a.exported || !a.enabled || a.packageName == ctx.packageName) return@mapNotNull null
        val label = runCatching { item.loadLabel(pm).toString() }.getOrDefault(a.packageName)
        val icon = runCatching { item.loadIcon(pm)?.toBitmap(56,56)?.asImageBitmap() }.getOrNull()
        TvApp(label, ComponentName(a.packageName, a.name), icon)
    }.distinctBy { it.component.packageName }.sortedBy { it.name.lowercase() }
}

// These are advertised capabilities, never a claim about the active WebView decoder.
private fun decoders(): List<Capability> {
    if (Build.VERSION.SDK_INT < 29) return emptyList()
    val levels = listOf(Triple(3840,2160,60), Triple(3840,2160,30), Triple(1920,1080,60),
        Triple(1920,1080,30), Triple(1280,720,30))
    val hw = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter {
        !it.isEncoder && it.isHardwareAccelerated && !it.isAlias
    }
    return listOf("AVC" to "video/avc", "HEVC" to "video/hevc", "VP9" to "video/x-vnd.on2.vp9",
        "AV1" to "video/av01").map { (name,mime) ->
        val caps = hw.mapNotNull { codec ->
            if (mime !in codec.supportedTypes) null
            else runCatching { codec.getCapabilitiesForType(mime).videoCapabilities }.getOrNull()
        }
        val level = levels.firstOrNull { (w,h,f) ->
            caps.any { runCatching { it.areSizeAndRateSupported(w,h,f.toDouble()) }.getOrDefault(false) }
        }
        Capability(name, level?.let { "${it.second}p${it.third}" } ?: "—")
    }
}

private val modes = listOf(
    Triple("auto",R.string.tm_auto,R.string.tm_auto_d),
    Triple("speed",R.string.tm_speed,R.string.tm_speed_d),
    Triple("cinema",R.string.tm_cinema,R.string.tm_cinema_d),
    Triple("eco",R.string.tm_eco,R.string.tm_eco_d)
)

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun ManagerScreen(app: AppState) {
    val ctx = app.activity
    val current = app.store.str(K.TV_MODE)
    val selected = modes.indexOfFirst { it.first == current }.coerceAtLeast(0)
    val initial = remember { FocusRequester() }
    var armed by remember { mutableStateOf(false) }
    var memory by remember { mutableStateOf<TvMemory?>(null) }
    var installed by remember { mutableStateOf<List<TvApp>?>(null) }
    var codecs by remember { mutableStateOf<List<Capability>?>(null) }
    val running = app.foreground && !app.display.active && !app.locked
    val input = androidx.compose.ui.platform.LocalInputModeManager.current
    LaunchedEffect(Unit) {
        input.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard)
        initial.requestFocus()
    }
    LaunchedEffect(running) {
        armed = false
        if (!running) return@LaunchedEffect
        launch { installed = withContext(Dispatchers.IO) { runCatching { apps(ctx) }.getOrDefault(emptyList()) } }
        if (codecs == null) launch {
            codecs = withContext(Dispatchers.IO) { runCatching { decoders() }.getOrDefault(emptyList()) }
        }
        while (isActive) {
            memory = withContext(Dispatchers.IO) { TvMemory.read(ctx) }
            delay(5000)
        }
    }
    LaunchedEffect(armed) { if (armed) { delay(6000); armed = false } }
    Column(Modifier.fillMaxSize().background(Bg).padding(horizontal = Dim.SafeH, vertical = Dim.SafeV),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MoonLogo(Modifier.size(38.dp))
            Spacer(Modifier.width(12.dp))
            Txt(app.s(R.string.tm_name), T.title.copy(fontSize = 30.sp), Modifier.weight(1f))
            Txt("${Build.MODEL}   ·   Android ${Build.VERSION.RELEASE}", T.body, color = TextSecondary)
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(1.8f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.fillMaxWidth().background(Surface,RoundedCornerShape(18.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Txt(app.s(R.string.tm_ram),T.body,Modifier.weight(1f))
                        Txt(memory?.let { "${it.available shr 20} / ${it.total shr 20} MiB" } ?: "—",T.body,
                            color = if (memory?.low == true) Danger else Accent)
                    }
                    Box(Modifier.fillMaxWidth().height(7.dp).background(SurfaceHigh,RoundedCornerShape(4.dp))) {
                        val ratio = memory?.let { it.available.toFloat()/it.total } ?: 0f
                        Box(Modifier.fillMaxWidth(ratio).fillMaxHeight().background(Accent,RoundedCornerShape(4.dp)))
                    }
                    Row {
                        Txt(app.s(R.string.tm_live), T.body, Modifier.weight(1f), color = TextSecondary)
                        Txt("${app.tabs.liveCount} / ${app.tabs.count}", T.body)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    modes.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { (id,name,_) ->
                                val on = id == current
                                FocusSurface({
                                    app.store.put(K.TV_MODE,id)
                                    app.tabs.trim()
                                }, Modifier.weight(1f).height(52.dp)
                                    .then(if (id == modes[selected].first) Modifier.focusRequester(initial) else Modifier),
                                    container = if (on) Accent.copy(alpha = .20f) else Surface, focusScale = 1.025f) {
                                    Row(Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            null, Modifier.size(22.dp), tint = if (on) Accent else TextSecondary)
                                        Spacer(Modifier.width(10.dp))
                                        Txt(app.s(name),T.body)
                                    }
                                }
                            }
                        }
                    }
                }
                Txt(app.s(modes[selected].third),T.body,Modifier.weight(1f),color = TextSecondary,maxLines = 3)
                FocusSurface({
                    if (!armed) armed = true else {
                        armed = false
                        val count = app.tabs.trim(force = true)
                        app.toast(R.string.tm_result,count)
                    }
                },Modifier.fillMaxWidth().height(54.dp).onFocusChanged { if (!it.isFocused) armed = false },
                    container = if (armed) Danger.copy(alpha = .25f) else SurfaceHigh, focusScale = 1.02f) {
                    Txt(app.s(if (armed) R.string.tm_confirm else R.string.tm_trim),T.body,
                        Modifier.align(Alignment.Center).padding(horizontal = 10.dp), maxLines = 2)
                }
                Txt(app.s(R.string.tm_hw),T.label,color = TextSecondary)
                Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                    val capabilities = codecs
                    if (capabilities.isNullOrEmpty()) Txt(if (capabilities == null) "…" else "—")
                    else capabilities.forEach { c ->
                        Column {
                            Txt(c.name,T.label,color = Accent)
                            Txt(c.level,T.body)
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight().background(Surface,RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp,vertical = 12.dp)) {
                Txt(app.s(R.string.tm_apps),T.title.copy(fontSize = 21.sp))
                Spacer(Modifier.height(8.dp))
                val list = installed
                if (list.isNullOrEmpty()) Txt(if (list == null) "…" else app.s(R.string.tm_empty),maxLines = 3)
                LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(5.dp)) {
                    items(list.orEmpty(), key = { it.component.flattenToShortString() }) { entry ->
                        FocusSurface({
                            if (app.locked || !app.foreground) return@FocusSurface
                            runCatching {
                                ctx.startActivity(tvIntent().setComponent(entry.component)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
                            }.onFailure { app.toast(R.string.tm_failed) }
                        },Modifier.fillMaxWidth().height(54.dp),container = SurfaceHigh,focusScale = 1.025f) {
                            Row(Modifier.align(Alignment.Center).padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                if (entry.icon != null) Image(entry.icon,null,Modifier.size(28.dp))
                                else Icon(Icons.Rounded.Apps,null,Modifier.size(26.dp),tint = Accent)
                                Spacer(Modifier.width(10.dp))
                                Txt(entry.name,T.body,Modifier.weight(1f))
                                Icon(Icons.Rounded.ArrowOutward,null,Modifier.size(19.dp),tint = Accent)
                            }
                        }
                    }
                }
                Txt("WebView  ·  " + (app.webViewVersion ?: "—"), T.caption)
            }
        }
    }
}
