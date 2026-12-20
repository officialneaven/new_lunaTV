package dev.local.webcast

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource as str
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import com.luna.browser.ui.theme.*

@Composable
internal fun AirSetup(control: AirControl, connect: (String) -> Unit) {
    val pairing = control.pairing
    val busy = control.busy
    val focus = LocalFocusManager.current
    var code by remember(pairing) { mutableStateOf("") }
    var confirmForget by remember { mutableStateOf(false) }
    val endpoint = TvEndpoint.parse(control.address)
    val shape = RoundedCornerShape(18.dp)
    val scroll = rememberScrollState()
    LaunchedEffect(control.notice, pairing) { scroll.scrollTo(0) }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(20.dp, 6.dp, 20.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(true,false).forEach { pair ->
                val selected = pair == pairing
                FilterChip(selected, { control.mode(pair) }, enabled = !busy && (pair || control.hasPair),
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                    label = { Text(str(if (pair) R.string.air_pair else R.string.connect)) },
                    leadingIcon = { Icon(if (pair) Icons.Rounded.Phonelink else Icons.Rounded.Mouse,null,
                        tint = if (selected) Accent else TextSecondary) })
            }
        }
        if (control.notice != 0) {
            val good = control.notice == R.string.air_paired
            Text(str(control.notice),color = if (good) Success else Danger,style = MaterialTheme.typography.bodyMedium)
        }
        Text(str(if (pairing) R.string.air_pair_help else R.string.air_connect_help),style = T.label)
        if (control.choices.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().background(SurfaceHigh,shape)) {
                control.choices.forEach { item ->
                    val selected = control.address == item.toString()
                    Row(Modifier.fillMaxWidth().clickable(enabled = !busy) {
                        control.address = item.toString()
                        focus.clearFocus()
                    }.padding(16.dp,14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tv,null,tint = Accent)
                        Spacer(Modifier.width(14.dp))
                        Text(item.toString(),Modifier.weight(1f),style = T.label)
                        if (selected) Icon(Icons.Rounded.CheckCircle,null,tint = Success)
                    }
                }
            }
        }
        OutlinedTextField(control.address, {
            control.address = it.filter { c -> c in "0123456789.:" }.take(21)
        },modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy, shape = shape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            label = { Text(str(R.string.host)) },
            leadingIcon = { Icon(Icons.Rounded.Wifi,null) })
        if (pairing) OutlinedTextField(code, { code = it.filter { c -> c in '0'..'9' }.take(6) },
            modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy, shape = shape,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            label = { Text(str(R.string.air_code)) }, leadingIcon = { Icon(Icons.Rounded.Key,null) })
        Text(str(R.string.air_warning),style = T.caption)
        Button(onClick = {
            focus.clearFocus()
            connect(code)
            code = ""
        },enabled = endpoint != null && !busy && (!pairing || code.length == 6),
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(22.dp),strokeWidth = 2.dp,color = Accent)
            else {
                Text(str(if (pairing) R.string.air_pair else R.string.connect))
                Spacer(Modifier.width(10.dp))
                Icon(Icons.Rounded.ArrowForward,null)
            }
        }
        if (control.hasPair && !busy) TextButton({ confirmForget = true },Modifier.align(Alignment.CenterHorizontally)) {
            Text(str(R.string.air_forget),color = TextSecondary)
        }
    }
    if (confirmForget) AlertDialog(onDismissRequest = { confirmForget = false },
        title = { Text(str(R.string.air_forget)) },
        text = { Text(str(R.string.air_revoke)) },
        confirmButton = { TextButton({ confirmForget = false; control.forget() }) { Text(str(R.string.air_forget)) } },
        dismissButton = { TextButton({ confirmForget = false }) { Text(str(android.R.string.cancel)) } })
}
