@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.curlyahn.personalos.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.curlyahn.personalos.data.DateUtil
import com.curlyahn.personalos.data.DbDef
import com.curlyahn.personalos.data.END
import com.curlyahn.personalos.data.FType
import com.curlyahn.personalos.data.Field
import com.curlyahn.personalos.data.Record
import com.curlyahn.personalos.data.Repository
import com.curlyahn.personalos.data.Schema
import com.curlyahn.personalos.data.SyncState
import com.curlyahn.personalos.data.SyncStatus
import com.curlyahn.personalos.data.decodeList
import com.curlyahn.personalos.data.encodeList
import com.curlyahn.personalos.data.money
import com.curlyahn.personalos.data.of
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.util.Date
import java.util.Locale

// ───────── 편집 화면 (모든 데이터베이스 공통) ─────────
@Composable
fun EditScreen(repo: Repository, records: List<Record>, def: DbDef, record: Record, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val values = remember(record.id) { mutableStateMapOf<String, String>().apply { putAll(record.values) } }
    val existing = remember(record.id) { repo.exists(record.id) }
    var confirmDelete by remember { mutableStateOf(false) }

    PageScaffold(
        title = (if (existing) "" else "새 ") + def.emoji + " " + def.label,
        onBack = onClose,
        actions = {
            if (record.url.isNotBlank()) {
                IconButton(onClick = { openUrl(ctx, record.url) }) { Icon(Icons.Filled.Share, "Notion에서 열기") }
            }
            if (existing) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "삭제") }
            }
            TextButton(onClick = {
                val nv = values.toMap()
                if (existing || nv != record.values) repo.save(record.copy(values = nv))
                onClose()
            }) { Text("저장", fontWeight = FontWeight.Bold) }
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            for (f in def.fields) {
                if (f.readOnly) {
                    if (f.type == FType.RELATION && f.relationTo != null) {
                        val target = Schema.byKey(f.relationTo)
                        val titles = decodeList(values[f.name]).mapNotNull { id ->
                            records.firstOrNull { it.id == id }?.get(target.titleField)
                        }
                        if (titles.isNotEmpty()) {
                            Column {
                                FieldLabel(f.name)
                                Text(titles.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    continue
                }
                FieldEditor(f, def, values, records)
            }
            if (existing && record.state != SyncState.SYNCED) {
                Text("⏳ Notion 전송 대기 중", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall)
            }
            if (record.lastEdited.isNotBlank()) {
                Text(
                    "Notion 마지막 수정: " + DateUtil.display(record.lastEdited),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("삭제할까요?") },
            text = { Text("Notion에서도 휴지통으로 이동합니다. (Notion 휴지통에서 복구 가능)") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    repo.delete(record)
                    Toast.makeText(ctx, "삭제했습니다", Toast.LENGTH_SHORT).show()
                    onClose()
                }) { Text("삭제", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } },
        )
    }
}

@Composable
private fun FieldEditor(f: Field, def: DbDef, values: SnapshotStateMap<String, String>, records: List<Record>) {
    val value = values[f.name] ?: ""
    val set: (String) -> Unit = { values[f.name] = it }
    when (f.type) {
        FType.TITLE -> OutlinedTextField(
            value = value, onValueChange = set,
            label = { Text(f.name) },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium,
            modifier = Modifier.fillMaxWidth(),
        )
        FType.TEXT -> OutlinedTextField(
            value = value, onValueChange = set,
            label = { Text(f.name) },
            placeholder = { if (f.hint.isNotBlank()) Text(f.hint) },
            modifier = Modifier.fillMaxWidth(),
        )
        FType.URL -> OutlinedTextField(
            value = value, onValueChange = set,
            label = { Text(f.name) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        FType.NUMBER -> OutlinedTextField(
            value = value, onValueChange = { s -> set(s.filter { it.isDigit() || it == '.' || it == '-' }) },
            label = { Text(f.name) },
            placeholder = { if (f.hint.isNotBlank()) Text(f.hint) },
            supportingText = {
                val n = value.toDoubleOrNull()
                if (f.name == "AMOUNT" && n != null) Text(money(n))
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        FType.SELECT -> ChoiceField(
            label = f.name,
            options = (f.options + value).filter { it.isNotBlank() }.distinct(),
            selected = listOf(value).filter { it.isNotBlank() },
            multi = false,
        ) { set(it.firstOrNull() ?: "") }
        FType.MULTI -> {
            val seen = records.filter { it.db == def.key }.flatMap { decodeList(it.get(f.name)) }
            ChoiceField(
                label = f.name,
                options = (f.options + seen + decodeList(value)).distinct(),
                selected = decodeList(value),
                multi = true,
                allowNew = f.options.isEmpty(),
            ) { set(encodeList(it)) }
        }
        FType.DATE -> DateField(f.name, value) {
            values[f.name] = it
            values.remove(f.name + END)
        }
        FType.CHECKBOX -> Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = value == "true", onCheckedChange = { set(it.toString()) })
            Text(f.name)
        }
        FType.RELATION -> {
            val target = Schema.byKey(f.relationTo ?: return)
            val choices = records.of(target).map { it.id to it.get(target.titleField).ifBlank { "(제목 없음)" } }
            val selected = decodeList(value)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FieldLabel(f.name)
                if (choices.isEmpty()) EmptyHint("먼저 ${target.label}을(를) 추가하세요")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    choices.forEach { (id, title) ->
                        val on = id in selected
                        FilterChip(
                            selected = on,
                            onClick = { set(encodeList(if (on) selected - id else selected + id)) },
                            label = { Text(title) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceField(
    label: String,
    options: List<String>,
    selected: List<String>,
    multi: Boolean,
    allowNew: Boolean = false,
    onChange: (List<String>) -> Unit,
) {
    var newTag by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldLabel(label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { o ->
                val on = o in selected
                FilterChip(
                    selected = on,
                    onClick = {
                        onChange(
                            if (multi) (if (on) selected - o else selected + o)
                            else (if (on) emptyList() else listOf(o)),
                        )
                    },
                    label = { Text(o) },
                )
            }
        }
        if (allowNew) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newTag, onValueChange = { newTag = it },
                    placeholder = { Text("새 항목 입력") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    val t = newTag.trim()
                    if (t.isNotEmpty() && t !in selected) onChange(selected + t)
                    newTag = ""
                }) { Icon(Icons.Filled.Add, "추가") }
            }
        }
    }
}

@Composable
private fun DateField(label: String, value: String, onChange: (String) -> Unit) {
    val ctx = LocalContext.current
    val date = DateUtil.parseDate(value)
    val time = DateUtil.parseTime(value)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldLabel(label)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val base = date ?: DateUtil.today()
                DatePickerDialog(
                    ctx,
                    { _, y, m, d -> onChange(DateUtil.compose(LocalDate.of(y, m + 1, d), time)) },
                    base.year, base.monthValue - 1, base.dayOfMonth,
                ).show()
            }) { Text(date?.let { DateUtil.fmtDate(it) } ?: "날짜 선택") }
            if (date != null) {
                OutlinedButton(onClick = {
                    TimePickerDialog(
                        ctx,
                        { _, h, mi -> onChange(DateUtil.compose(date, LocalTime.of(h, mi))) },
                        time?.hour ?: 9, time?.minute ?: 0, true,
                    ).show()
                }) { Text(time?.let { DateUtil.fmtTime(it) } ?: "+ 시간") }
                IconButton(onClick = { onChange(if (time != null) DateUtil.compose(date, null) else "") }) {
                    Icon(Icons.Filled.Clear, if (time != null) "시간 지우기" else "날짜 지우기")
                }
            }
        }
    }
}

// ───────── 데이터베이스 목록 (공통) ─────────
@Composable
fun GenericListScreen(repo: Repository, records: List<Record>, status: SyncStatus, def: DbDef, nav: Nav) {
    var group by rememberSaveable(def.key) { mutableStateOf("전체") }
    var query by rememberSaveable(def.key) { mutableStateOf("") }
    val groupField = def.groupField
    val groupOptions = if (groupField == null) emptyList() else listOf("전체") + (def.field(groupField)?.options ?: emptyList())
    val list = records.of(def)
        .filter { groupField == null || group == "전체" || it.get(groupField) == group }
        .filter { query.isBlank() || it.get(def.titleField).contains(query, ignoreCase = true) }
        .sortedWith(compareByDescending<Record> { it.state == SyncState.NEW }.thenByDescending { it.lastEdited })

    PageScaffold(
        title = "${def.emoji} ${def.label}",
        onBack = { nav.back() },
        actions = { SyncAction(repo, status) },
        onAdd = { nav.new(def) },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("검색") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (groupOptions.isNotEmpty()) ChipRow(groupOptions, group) { group = it }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (list.isEmpty()) item { EmptyHint("항목이 없어요. + 버튼으로 추가하세요.") }
                items(list, key = { it.id }) { r ->
                    RecordRow(
                        title = r.get(def.titleField).ifBlank { "(제목 없음)" },
                        subtitle = summarize(def, r),
                        pills = listOfNotNull(groupField?.let { r.get(it) }),
                        pending = r.state != SyncState.SYNCED,
                        done = (def.key == "task" && r.get("STATUS") == "DONE") || (def.key == "assign" && r.bool("완료")),
                        onClick = { nav.edit(def, r) },
                    )
                }
            }
        }
    }
}

