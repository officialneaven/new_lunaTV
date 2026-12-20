package dev.local.webcast

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource as str
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.luna.browser.AppState
import com.luna.browser.Screen
import com.luna.browser.R as L
import com.luna.browser.data.*
import com.luna.browser.ui.components.*
import com.luna.browser.ui.theme.*
import com.luna.browser.ui.theme.Surface

import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.luna.browser.browser.BrowserController
import com.luna.browser.data.Suggest.Kind

@Composable
internal fun Search(app: AppState) {
    val initial = app.addressInitial
    var field by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val entries = remember {
        buildList {
            if (!app.tabs.current.isPrivate) {
                app.tabs.tabs.filter { !it.isPrivate && !it.isEmpty }.forEach { add(Suggest.Entry(it.title, it.url, Kind.Tab)) }
                app.store.history.forEachIndexed { i, h ->
                    add(Suggest.Entry(h.title, h.url, Kind.History, app.store.visitsOf(h.host), i))
                }
            }
            app.store.favorites.forEach { add(Suggest.Entry(it.title, it.url, Kind.Favorite)) }
        }
    }
    fun go(value: String, existing: Boolean = false) {
        if (value.isBlank()) return
        val url = app.store.resolve(value)
        if (!url.startsWith("http://") && !url.startsWith("https://")) return app.toast(R.string.bad)
        keyboard?.hide()
        app.addressOpen = false
        if (existing) app.resume(url) else app.openUrl(value)
    }
    BackHandler { app.addressOpen = false }
    Column(Modifier.fillMaxSize().background(Bg).clickable(enabled = false) {}.safeDrawingPadding()) {
        Row(Modifier.padding(vertical = 10.dp).padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Action(Icons.Rounded.ArrowBack, R.string.back) { app.addressOpen = false }
            TextField(field, { field = it }, Modifier.weight(1f).focusRequester(focus), singleLine = true,
                textStyle = T.label, shape = CircleShape, placeholder = { Txt(str(R.string.search), T.caption) },
                colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = SurfaceHigh, unfocusedContainerColor = SurfaceHigh),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { go(field.text) }), trailingIcon = {
                    if (field.text.isNotEmpty()) Action(Icons.Rounded.Close, android.R.string.cancel) { field = TextFieldValue() }
                    else if (app.voiceAvailable) Action(Icons.Rounded.Mic, L.string.home_voice, Accent, app.startVoice)
                })
        }
        val suggestions = remember(field.text) { Suggest.rank(field.text, entries) }
        LazyColumn(Modifier.fillMaxSize()) {
            if (field.text.isNotBlank()) item {
                Option(Icons.Rounded.Search, field.text, app.store.str(K.ENGINE)) { go(field.text) }
            }
            items(suggestions) { item ->
                val icon = when (item.kind) {
                    Kind.Tab -> Icons.Rounded.Tab
                    Kind.Favorite -> Icons.Rounded.Star
                    Kind.History -> Icons.Rounded.History
                }
                Option(icon, item.title.ifBlank { hostOf(item.url) }, item.url) { go(item.url, item.kind == Kind.Tab) }
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus(); keyboard?.show() }
}

