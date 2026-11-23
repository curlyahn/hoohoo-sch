package com.yunhu.schedule.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

/** 노션 일정표(MY PERSONAL OS)의 데이터베이스 ID 기본값 */
object NotionDefaults {
    const val COURSES = "41e9c5b5924480dd8205fffab969357d"      // 🎓 UNIVERSITY › 📚 COURSES
    const val ASSIGNMENTS = "4209c5b5924481c888bbee1aef8ddedc"  // 🎓 UNIVERSITY › 과제·시험
    const val HOME = "41e9c5b592448061b011f603e5b7807a"         // MY Personal OS › HOME
    const val TASKS = "4219c5b5924480e19341fc9f23a7b84c"        // 📋 TASK MANAGEMENT › TASK DATABASE
    const val PROJECTS = "4219c5b59244806c8b2cf3668ad777a3"     // 🚀 PROJECTS › PROJECTS DATABASE
}

data class Settings(
    val token: String = "",
    val coursesDb: String = NotionDefaults.COURSES,
    val assignmentsDb: String = NotionDefaults.ASSIGNMENTS,
    val homeDb: String = NotionDefaults.HOME,
    val tasksDb: String = NotionDefaults.TASKS,
    val projectsDb: String = NotionDefaults.PROJECTS,
    val demo: Boolean = false,
)

class Prefs(private val context: Context) {
    private object K {
        val TOKEN = stringPreferencesKey("notion_token")
        val COURSES = stringPreferencesKey("courses_db")
        val ASSIGNMENTS = stringPreferencesKey("assignments_db")
        val HOME = stringPreferencesKey("home_db")
        val TASKS = stringPreferencesKey("tasks_db")
        val PROJECTS = stringPreferencesKey("projects_db")
        val DEMO = booleanPreferencesKey("demo")
    }

    private fun read(p: Preferences) = Settings(
        token = p[K.TOKEN] ?: "",
        coursesDb = p[K.COURSES]?.takeIf { it.isNotBlank() } ?: NotionDefaults.COURSES,
        assignmentsDb = p[K.ASSIGNMENTS]?.takeIf { it.isNotBlank() } ?: NotionDefaults.ASSIGNMENTS,
        homeDb = p[K.HOME]?.takeIf { it.isNotBlank() } ?: NotionDefaults.HOME,
        tasksDb = p[K.TASKS]?.takeIf { it.isNotBlank() } ?: NotionDefaults.TASKS,
        projectsDb = p[K.PROJECTS]?.takeIf { it.isNotBlank() } ?: NotionDefaults.PROJECTS,
        demo = p[K.DEMO] ?: false,
    )

    val settings: Flow<Settings> = context.dataStore.data.map { read(it) }

    suspend fun current(): Settings = settings.first()

    suspend fun saveNotion(
        token: String,
        courses: String,
        assignments: String,
        home: String,
        tasks: String = NotionDefaults.TASKS,
        projects: String = NotionDefaults.PROJECTS,
    ) {
        context.dataStore.edit { p ->
            p[K.TOKEN] = token.trim()
            p[K.COURSES] = normalizeNotionId(courses)
            p[K.ASSIGNMENTS] = normalizeNotionId(assignments)
            p[K.HOME] = normalizeNotionId(home)
            p[K.TASKS] = normalizeNotionId(tasks)
            p[K.PROJECTS] = normalizeNotionId(projects)
        }
    }

    suspend fun setDemo(on: Boolean) {
        context.dataStore.edit { it[K.DEMO] = on }
    }
}

/** 노션 URL이나 대시가 섞인 ID에서 32자리 ID만 뽑는다 */
fun normalizeNotionId(raw: String): String {
    val s = raw.trim()
    // ?v=보기ID 같은 뒷부분은 버리고, 마지막 경로 조각의 끝 32자리를 쓴다
    val last = s.substringBefore("?").substringBefore("#").trimEnd('/')
        .substringAfterLast('/').replace("-", "")
    val id = Regex("""[0-9a-fA-F]{32}$""").find(last)?.value
    return id?.lowercase() ?: s
}
