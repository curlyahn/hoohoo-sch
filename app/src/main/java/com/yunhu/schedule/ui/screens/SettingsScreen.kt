package com.yunhu.schedule.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.yunhu.schedule.data.NotionDefaults
import com.yunhu.schedule.data.Repository
import com.yunhu.schedule.data.Settings
import com.yunhu.schedule.ui.components.Card
import com.yunhu.schedule.ui.components.SectionTitle
import com.yunhu.schedule.ui.syncedLabel
import com.yunhu.schedule.ui.theme.Yh
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    repo: Repository,
    settings: Settings,
    syncedAt: Long?,
    onBack: () -> Unit,
    onAbout: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(settings.token) }
    var courses by remember { mutableStateOf(settings.coursesDb) }
    var assignments by remember { mutableStateOf(settings.assignmentsDb) }
    var home by remember { mutableStateOf(settings.homeDb) }
    var tasks by remember { mutableStateOf(settings.tasksDb) }
    var projects by remember { mutableStateOf(settings.projectsDb) }
    var showToken by remember { mutableStateOf(false) }
    var showIds by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    // 저장소 값이 늦게 도착하면 입력칸 채우기
    LaunchedEffect(settings.token) { if (token.isBlank()) token = settings.token }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "뒤로", tint = Yh.Text) }
            Text("설정", style = MaterialTheme.typography.headlineSmall, color = Yh.Text)
        }

        SectionTitle("노션 연결")
        Card {
            Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("통합 토큰 (ntn_… / secret_…)") },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, "토큰 보기")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    if (showIds) "데이터베이스 ID 접기" else "데이터베이스 ID 바꾸기 (보통은 그대로 두세요)",
                    Modifier.clickable { showIds = !showIds }.padding(vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Yh.Sky,
                )
                if (showIds) {
                    IdField("📚 COURSES", courses) { courses = it }
                    IdField("과제·시험", assignments) { assignments = it }
                    IdField("HOME", home) { home = it }
                    IdField("📋 TASK DATABASE", tasks) { tasks = it }
                    IdField("🚀 PROJECTS", projects) { projects = it }
                    TextButton(onClick = {
                        courses = NotionDefaults.COURSES
                        assignments = NotionDefaults.ASSIGNMENTS
                        home = NotionDefaults.HOME
                        tasks = NotionDefaults.TASKS
                        projects = NotionDefaults.PROJECTS
                    }) { Text("기본값으로") }
                }
                Button(
                    onClick = {
                        busy = true
                        status = null
                        scope.launch {
                            repo.prefs.saveNotion(token, courses, assignments, home, tasks, projects)
                            if (settings.demo) repo.prefs.setDemo(false)
                            val err = repo.sync()
                            status = err ?: "연결됐어요. 일정표를 불러왔어요."
                            busy = false
                        }
                    },
                    enabled = !busy && token.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (busy) "불러오는 중…" else "저장하고 불러오기") }
                Text(
                    status ?: syncedLabel(syncedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status != null && !status!!.startsWith("연결됐")) Yh.Coral else Yh.Muted,
                )
            }
        }

        SectionTitle("미리 보기")
        Card {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("예시 데이터로 보기", style = MaterialTheme.typography.titleMedium, color = Yh.Text)
                    Text(
                        "개강 전에 화면을 확인하는 용도예요. 켜 둔 동안 노션에는 아무것도 저장되지 않아요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Yh.Muted,
                    )
                }
                Switch(checked = settings.demo, onCheckedChange = { on -> scope.launch { repo.prefs.setDemo(on) } })
            }
        }

        SectionTitle("노션 통합 만드는 법")
        Card {
            Text(
                "1. PC에서 notion.so/profile/integrations 열기 → 새 통합 만들기 (내부 통합)\n" +
                    "2. 기능에서 '콘텐츠 읽기 · 업데이트 · 입력' 켜기 → 저장\n" +
                    "3. 나온 토큰(ntn_…)을 복사해 위 칸에 붙여넣기\n" +
                    "4. 노션에서 🎓 UNIVERSITY 페이지와 MY Personal OS 페이지를 각각 열고\n" +
                    "   오른쪽 위 ··· → 연결 → 방금 만든 통합 추가\n" +
                    "5. '저장하고 불러오기'",
                Modifier.padding(vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = Yh.Muted,
            )
        }

        SectionTitle("앱")
        Card {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onAbout).padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("도움말 · 만든 이", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = Yh.Text)
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Yh.Faint)
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun IdField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        supportingText = { Text("ID나 노션 링크를 붙여넣어도 돼요") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}
