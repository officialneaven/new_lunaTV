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

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.luna.browser.browser.WebProfiles
import kotlinx.coroutines.launch

@Composable
internal fun Library(app: AppState, history: Boolean) {
    val store = app.store
    var confirm by remember { mutableStateOf(false) }
    val entries = remember(store.version, history) {
        if (history) store.continueItems(store.history.size) else store.favoriteItems()
    }
    Column {
        Header(str(if (history) L.string.hist_title else L.string.fav_title), app::back) {
            if (history && entries.isNotEmpty()) Action(Icons.Rounded.DeleteOutline, L.string.hist_clear) { confirm = true }
        }
        if (entries.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Txt(str(if (history) L.string.hist_empty_t else L.string.fav_empty_t), T.body, color = TextSecondary)
        }
        LazyColumn {
            items(entries) { entry ->
                Row(Modifier.fillMaxWidth().clickable {
                    if (app.tabs.current.isPrivate) app.openUrl(entry.url) else app.resume(entry.url)
                }.padding(start = 20.dp, end = 10.dp).heightIn(min = 76.dp), verticalAlignment = Alignment.CenterVertically) {
                    SiteIcon(entry.title, entry.icon, 38.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Txt(entry.title, T.label)
                        Txt(entry.subtitle + if (history) "  ·  " + timeAgo(app, entry.time) else "",
                            T.caption.copy(fontSize = 13.sp), Modifier.padding(top = 4.dp))
                    }
                    if (!history) Action(Icons.Rounded.Star, L.string.fav_remove, Accent) {
                        store.favorites.firstOrNull { it.url == entry.url }?.let(store::removeFavorite)
                    }
                }
            }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Txt(str(R.string.clear_ask), T.body, maxLines = 3) },
        dismissButton = { TextButton({ confirm = false }) { Text(str(android.R.string.cancel)) } },
        confirmButton = { Button({ store.clearHistory(); confirm = false; app.toast(L.string.toast_history_cleared) }) {
            Text(str(L.string.hist_clear))
        } })
}

@Composable
private fun Heading(label: Int) {
    Txt(str(label), T.body, Modifier.padding(start = 20.dp, top = 24.dp, bottom = 10.dp), color = Accent)
}

@Composable
internal fun Preferences(app: AppState) {
    val store = app.store
    val names = mapOf("luna" to L.string.theme_luna, "dusk" to L.string.theme_dusk, "forest" to L.string.theme_forest,
        "ocean" to L.string.theme_ocean, "night" to L.string.theme_night, "sakura" to L.string.theme_sakura,
        "graphite" to L.string.theme_graphite)
    Column {
        Header(str(L.string.set_title), app::back)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 30.dp)) {
            Heading(L.string.set_theme)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(20.dp, 6.dp)) {
                items(Themes.all) { palette ->
                    val selected = palette.id == store.str(K.THEME)
                    val shape = RoundedCornerShape(18.dp)
                    Column(Modifier.width(112.dp).clip(shape).background(palette.surface)
                        .border(if (selected) 2.dp else 1.dp, if (selected) Accent else Outline, shape)
                        .clickable { store.put(K.THEME, palette.id) }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(36.dp).background(palette.accent, CircleShape), contentAlignment = Alignment.Center) {
                            if (selected) Icon(Icons.Rounded.Check, null, tint = palette.bg)
                        }
                        Txt(str(names.getValue(palette.id)), T.caption, Modifier.padding(top = 8.dp), color = TextPrimary)
                    }
                }
            }
            @Composable fun setting(label: Int, key: String) { Toggle(label, store.bool(key)) { store.put(key, it) } }
            setting(L.string.set_glass, K.GLASS)
            setting(L.string.set_anim_bg, K.ANIMATED_BG)
            setting(L.string.set_reduce, K.REDUCE_MOTION)
            setting(L.string.set_continue, K.SHOW_CONTINUE)
            Toggle(L.string.launch_resume, store.str(K.LAUNCH) == "resume") { store.put(K.LAUNCH, if (it) "resume" else "home") }
            Heading(L.string.set_cat_browsing)
            Txt(str(L.string.set_engine), T.label, Modifier.padding(horizontal = 20.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
                items(searchEnginesFor(app.lang)) { engine ->
                    FilterChip(store.str(K.ENGINE) == engine, { store.put(K.ENGINE, engine) }, { Text(engine) })
                }
            }
            Zoom(store.int(K.ZOOM)) { store.put(K.ZOOM, it) }
            setting(L.string.set_desktop, K.DESKTOP)
            setting(L.string.set_dark, K.DARK_PAGES)
            setting(L.string.set_popups, K.BLOCK_POPUPS)
            setting(L.string.set_cookies, K.COOKIE_BANNERS)
            setting(L.string.set_3p, K.THIRD_PARTY)
            Heading(L.string.set_cat_adblock)
            setting(L.string.set_adblock, K.ADBLOCK)
            FilterLists.forEach { list -> Toggle(list.name, app.ads.isEnabled(list.id)) { app.ads.setEnabled(list.id, it) } }
            Option(Icons.Rounded.Update, str(if (app.ads.updating) L.string.st_updating else L.string.set_update),
                str(L.string.tb_blocked_n, app.ads.blockedCount)) {
                if (!app.ads.updating) app.scope.launch {
                    app.toast(if (app.ads.update()) L.string.toast_filters_ok else L.string.toast_filters_fail)
                }
            }
            Option(Icons.Rounded.History, str(L.string.nav_history)) { app.navigate(Screen.History) }
            Option(Icons.Rounded.ManageAccounts, str(L.string.set_cat_profiles)) { app.navigate(Screen.Profiles) }
            Txt("Luna Mobile  " + app.versionName, T.caption, Modifier.padding(20.dp))
        }
    }
}

