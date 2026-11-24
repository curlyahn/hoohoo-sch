package com.yunhu.schedule.ui.screens

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.yunhu.schedule.ui.components.Card
import com.yunhu.schedule.ui.components.SectionTitle
import com.yunhu.schedule.ui.theme.Yh

private const val AUTHOR = "curlyahn"
private const val REPO_URL = "https://github.com/curlyahn/hoohoo-sch"

private val help = listOf(
    "오늘" to "오늘 요일의 수업(시간 순), 오늘 할 일, 7일 안에 마감되는 과제·시험을 한 화면에 보여줘요. " +
        "지금 듣는 수업에는 '수업 중', 다음 수업에는 '다음' 표시가 붙어요.",
    "시간표" to "노션 📚 COURSES에서 상태가 '수강 완료'나 '휴학/미수강'이 아닌 과목을 주간 시간표로 그려요. " +
        "수업요일과 시작 시간(예: 09:00)이 있어야 칸에 들어가고, 없으면 아래 '시간 미정'에 모여요. " +
        "종료 시간이 없으면 75분 수업으로 그려요. 과목을 누르면 자세한 정보가 나와요.",
    "과제 · 시험" to "노션 과제·시험을 마감 지남 / 다가오는 마감 / 마감일 없음 / 완료로 나눠 보여줘요. " +
        "동그라미를 누르면 노션의 '완료'도 함께 체크돼요. 줄을 누르면 노션에서 열려요. " +
        "아래 입력창에서 종류·마감·과목 칩을 고르고 적으면 노션 과제·시험에 바로 기록돼요.",
    "할 일" to "노션 📋 TASK DATABASE예요. 아래 입력창에 적으면 바로 노션에 기록돼요. 마감 칩으로 오늘·내일·일주일 뒤·원하는 날짜를 고르고, " +
        "날짜 없이 적으면 수집함(INBOX)에 들어가요. 상태 칩을 누르면 상태를 바꿀 수 있어요. 위의 '프로젝트'를 누르면 🚀 PROJECTS가 나와요.",
    "동기화" to "노션이 원본이에요. 앱을 열 때와 화면을 아래로 당길 때, 그리고 3시간마다 노션에서 새로 받아요. " +
        "받은 내용은 휴대폰에 저장돼서 인터넷이 없어도 볼 수 있어요.",
    "노션에서 이름을 바꿀 때" to "앱은 노션 속성 이름(과목명, 수업요일, 시작 시간, 종료 시간, 강의실, 과목, 종류, 마감일, 완료, TASK, STATUS, DUE DATE 등)으로 내용을 찾아요. " +
        "노션에서 속성 이름을 바꾸면 그 칸이 비어 보이니, 이름은 그대로 두세요.",
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val uri = LocalUriHandler.current
    val version = appVersion(LocalContext.current)
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "뒤로", tint = Yh.Text) }
            Text("도움말 · 만든 이", style = MaterialTheme.typography.headlineSmall, color = Yh.Text)
        }

        SectionTitle("도움말")
        Card {
            help.forEachIndexed { i, (title, body) ->
                if (i > 0) HorizontalDivider(color = Yh.Line)
                HelpRow(title, body)
            }
        }

        SectionTitle("만든 이")
        Card {
            Column(Modifier.padding(vertical = 12.dp)) {
                Text("윤후 일정표", style = MaterialTheme.typography.titleMedium, color = Yh.Text)
                Text("버전 $version", style = MaterialTheme.typography.bodySmall, color = Yh.Muted)
                Spacer(Modifier.height(8.dp))
                Text("만든 이  $AUTHOR", style = MaterialTheme.typography.bodyMedium, color = Yh.Muted)
                Text(
                    REPO_URL,
                    Modifier.clickable { uri.openUri(REPO_URL) }.padding(vertical = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Yh.Sky,
                )
                Text("노션 일정표(MY PERSONAL OS)를 휴대폰에서 보기 좋게 만든 앱이에요.", style = MaterialTheme.typography.bodySmall, color = Yh.Faint)
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun HelpRow(title: String, body: String) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Yh.Text)
        if (open) {
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = Yh.Muted)
        }
    }
}

private fun appVersion(context: Context): String = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    "${info.versionName} (빌드 ${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)})"
}.getOrDefault("?")
