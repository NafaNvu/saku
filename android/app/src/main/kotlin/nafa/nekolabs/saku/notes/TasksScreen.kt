package nafa.nekolabs.saku.notes

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.remember
import androidx.compose.ui.res.painterResource
import nafa.nekolabs.saku.R
import nafa.nekolabs.saku.ui.Screen
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import nafa.nekolabs.saku.ui.ErrorText
import nafa.nekolabs.saku.ui.load
import nafa.nekolabs.saku.ui.rememberActions

private val REPEATS = listOf("none" to "Sekali", "daily" to "Harian", "weekly" to "Mingguan", "monthly" to "Bulanan")

private fun pickDateTime(context: Context, onPick: (Long) -> Unit) {
    val c = Calendar.getInstance()
    DatePickerDialog(context, { _, year, month, day ->
        TimePickerDialog(context, { _, hour, minute ->
            c.set(year, month, day, hour, minute, 0)
            c.set(Calendar.MILLISECOND, 0)
            onPick(c.timeInMillis)
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), DateFormat.is24HourFormat(context)).show()
    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
}

private fun format(context: Context, at: Long): String =
    DateFormat.getMediumDateFormat(context).format(Date(at)) + " " + DateFormat.getTimeFormat(context).format(Date(at))

@Composable
fun TasksScreen() {
    val context = LocalContext.current
    val actions = rememberActions()
    var title by rememberSaveable { mutableStateOf("") }
    var due by rememberSaveable { mutableStateOf<Long?>(null) }
    var repeat by rememberSaveable { mutableStateOf("none") }
    val tasks by actions.load { it.taskList(500u) }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) actions.error = "Izin notifikasi ditolak: pengingat tidak akan muncul"
    }

    var doomed by remember { mutableStateOf<String?>(null) }

    Screen("Tugas") {
        // One scrolling list, so the form never pushes the tasks off a small screen.
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth().testTag("task-title"), label = { Text("Tugas baru") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                // Ask only when the user actually wants a reminder.
                                if (Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                                pickDateTime(context) { due = it }
                            }) { Text(due?.let { format(context, it) } ?: "Atur tenggat") }
                            if (due != null) TextButton(onClick = { due = null; repeat = "none" }) { Text("Tanpa tenggat") }
                        }
                        if (due != null) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                REPEATS.forEach { (value, label) -> FilterChip(selected = repeat == value, onClick = { repeat = value }, label = { Text(label) }) }
                            }
                        }
                        Button(
                            enabled = title.isNotBlank(),
                            onClick = {
                                actions.run({
                                    it.taskCreate(title, "", due, repeat)
                                    scheduleReminders(context.applicationContext, it)
                                }) { title = ""; due = null; repeat = "none" }
                            },
                        ) { Text("Tambah") }
                        ErrorText(actions.error)
                    }
                }
            }
            items(tasks.orEmpty(), key = { it.id }) { task ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = task.done,
                            enabled = !task.done && !actions.busy,
                            modifier = Modifier.testTag("done-${task.title}"),
                            onCheckedChange = {
                                val offset = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000
                                actions.run({
                                    it.taskComplete(task.id, offset)
                                    scheduleReminders(context.applicationContext, it)
                                })
                            },
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            Text(task.title, textDecoration = if (task.done) TextDecoration.LineThrough else null)
                            task.dueAt?.let { at ->
                                val late = !task.done && at < System.currentTimeMillis()
                                Text(
                                    format(context, at) + (REPEATS.firstOrNull { it.first == task.repeat && it.first != "none" }?.let { " · ${it.second}" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        IconButton(onClick = { doomed = task.id }) {
                            Icon(painterResource(R.drawable.ic_delete), "Hapus tugas", tint = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }

    doomed?.let { id ->
        AlertDialog(
            onDismissRequest = { doomed = null },
            title = { Text("Hapus tugas?") },
            confirmButton = { TextButton(onClick = { doomed = null; actions.run({ it.taskDelete(id) }) }) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = { doomed = null }) { Text("Batal") } },
        )
    }
}