@Composable
internal fun Pages(phone: SendActivity) {
    val app = phone.app
    val b = app.browser
    Column {
        if (app.findOpen) key(b) { FindBar(app, b) } else {
            Row(Modifier.fillMaxWidth().background(Surface).padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clip(CircleShape).background(if (b.isPrivate) AccentDeep else SurfaceHigh),
                    verticalAlignment = Alignment.CenterVertically) {
                    Action(if (b.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Tune, L.string.tb_site, Accent) {
                        phone.panel = Panel.Site
                    }
                    Box(Modifier.weight(1f).heightIn(min = 48.dp).clickable { app.openAddress(b.url) },
                        contentAlignment = Alignment.CenterStart) {
                        Txt(hostOf(b.url).ifBlank { str(R.string.search) }, T.label)
                    }
                    if (b.loading) Action(Icons.Rounded.Close, android.R.string.cancel) { b.webView.stopLoading() }
                    else Action(Icons.Rounded.Refresh, R.string.refresh) { b.reload() }
                }
                if (app.splitOn) Action(Icons.Rounded.CloseFullscreen, L.string.tb_split_off) { app.endSplit() }
                CastButton(phone)
                if (widePhone()) Dock(phone, inline = true)
            }
        }
        if (b.reader) Row(Modifier.fillMaxWidth().background(SurfaceHigh), horizontalArrangement = Arrangement.SpaceEvenly) {
            Action(Icons.Rounded.Remove, L.string.set_zoom) { b.changeReaderSize(-1) }
            Action(if (b.speaking) Icons.Rounded.Pause else Icons.Rounded.VolumeUp, R.string.read_aloud, Accent) { b.toggleSpeak() }
            Action(Icons.Rounded.Add, L.string.set_zoom) { b.changeReaderSize(1) }
            Action(Icons.Rounded.Close, android.R.string.cancel) { b.toggleReader() }
        }
        Box(Modifier.fillMaxSize()) {
            val panes = phone.cast.panes()
            if (panes.size == 1) Page(app, b, Modifier.fillMaxSize())
            else if (androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) Row {
                panes.forEach { page -> key(page) { Page(app, page, Modifier.weight(1f).fillMaxHeight()) } }
            } else Column {
                panes.forEach { page -> key(page) { Page(app, page, Modifier.weight(1f).fillMaxWidth()) } }
            }
        }
    }
}

@Composable
private fun Page(app: AppState, b: BrowserController, modifier: Modifier) {
    val selected = b === app.browser
    Box(if (app.splitOn) modifier.background(if (selected) Accent else SurfaceHigh).padding(2.dp) else modifier) {
        Embed(b.webView, Modifier.fillMaxSize().onSizeChanged { b.onViewSize(it.width, it.height) })
        if (b.loading) LinearProgressIndicator({ b.progress }, Modifier.fillMaxWidth().height(2.dp), color = Accent)
        if (b.url.isBlank()) Box(Modifier.fillMaxSize().background(Bg).clickable {
            if (!selected) app.switchPane()
            app.openAddress()
        }, contentAlignment = Alignment.Center) { Txt(str(R.string.search), T.label, color = Accent) }
        b.error?.let { error ->
            Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                MoonLogo(Modifier.size(42.dp))
                Txt(str(error.title), T.title, Modifier.padding(vertical = 12.dp), maxLines = 3)
                if (error.message != L.string.err_offline_m) Txt(str(error.message), T.caption, maxLines = 5)
                Button(b::retry, Modifier.padding(top = 18.dp)) { Text(str(L.string.err_retry)) }
            }
        }
    }
}

@Composable
private fun Embed(view: View, modifier: Modifier) {
    key(view) {
        AndroidView(factory = {
            (view.parent as? ViewGroup)?.removeView(view)
            view
        }, modifier = modifier)
    }
}

@Composable
internal fun Fullscreen(phone: SendActivity, view: View) {
    DisposableEffect(view) {
        val bars = WindowCompat.getInsetsController(phone.window, phone.window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { bars.show(WindowInsetsCompat.Type.systemBars()) }
    }
    Embed(view, Modifier.fillMaxSize().background(Color.Black))
}

@Composable
private fun FindBar(app: AppState, b: BrowserController) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    Row(Modifier.fillMaxWidth().background(Surface), verticalAlignment = Alignment.CenterVertically) {
        TextField(query, { query = it; b.find(it) }, Modifier.weight(1f).focusRequester(focus),
            singleLine = true, placeholder = { Txt(str(L.string.find_hint), T.caption) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { b.findNext(true) }))
        if (query.isNotEmpty()) Txt(str(L.string.find_count, if (b.findCount > 0) b.findIndex + 1 else 0, b.findCount), T.caption)
        Action(Icons.Rounded.KeyboardArrowUp, L.string.tb_back) { b.findNext(false) }
        Action(Icons.Rounded.KeyboardArrowDown, L.string.tb_forward) { b.findNext(true) }
        Action(Icons.Rounded.Close, android.R.string.cancel) { app.findOpen = false }
    }
    LaunchedEffect(b) { focus.requestFocus() }
    DisposableEffect(b) { onDispose { b.closeFind() } }
}
