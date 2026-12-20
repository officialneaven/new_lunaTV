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

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import dev.local.cast.Session

@Composable
internal fun Option(icon: ImageVector, label: String, description: String? = null, color: Color = TextPrimary, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = click).heightIn(min = 54.dp).padding(20.dp, 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (color == TextPrimary) Accent else color, modifier = Modifier.size(23.dp))
        Column(Modifier.padding(start = 16.dp).weight(1f)) {
            Txt(label, T.label, color = color, maxLines = 2)
            description?.let { Txt(it, T.caption.copy(fontSize = 13.sp), Modifier.padding(top = 3.dp)) }
        }
    }
}

@Composable
internal fun Toggle(label: Int, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { change(!checked) }.padding(horizontal = 20.dp).heightIn(min = 54.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Txt(str(label), T.label, Modifier.weight(1f).padding(end = 12.dp), maxLines = 3)
        Switch(checked, change)
    }
}

@Composable
internal fun Zoom(value: Int, change: (Int) -> Unit) {
    Row(Modifier.padding(start = 20.dp, end = 8.dp).heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(str(L.string.site_zoom), T.label, Modifier.weight(1f))
        Action(Icons.Rounded.Remove, L.string.set_zoom) { change((value - 10).coerceAtLeast(60)) }
        Txt("$value%", T.label, color = Accent)
        Action(Icons.Rounded.Add, L.string.set_zoom) { change((value + 10).coerceAtMost(200)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Panels(phone: SendActivity) {
    val panel = phone.panel ?: return
    val app = phone.app
    val b = if (app.screen == Screen.Browser) app.browser else null
    ModalBottomSheet(onDismissRequest = { phone.panel = null; phone.cast.draft = "" }, containerColor = Surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        key(panel) {
            Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(bottom = 18.dp)) {
                when (panel) {
                    Panel.Menu -> Menu(phone)
                    Panel.Cast -> CastPanel(phone)
                    Panel.Site -> if (b != null) {
                        val store = app.store
                        val url = b.url
                        val options = store.overrideFor(url)
                        fun save(o: SiteOverride, reload: Boolean = true) {
                            store.setOverride(url, o)
                            b.siteSettingsChanged(reload)
                        }
                        Txt(hostOf(url), T.title, Modifier.padding(horizontal = 20.dp))
                        Txt(str(L.string.tb_blocked_n, b.pageBlocked), T.caption, Modifier.padding(20.dp, 8.dp))
                        Toggle(L.string.site_desktop, store.desktopFor(url)) { save(options.copy(desktop = it)) }
                        Toggle(L.string.site_adblock, store.adblockFor(url)) { save(options.copy(adblock = it)) }
                        Toggle(L.string.site_dark, store.darkFor(url)) { save(options.copy(dark = it)) }
                        Zoom(store.zoomFor(url)) { save(options.copy(zoom = it), false) }
                        Option(Icons.Rounded.RestartAlt, str(L.string.site_reset)) { save(SiteOverride()) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Menu(phone: SendActivity) {
    val app = phone.app
    fun done(action: () -> Unit) { phone.panel = null; action() }
    if (app.screen == Screen.Browser) {
        val b = app.browser
        val saved = app.store.isFavorite(b.url)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Action(Icons.Rounded.ArrowForward, L.string.tb_forward, if (b.canGoForward) Accent else TextSecondary) { done { b.goForward() } }
            if (!b.isPrivate) {
                Action(if (saved) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    if (saved) L.string.fav_remove else L.string.tb_save, if (saved) Accent else TextPrimary) { done { b.toggleFavorite() } }
            }
            Action(Icons.Rounded.ContentCopy, R.string.copy) { done {
                phone.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("URL", b.url))
                app.toast(L.string.ph_copied)
            } }
            Action(Icons.Rounded.Share, R.string.share) { done {
                phone.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, b.url), null))
            } }
            Action(Icons.Rounded.Tune, L.string.tb_site) { phone.panel = Panel.Site }
        }
        HorizontalDivider(Modifier.padding(16.dp, 8.dp), color = Outline)
        Option(Icons.Rounded.VerticalSplit, str(if (app.splitOn) L.string.tb_split_off else L.string.tb_split)) { done { app.toggleSplit() } }
        Option(Icons.Rounded.FindInPage, str(L.string.tb_find)) { done { app.findOpen = true } }
        Option(Icons.Rounded.MenuBook, str(L.string.tb_read), color = if (b.reader) Accent else TextPrimary) { done { b.toggleReader() } }
    }
    Option(Icons.Rounded.VisibilityOff, str(L.string.priv_new_tab)) { done { app.newPrivateTab() } }
    Option(Icons.Rounded.StarOutline, str(L.string.nav_favorites)) { done { app.navigate(Screen.Favorites) } }
    Option(Icons.Rounded.History, str(L.string.nav_history)) { done { app.navigate(Screen.History) } }
    if (!ShareService.sharing && android.os.Build.VERSION.SDK_INT >= 29)
        Option(Icons.Rounded.Mouse, str(R.string.air_title), click = phone::openAirMouse)
    Option(Icons.Rounded.Cast, str(R.string.title), phone.cast.target?.host) { phone.cast.notice = null; phone.panel = Panel.Cast }
    Option(Icons.Rounded.PersonOutline, str(L.string.set_cat_profiles)) { done { app.navigate(Screen.Profiles) } }
    Option(Icons.Rounded.Settings, str(L.string.nav_settings)) { done { app.navigate(Screen.Settings) } }
}

@Composable
private fun CastPanel(phone: SendActivity) {
    val cast = phone.cast
    val tv = cast.target
    val app = phone.app
    var manual by remember { mutableStateOf(false) }
    var live by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var composing by remember { mutableStateOf(cast.draft.isNotBlank()) }
    val pages = cast.panes()
    Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (tv == null) Icons.Rounded.Cast else Icons.Rounded.CastConnected, null, tint = Accent)
        Txt(str(R.string.title), T.title, Modifier.padding(start = 12.dp))
    }
    val busy = cast.busy
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(20.dp))
    cast.notice?.let { Txt(str(it), T.caption, Modifier.padding(20.dp, 8.dp), color = Danger, maxLines = 4) }
    if (tv == null) {
        Column(Modifier.padding(20.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                Button(cast::pairAir,Modifier.fillMaxWidth().heightIn(min = 52.dp),enabled = !busy) {
                    Icon(Icons.Rounded.Mouse,null)
                    Spacer(Modifier.width(12.dp))
                    Text(str(R.string.air_cast))
                }
            }
            Txt(str(R.string.subtitle), T.caption, maxLines = 5)
            Button(phone::scan, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy) {
                Icon(Icons.Rounded.QrCodeScanner, null)
                Spacer(Modifier.width(12.dp))
                Text(str(R.string.scan))
            }
            if (manual) {
                var host by remember { mutableStateOf(cast.lastHost) }
                var pin by remember { mutableStateOf("") }
                OutlinedTextField(host, { host = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(str(R.string.host)) })
                OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(6) }, Modifier.fillMaxWidth(), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(), label = { Text(str(R.string.pin)) })
                Button({ cast.pairPin(host, pin) }, Modifier.fillMaxWidth(), enabled = !busy && pin.length == 6) {
                    Text(str(R.string.connect))
                }
            } else TextButton({ manual = true }, Modifier.fillMaxWidth()) { Text(str(R.string.manual)) }
        }
    } else {
        Option(Icons.Rounded.Tv, str(R.string.paired, tv.host),
            str(if (tv.qrPaired) R.string.guide else R.string.qr_needed)) { cast.disconnect() }
        if (!composing && pages.isNotEmpty() && pages.none { it.isPrivate }) {
            Button({ cast.present(pages) }, Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().heightIn(min = 50.dp),
                enabled = !busy) { Text(str(if (pages.size == 2) R.string.split else R.string.project)) }
        }
        if (tv.qrPaired) Option(Icons.Rounded.MoveToInbox, str(R.string.pull)) { cast.pull() }
        if (cast.linked) Option(Icons.Rounded.LinkOff, str(R.string.follow)) { cast.unlink() }
        Option(Icons.Rounded.Tab, str(R.string.select_tabs)) { picking = !picking; composing = true }
        if (picking) {
            app.tabs.tabs.filter { !it.isPrivate && Session.pages(it.url)?.singleOrNull() == it.url }
                .distinctBy { it.url }.forEach { tab ->
                    val links = cast.draft.lines().filter { it.isNotBlank() }
                    val selected = tab.url in links
                    Option(if (selected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        tab.title.ifEmpty { hostOf(tab.url) }, hostOf(tab.url)) {
                        cast.draft = (if (selected) links - tab.url else links + tab.url).joinToString("\n")
                    }
                }
        }
        if (!composing) Option(Icons.Rounded.Link, str(R.string.send)) { composing = true }
        else Column(Modifier.padding(horizontal = 20.dp)) {
            OutlinedTextField(cast.draft, { cast.draft = it }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 5,
                placeholder = { Text(str(R.string.pages)) })
            Button({ cast.sendDraft(false) }, Modifier.fillMaxWidth().padding(top = 10.dp), enabled = !busy) { Text(str(R.string.send)) }
            if (Session.pages(cast.draft)?.size == 2) TextButton({ cast.sendDraft(true) }, Modifier.fillMaxWidth()) { Text(str(R.string.split)) }
        }
        HorizontalDivider(Modifier.padding(20.dp, 10.dp), color = Outline)
        if (!ShareService.sharing && !app.tabs.current.isPrivate && pages.none { it.isPrivate })
            Option(Icons.Rounded.ScreenShare, str(R.string.live)) { live = true }
    }
    if (ShareService.sharing) Option(Icons.Rounded.StopScreenShare, str(R.string.stop), color = Danger) { phone.stopLive(); phone.panel = null }
    if (live) AlertDialog(onDismissRequest = { live = false },
        text = { Txt(str(R.string.warning), T.label, maxLines = 10) },
        dismissButton = { TextButton({ live = false }) { Text(str(android.R.string.cancel)) } },
        confirmButton = { Button({ live = false; phone.project() }) { Text(str(android.R.string.ok)) } })
}