@Composable
internal fun Profiles(phone: SendActivity) {
    val app = phone.app
    val store = app.store
    var pending by remember { mutableStateOf<Profile?>(null) }
    var name by remember { mutableStateOf("") }
    fun select(id: String) {
        if (id != store.profileId) {
            phone.cast.disconnect()
            phone.cast.draft = ""
        }
        app.switchProfile(id)
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Header(str(L.string.set_cat_profiles), app::back)
        Txt(str(L.string.prof_sub), T.caption, Modifier.padding(20.dp, 10.dp), maxLines = 4)
        store.profiles.forEach { profile ->
            val locked = store.hasPin(profile.id)
            Option(if (locked) Icons.Rounded.Lock else Icons.Rounded.Person, app.profileLabel(profile),
                color = Color(ProfileRules.colors[profile.color.mod(ProfileRules.colors.size)])) {
                if (locked) pending = profile else select(profile.id)
            }
        }
        Option(Icons.Rounded.PersonOutline, str(L.string.prof_guest), str(L.string.prof_guest_hint)) { select(ProfileRules.GUEST) }
        if (!app.locked && store.profiles.size < ProfileRules.MAX) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(name, { name = it.take(ProfileRules.MAX_NAME) }, Modifier.weight(1f),
                    label = { Text(str(L.string.prof_name_hint)) }, singleLine = true)
                Action(Icons.Rounded.PersonAdd, L.string.prof_add, Accent) {
                    if (name.isNotBlank()) store.addProfile(name)?.let { select(it.id) }
                }
            }
        }
        Txt(str(L.string.prof_signins) + "  ·  " + str(if (WebProfiles.supported()) L.string.prof_signins_sep else L.string.prof_signins_shared),
            T.caption, Modifier.padding(20.dp), maxLines = 3)
    }
    pending?.let { profile ->
        var pin by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(onDismissRequest = { pending = null }, title = { Text(str(L.string.prof_pin_for, app.profileLabel(profile))) },
            text = { Column {
                OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(4) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation())
                error?.let { Txt(it, T.caption, color = Danger, maxLines = 3) }
            } },
            confirmButton = { Button({
                error = app.tryPin(profile.id, pin)
                if (error == null) select(profile.id)
            }, enabled = pin.length == 4) { Text(str(android.R.string.ok)) } })
    }
}
