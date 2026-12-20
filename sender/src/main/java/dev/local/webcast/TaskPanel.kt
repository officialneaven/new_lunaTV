package dev.local.webcast

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.res.stringResource as str
import androidx.compose.ui.unit.dp
import com.luna.browser.ui.theme.*
import kotlinx.coroutines.*

@Composable
internal fun TaskPanel(control: AirControl) {
    val tools = remember { control.tools() } ?: return
    TaskPanel { stop -> if (stop == null) tools.tasks() else tools.stop(stop) }
}

@Composable
internal fun TaskPanel(query: suspend (TvTask?) -> List<TvTask>) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var report by remember { mutableIntStateOf(0) }
    var apps by remember { mutableStateOf(emptyList<TvTask>()) }
    var selected by remember { mutableStateOf<TvTask?>(null) }
    fun refresh(stop: TvTask? = null) {
        if (busy) return
        busy = true
        report = 0
        scope.launch {
            try {
                apps = query(stop)
                if (stop != null) report = if (apps.none { it.pkg == stop.pkg }) R.string.air_stopped else R.string.air_task_error
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { report = R.string.air_task_error }
            finally { busy = false }
        }
    }
    LaunchedEffect(Unit) { refresh() }
    LazyColumn(Modifier.fillMaxSize(),contentPadding = PaddingValues(18.dp,6.dp,18.dp,28.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(str(R.string.air_task_info),style = T.caption,modifier = Modifier.weight(1f))
                IconButton({ refresh() },enabled = !busy) { Icon(Icons.Rounded.Refresh,str(R.string.refresh),tint = Accent) }
            }
            Spacer(Modifier.height(12.dp))
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (report != 0) Text(str(report),color = if (report == R.string.air_stopped) Success else Danger)
            else if (apps.isEmpty()) Text(str(R.string.air_empty),style = T.label)
        }
        for (installed in listOf(true,false)) {
            val group = apps.filter { it.installed == installed }
            if (group.isNotEmpty()) item {
                Text(str(if (installed) R.string.air_installed else R.string.air_optional),
                    color = Accent,style = T.label,modifier = Modifier.padding(top = 20.dp,bottom = 6.dp))
            }
            items(group,key = { it.pkg }) { task ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp),verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(task.label,style = T.label)
                        Text(task.pkg,style = MaterialTheme.typography.bodySmall,color = TextSecondary)
                        Text("RSS · ${task.rssKb/1024} MiB",style = T.caption)
                    }
                    TextButton({ selected=task },enabled = !busy) { Text(str(R.string.air_stop),color = Danger) }
                }
                HorizontalDivider(color = Outline)
            }
        }
    }
    selected?.let { item ->
        AlertDialog(onDismissRequest = { selected=null },title = { Text(item.label) },
            text = { Text(item.pkg + "\n\n" + str(R.string.air_confirm)) },
            confirmButton = { TextButton({ selected=null; refresh(item) }) { Text(str(R.string.air_stop),color=Danger) } },
            dismissButton = { TextButton({ selected=null }) { Text(str(android.R.string.cancel)) } })
    }
}