fun summarize(def: DbDef, r: Record): String = def.summaryFields.mapNotNull { name ->
    val f = def.field(name) ?: return@mapNotNull null
    val v = r.get(name)
    if (v.isBlank() || name == def.groupField) return@mapNotNull null
    when (f.type) {
        FType.DATE -> DateUtil.display(v)
        FType.MULTI -> decodeList(v).joinToString(",")
        FType.NUMBER -> if (name == "AMOUNT") money(v.toDoubleOrNull() ?: 0.0) else v
        FType.CHECKBOX -> if (v == "true") name else null
        FType.RELATION -> null
        else -> v
    }
}.joinToString(" · ")

// ───────── 설정 ─────────
@Composable
fun SettingsScreen(repo: Repository, status: SyncStatus, records: List<Record>, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(repo.token) }
    var show by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<List<String>>(emptyList()) }
    var showIds by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    val pending = records.count { it.state != SyncState.SYNCED }

    PageScaffold(title = "설정", onBack = onBack) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Notion 연결", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "1. notion.so/profile/integrations 에서 ‘새 통합’ 만들기 (Internal, 읽기·업데이트·삽입 권한)\n" +
                    "2. 표시되는 Internal Integration Secret을 아래에 붙여넣기\n" +
                    "3. Notion에서 UNIVERSITY, TASK MANAGEMENT, PROJECTS, STARTUP, KNOWLEDGE, FINANCE 페이지마다 " +
                    "오른쪽 위 ⋯ → 연결(Connections) → 방금 만든 통합 추가\n" +
                    "4. ‘연결 테스트’로 7개 데이터베이스가 모두 ✅인지 확인",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = token, onValueChange = { token = it },
                label = { Text("Internal Integration Secret") },
                singleLine = true,
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) "숨기기" else "보기") } },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    repo.token = token
                    Toast.makeText(ctx, "저장했습니다. 동기화를 시작합니다.", Toast.LENGTH_SHORT).show()
                    scope.launch { repo.sync() }
                }) { Text("저장 후 동기화") }
                OutlinedButton(onClick = {
                    repo.token = token
                    testing = true
                    scope.launch {
                        testResult = repo.testConnection()
                        testing = false
                    }
                }) { Text("연결 테스트") }
            }
            if (testing) LinearProgressIndicator(Modifier.fillMaxWidth())
            testResult.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }

            HorizontalDivider()
            Text("동기화", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "• Notion → 앱: 앱을 열 때, 새로고침(↻) 버튼, 그리고 백그라운드에서 15분마다 자동\n" +
                    "• 앱 → Notion: 저장하는 즉시 전송 (인터넷이 없으면 연결될 때 자동 전송)\n" +
                    "• 노란 점(●)은 아직 Notion에 올라가지 않은 항목",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val last = if (status.lastSync == 0L) "아직 없음"
            else SimpleDateFormat("M/d HH:mm:ss", Locale.KOREA).format(Date(status.lastSync))
            Text("마지막 동기화: $last  ·  전송 대기 ${pending}개")
            status.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Button(onClick = { scope.launch { repo.sync() } }, enabled = !status.running) {
                Text(if (status.running) "동기화 중…" else "지금 동기화")
            }

            HorizontalDivider()
            TextButton(onClick = { showIds = !showIds }) { Text(if (showIds) "고급 설정 닫기" else "고급: 데이터베이스 ID") }
            if (showIds) {
                Text(
                    "Notion 데이터베이스를 새로 만들거나 복제했다면 여기서 data source ID를 바꾸세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Schema.all.forEach { def ->
                    var v by remember(def.key) { mutableStateOf(repo.dsId(def)) }
                    OutlinedTextField(
                        value = v,
                        onValueChange = { v = it; repo.setDsId(def, it) },
                        label = { Text("${def.emoji} ${def.label}") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedButton(onClick = { confirmReset = true }) { Text("앱 데이터 지우고 Notion에서 다시 받기") }
            }
            Text(
                "앱에 저장된 항목 ${records.size}개",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("다시 받을까요?") },
            text = { Text("아직 Notion에 전송되지 않은 변경(${pending}개)은 사라집니다.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    repo.resetLocal()
                    scope.launch { repo.sync() }
                }) { Text("다시 받기") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("취소") } },
        )
    }
}
