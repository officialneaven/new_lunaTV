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

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable
internal fun Action(icon: ImageVector, label: Int, tint: Color = TextPrimary, click: () -> Unit) {
    IconButton(onClick = click, modifier = Modifier.size(48.dp)) {
        Icon(icon, str(label), tint = tint, modifier = Modifier.size(23.dp))
    }
}

@Composable
internal fun Header(title: String, back: () -> Unit, extra: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).heightIn(min = 60.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Action(Icons.Rounded.ArrowBack, R.string.back, click = back)
        Txt(title, T.title.copy(fontSize = 22.sp), Modifier.weight(1f))
        extra()
    }
}

@Composable
internal fun CastButton(phone: SendActivity) {
    val paired = phone.cast.target != null
    Action(if (paired) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
        if (paired) R.string.linked else R.string.link, if (paired) Accent else TextPrimary) {
        phone.cast.notice = null
        phone.panel = Panel.Cast
    }
}

@Composable
internal fun MobileBrowser(phone: SendActivity) {
    val app = phone.app
    val store = app.store
    val cast = phone.cast
    val screen = app.screen
    val browser = if (screen == Screen.Browser) app.browser else null
    fun back() {
        when {
            phone.panel != null -> phone.panel = null
            app.addressOpen -> app.addressOpen = false
            app.findOpen -> { app.findOpen = false; browser?.closeFind() }
            browser?.customView != null -> browser.exitFullscreen()
            screen == Screen.Tabs -> app.openTab(app.tabs.index)
            else -> app.back()
        }
    }
    BackHandler { back() }
    LunaTheme(store.str(K.THEME), store.bool(K.REDUCE_MOTION), store.bool(K.GLASS)) {
        Box(Modifier.fillMaxSize().background(Bg)) {
            if (browser == null) Aurora(animated = store.bool(K.ANIMATED_BG) && app.foreground, dim = .2f)
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (screen) {
                        Screen.Home -> Home(phone)
                        Screen.Browser -> Pages(phone)
                        Screen.Tabs -> TabGrid(app, ::back)
                        Screen.Favorites, Screen.History -> Library(app, screen == Screen.History)
                        Screen.Settings, Screen.Manager -> Preferences(app)
                        Screen.Profiles -> Profiles(phone)
                    }
                }
                if (ShareService.sharing) {
                    Option(Icons.Rounded.StopScreenShare, str(R.string.stop), color = Danger) { phone.stopLive() }
                }
                if (cast.linked) {
                    Row(Modifier.fillMaxWidth().background(AccentDeep).clickable { cast.unlink() }
                        .heightIn(min = 48.dp).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CastConnected, null, tint = TextPrimary)
                        Spacer(Modifier.width(10.dp))
                        Txt(str(R.string.follow), T.label)
                    }
                }
                if (screen == Screen.Home || browser != null && !app.findOpen && !widePhone()) Dock(phone)
            }
            if (app.addressOpen && !app.locked) Search(app)
            browser?.customView?.let { Fullscreen(phone, it) }
            ToastHost(app, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(10.dp))
            if (!app.locked) {
                Panels(phone)
                cast.incoming?.let { (url, pos) ->
                    AlertDialog(onDismissRequest = { cast.incoming = null },
                        title = { Txt(str(R.string.from_tv), T.title) },
                        text = { Txt(str(R.string.resume_page, java.net.URI(url).host, pos / 100), maxLines = 4) },
                        dismissButton = { TextButton({ cast.incoming = null }) { Text(str(android.R.string.cancel)) } },
                        confirmButton = { Button(cast::accept) { Text(str(R.string.resume_action)) } })
                }
            }
        }
    }
}

@Composable
internal fun widePhone(): Boolean = LocalConfiguration.current.run { screenHeightDp < 500 && screenWidthDp >= 520 }

