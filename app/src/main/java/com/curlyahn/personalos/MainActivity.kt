package com.curlyahn.personalos

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.curlyahn.personalos.ui.AppRoot
import com.curlyahn.personalos.ui.PersonalOsTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val repo = (application as App).repo
        setContent {
            PersonalOsTheme { AppRoot(repo) }
        }
    }

    override fun onStart() {
        super.onStart()
        // 앱을 열 때마다 Notion에서 최신 내용 가져오기
        val repo = (application as App).repo
        if (repo.token.isNotBlank()) lifecycleScope.launch { repo.sync() }
    }
}
