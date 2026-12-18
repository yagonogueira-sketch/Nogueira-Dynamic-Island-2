package com.seupacote.dynamicisland.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.TaskItem
import com.seupacote.dynamicisland.data.TaskPriority

private enum class TaskFilter(val label: String) { PENDING("Pendentes"), DONE("Concluídas"), ALL("Todas") }

private fun priorityColor(p: TaskPriority) = when (p) {
    TaskPriority.LOW -> Color(0xFF66BB6A)
    TaskPriority.NORMAL -> Color(0xFF42A5F5)
    TaskPriority.HIGH -> Color(0xFFFF5252)
}

/** Escolhe um horário (ou limpa) com o relógio do Android. */
fun pickTime(context: android.content.Context, initial: Int?, onPick: (Int) -> Unit) {
    val m = initial ?: (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) * 60 + 60)
    android.app.TimePickerDialog(context, { _, h, min -> onPick(h * 60 + min) }, (m / 60) % 24, m % 60, true).show()
}

fun formatTime(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)

@Composable
fun TasksScreen(showHeader: Boolean = true) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val tasks by Graph.tasks.tasks.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var priority by rememberSaveable { mutableStateOf(TaskPriority.NORMAL) }
    var time by rememberSaveable { mutableStateOf<Int?>(null) }
    var daily by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf(TaskFilter.PENDING) }
    var editing by remember { mutableStateOf<TaskItem?>(null) }

    val shown = tasks
        .filter {
            when (filter) {
                TaskFilter.PENDING -> !it.done
                TaskFilter.DONE -> it.done
                TaskFilter.ALL -> true
            }
        }
        .sortedWith(compareBy<TaskItem> { it.done }.thenByDescending { it.priority.ordinal }.thenByDescending { it.createdAt })

    fun add() {
        Graph.tasks.add(input, priority, timeMinutes = time, daily = daily)
        input = ""
        time = null
        daily = false
        IslandStateManager.poke()
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (showHeader) {
            item {
                ScreenHeader(
                    "Tarefas",
                    "${tasks.count { !it.done }} pendente(s) • aparecem também na ilha expandida"
                )
            }
        }

        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Nova tarefa…") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { add() })
                    )
                    Spacer(Modifier.width(10.dp))
                    FilledIconButton(onClick = { add() }, enabled = input.isNotBlank()) {
                        Icon(Icons.Rounded.Add, "Adicionar")
                    }
                }
                Spacer(Modifier.height(10.dp))
                PriorityPicker(priority) { priority = it }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = time != null,
                        onClick = { if (time != null) time = null else pickTime(ctx, null) { time = it } },
                        label = { Text(time?.let { "Lembrar às ${formatTime(it)}" } ?: "Horário") }
                    )
                    FilterChip(selected = daily, onClick = { daily = !daily }, label = { Text("Todo dia") })
                }
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TaskFilter.entries.forEach { f ->
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
                }
                if (tasks.any { it.done }) {
                    TextButton(onClick = { Graph.tasks.clearDone() }) { Text("Limpar concluídas") }
                }
            }
        }

        if (shown.isEmpty()) {
            item {
                Text(
                    if (filter == TaskFilter.PENDING) "Nada pendente. Aproveite! ✨" else "Nenhuma tarefa aqui.",
                    modifier = Modifier.padding(8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(shown, key = { it.id }) { task ->
            TaskRow(
                task = task,
                onToggle = { Graph.tasks.toggle(task.id); IslandStateManager.poke() },
                onEdit = { editing = task },
                onDelete = { Graph.tasks.delete(task.id) },
                modifier = Modifier.animateItem()
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    editing?.let { t ->
        EditTaskDialog(
            task = t,
            onDismiss = { editing = null },
            onSave = { Graph.tasks.edit(it); editing = null }
        )
    }
}

@Composable
private fun PriorityPicker(selected: TaskPriority, onSelect: (TaskPriority) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TaskPriority.entries.forEach { p ->
            FilterChip(
                selected = selected == p,
                onClick = { onSelect(p) },
                label = { Text(p.label) },
                leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(priorityColor(p))) }
            )
        }
    }
}

@Composable
private fun TaskRow(
    task: TaskItem,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp).animateContentSize(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = task.done, onCheckedChange = { onToggle() })
            Box(Modifier.size(8.dp).clip(CircleShape).background(priorityColor(task.priority)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                    color = if (task.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                val meta = listOfNotNull(
                    task.timeMinutes?.let { "⏰ ${formatTime(it)}" },
                    if (task.daily) "🔁 todo dia" else null,
                    task.notes.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, "Editar") }
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, "Excluir") }
        }
    }
}

@Composable
private fun EditTaskDialog(task: TaskItem, onDismiss: () -> Unit, onSave: (TaskItem) -> Unit) {
    var title by remember { mutableStateOf(task.title) }
    var notes by remember { mutableStateOf(task.notes) }
    var priority by remember { mutableStateOf(task.priority) }
    var time by remember { mutableStateOf(task.timeMinutes) }
    var daily by remember { mutableStateOf(task.daily) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar tarefa") },
        text = {
            Column {
                OutlinedTextField(title, { title = it }, label = { Text("Título") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(notes, { notes = it }, label = { Text("Anotações") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                PriorityPicker(priority) { priority = it }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = time != null,
                        onClick = { if (time != null) time = null else pickTime(ctx, null) { time = it } },
                        label = { Text(time?.let { "Às ${formatTime(it)}" } ?: "Horário") }
                    )
                    FilterChip(selected = daily, onClick = { daily = !daily }, label = { Text("Todo dia") })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = { onSave(task.copy(title = title.trim(), notes = notes.trim(), priority = priority, timeMinutes = time, daily = daily)) }
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