@Composable
internal fun Dock(phone: SendActivity, inline: Boolean = false) {
    val app = phone.app
    val web = app.screen == Screen.Browser
    val shape = RoundedCornerShape(32.dp)
    Box((if (inline) Modifier.width(240.dp) else Modifier.fillMaxWidth()).then(if (web) Modifier.background(Surface) else Modifier.padding(14.dp, 8.dp)),
        contentAlignment = Alignment.Center) {
        Row(Modifier.widthIn(max = 510.dp).fillMaxWidth().then(
            if (web) Modifier else Modifier.clip(shape).background(SurfaceHigh.copy(alpha = .92f)).border(1.dp, Outline, shape)
        ).padding(if (inline) 0.dp else 4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            if (web) {
                Action(Icons.Rounded.ArrowBack, L.string.tb_back) { app.back() }
                Action(Icons.Rounded.Home, L.string.go_home) { app.goHome() }
            } else {
                Action(Icons.Rounded.History, L.string.nav_history) { app.navigate(Screen.History) }
                Action(Icons.Rounded.StarOutline, L.string.nav_favorites) { app.navigate(Screen.Favorites) }
            }
            IconButton(onClick = {
                val count = app.tabs.count
                app.newTab()
                if (app.tabs.count != count) app.openAddress()
            }, Modifier.size(48.dp)) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Accent, Color(0xFFB79BFF)))),
                    contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, str(L.string.tabs_new), tint = Bg) }
            }
            val tabsLabel = str(L.string.tb_tabs)
            IconButton(onClick = { app.openTabs() }, Modifier.size(48.dp).semantics { contentDescription = tabsLabel }) {
                Box(Modifier.size(22.dp).border(2.dp, if (app.tabs.current.isPrivate) Accent else TextPrimary,
                    RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                    Txt(app.tabs.count.toString(), T.label.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold))
                }
            }
            Action(Icons.Rounded.MoreHoriz, R.string.menu) { phone.panel = Panel.Menu }
        }
    }
}

@Composable
private fun SearchPill(app: AppState, modifier: Modifier, short: Boolean = false) {
    FocusSurface({ app.openAddress() }, modifier.heightIn(min = if (short) 48.dp else 60.dp), CircleShape, Glass) {
        Row(Modifier.align(Alignment.Center).fillMaxWidth().padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(if (app.tabs.current.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Search, null, tint = Accent)
            Txt(str(R.string.search), T.label, Modifier.padding(horizontal = 10.dp).weight(1f))
            if (app.voiceAvailable) Action(Icons.Rounded.Mic, L.string.home_voice, Accent, app.startVoice)
        }
    }
}

@Composable
private fun Home(phone: SendActivity) {
    val app = phone.app
    val store = app.store
    val incognito = app.tabs.current.isPrivate
    val wide = widePhone()
    val sites = remember(store.version, app.lang, incognito) {
        if (incognito) emptyList() else store.siteItems(app.lang)
    }
    val recent = remember(store.version, incognito, store.bool(K.SHOW_CONTINUE)) {
        if (incognito || !store.bool(K.SHOW_CONTINUE)) emptyList() else store.continueItems()
    }
    val favorites = remember(store.version) { store.favoriteItems() }
    LazyColumn(contentPadding = PaddingValues(bottom = 18.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                MoonLogo(Modifier.size(30.dp))
                Txt("Luna", T.title.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold), Modifier.padding(start = 9.dp))
                if (wide) SearchPill(app, Modifier.weight(1f).padding(horizontal = 18.dp), short = true)
                else Spacer(Modifier.weight(1f))
                if (!ShareService.sharing && android.os.Build.VERSION.SDK_INT >= 29)
                    Action(Icons.Rounded.Mouse, R.string.air_title, click = phone::openAirMouse)
                CastButton(phone)
                IconButton({ app.navigate(Screen.Profiles) }) {
                    val color = Color(ProfileRules.colors[store.currentProfile.color.mod(ProfileRules.colors.size)])
                    Box(Modifier.size(32.dp).background(color.copy(alpha = .19f), CircleShape).border(1.dp, color.copy(alpha = .4f), CircleShape),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PersonOutline, str(L.string.set_cat_profiles), tint = color, modifier = Modifier.size(21.dp))
                    }
                }
            }
            if (wide) Spacer(Modifier.height(16.dp))
            else Column(Modifier.padding(horizontal = 20.dp, vertical = 26.dp)) {
                Txt(if (incognito) str(L.string.priv_badge) else greeting(app),
                    T.display.copy(fontSize = 32.sp, letterSpacing = (-.8).sp), maxLines = 2)
                Spacer(Modifier.height(5.dp))
                Txt(str(when { !app.online -> L.string.err_offline_t; incognito -> L.string.priv_hint; else -> L.string.home_prompt }),
                    T.caption, maxLines = 3)
                Spacer(Modifier.height(22.dp))
                SearchPill(app, Modifier.fillMaxWidth())
            }
        }
        if (recent.isNotEmpty()) item { Shelf(app, L.string.home_continue, recent, Screen.History) }
        if (favorites.isNotEmpty()) item { Shelf(app, L.string.home_favorites, favorites, Screen.Favorites) }
        if (sites.isNotEmpty()) item {
            Txt(str(L.string.home_your_sites), T.body, Modifier.padding(start = 20.dp, bottom = 14.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                val columns = ((maxWidth.value + 12) / 168).toInt().coerceIn(2, 5)
                val width = (maxWidth - 12.dp * (columns - 1)) / columns
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    sites.chunked(columns).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { site ->
                                MediaCard(site, width, {}, { app.openUrl(site.url) }, showTitle = false, compact = true) {
                                    val symbol = when (site.subtitle) {
                                        "youtube.com" -> Icons.Rounded.PlayCircle
                                        "vnexpress.net" -> Icons.Rounded.Newspaper
                                        "tuoitre.vn" -> Icons.Rounded.Article
                                        "vtvgo.vn" -> Icons.Rounded.LiveTv
                                        "zingmp3.vn" -> Icons.Rounded.MusicNote
                                        "google.com" -> Icons.Rounded.Search
                                        "facebook.com" -> Icons.Rounded.Groups
                                        "reddit.com" -> Icons.Rounded.Forum
                                        "twitch.tv" -> Icons.Rounded.SportsEsports
                                        "wikipedia.org" -> Icons.Rounded.AutoStories
                                        else -> Icons.Rounded.Language
                                    }
                                    Icon(symbol, null, Modifier.size(28.dp), tint = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Shelf(app: AppState, title: Int, entries: List<MediaItem>, more: Screen) {
    Row(Modifier.fillMaxWidth().clickable { app.navigate(more) }.padding(horizontal = 20.dp).height(48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Txt(str(title), T.body, Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, null, tint = TextSecondary)
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(20.dp, 2.dp, 20.dp, 20.dp)) {
        items(entries) { item ->
            MediaCard(item, 196.dp, {}, {
                if (app.tabs.current.isPrivate) app.openUrl(item.url) else app.resume(item.url)
            }, compact = true)
        }
    }
}

@Composable
private fun TabGrid(app: AppState, back: () -> Unit) {
    Column {
        Header(str(L.string.tabs_title) + "  ·  " + app.tabs.count, back) {
            Action(Icons.Rounded.VisibilityOff, L.string.priv_new_tab, Accent) { app.newPrivateTab() }
            Action(Icons.Rounded.Add, L.string.tabs_new) { app.newTab() }
        }
        LazyVerticalGrid(GridCells.Adaptive(144.dp), contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            itemsIndexed(app.tabs.tabs) { i, tab ->
                val shape = RoundedCornerShape(20.dp)
                val current = i == app.tabs.index
                Column(Modifier.clip(shape).background(Surface).border(if (current) 2.dp else 1.dp,
                    if (current) Accent else Outline, shape).clickable { app.openTab(i) }) {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Txt(if (tab.isPrivate) str(L.string.priv_badge) else hostOf(tab.url).ifEmpty { str(L.string.tabs_new) },
                            T.caption, Modifier.weight(1f), if (current) Accent else TextPrimary)
                        Action(Icons.Rounded.Close, L.string.tabs_close) { app.closeTab(i) }
                    }
                    Box(Modifier.fillMaxWidth().aspectRatio(1.16f).padding(horizontal = 6.dp)
                        .clip(RoundedCornerShape(14.dp)).background(SurfaceHigh), contentAlignment = Alignment.Center) {
                        if (tab.isPrivate) Icon(Icons.Rounded.VisibilityOff, null, tint = Accent)
                        else {
                            MoonLogo(Modifier.size(36.dp))
                            Art(app.store.tabThumb(tab.url) ?: app.store.artForUrl(tab.url), Modifier.fillMaxSize())
                        }
                    }
                    Txt(tab.title.ifBlank { tab.url.ifBlank { str(L.string.tb_home) } }, T.caption, Modifier.padding(12.dp))
                }
            }
        }
    }
}
