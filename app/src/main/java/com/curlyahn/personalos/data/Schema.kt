package com.curlyahn.personalos.data

import java.time.LocalDate

/** Notion 속성 종류 중 앱에서 다루는 것들 */
enum class FType { TITLE, TEXT, NUMBER, SELECT, MULTI, DATE, CHECKBOX, URL, RELATION }

data class Field(
    val name: String,
    val type: FType,
    val options: List<String> = emptyList(),
    val relationTo: String? = null,
    val readOnly: Boolean = false,
    val hint: String = "",
)

class DbDef(
    val key: String,
    val label: String,
    val emoji: String,
    val defaultDsId: String,
    val fields: List<Field>,
    val groupField: String? = null,
    val summaryFields: List<String> = emptyList(),
    val defaults: () -> Map<String, String> = { emptyMap() },
) {
    val titleField: String get() = fields.first { it.type == FType.TITLE }.name
    fun field(name: String): Field? = fields.firstOrNull { it.name == name }
}

private val PRIORITY = listOf("HIGH", "MEDIUM", "LOW")
private fun todayIso() = LocalDate.now().toString()

/**
 * Notion "MY PERSONAL OS"의 데이터베이스 정의.
 * 속성 이름·선택지는 Notion과 글자 하나까지 똑같아야 동기화됩니다.
 * defaultDsId = Notion data source(collection) ID. 설정 화면에서 바꿀 수 있음.
 */
object Schema {
    val COURSES = DbDef(
        key = "courses", label = "과목", emoji = "📚",
        defaultDsId = "41e9c5b5-9244-80ad-8433-000b6f36e81b",
        fields = listOf(
            Field("과목명", FType.TITLE),
            Field("과목 상태", FType.SELECT, listOf("수강 중", "수강 예정", "수강 완료", "휴학/미수강")),
            Field(
                "학기", FType.SELECT,
                listOf(
                    "1학년 1학기", "1학년 2학기", "2학년 1학기", "2학년 2학기",
                    "3학년 1학기", "3학년 2학기", "4학년 1학기", "4학년 2학기",
                ),
            ),
            Field("수업요일", FType.MULTI, listOf("월", "화", "수", "목", "금", "토", "일")),
            Field("시작 시간", FType.TEXT, hint = "09:00"),
            Field("종료 시간", FType.TEXT, hint = "10:15"),
            Field("강의실", FType.TEXT),
            Field("교수님", FType.TEXT),
            Field("학점", FType.NUMBER),
            Field("수업자료", FType.URL),
            Field("과제·시험", FType.RELATION, relationTo = "assign", readOnly = true),
        ),
        groupField = "과목 상태",
        summaryFields = listOf("수업요일", "시작 시간", "강의실"),
        defaults = { mapOf("과목 상태" to "수강 중") },
    )

    val TASK = DbDef(
        key = "task", label = "할 일", emoji = "✅",
        defaultDsId = "4219c5b5-9244-8078-8b0f-000b9fe54a8a",
        fields = listOf(
            Field("TASK", FType.TITLE),
            Field("STATUS", FType.SELECT, listOf("INBOX", "NOT STATED", "IN PROGRESS", "DONE")),
            Field("PRIORITY", FType.SELECT, PRIORITY),
            Field("AREA", FType.SELECT, listOf("UNIVERSITY", "AI&TECH", "PROJECTS", "STARTUP", "FINANCE", "LIFE")),
            Field("DUE DATE", FType.DATE),
        ),
        groupField = "STATUS",
        summaryFields = listOf("DUE DATE", "AREA", "PRIORITY"),
        defaults = { mapOf("STATUS" to "INBOX", "PRIORITY" to "MEDIUM") },
    )

    val ASSIGN = DbDef(
        key = "assign", label = "과제·시험", emoji = "📝",
        defaultDsId = "4209c5b5-9244-8147-9f1c-000b79453625",
        fields = listOf(
            Field("제목", FType.TITLE),
            Field("종류", FType.SELECT, listOf("과제", "시험", "퀴즈", "발표")),
            Field("과목", FType.RELATION, relationTo = "courses"),
            Field("마감일", FType.DATE),
            Field("완료", FType.CHECKBOX),
            Field("메모", FType.TEXT),
        ),
        groupField = "종류",
        summaryFields = listOf("마감일"),
        defaults = { mapOf("종류" to "과제", "완료" to "false") },
    )

    val PROJECTS = DbDef(
        key = "projects", label = "프로젝트", emoji = "🚀",
        defaultDsId = "4219c5b5-9244-806b-992e-000bdc6a5983",
        fields = listOf(
            Field("PROJECT", FType.TITLE),
            Field("STATUS", FType.SELECT, listOf("IDEA", "PLANNING", "IN PROGRESS", "ON HOLD", "COMPLETE")),
            Field(
                "CATEGORY", FType.SELECT,
                listOf("SOFTWARE", "AI&MACHINE LEARNING", "DATA ANALYSIS", "ENGINEERING", "AUTOMATION", "PERSONAL"),
            ),
            Field("PRIORITY", FType.SELECT, PRIORITY),
            Field("START DATE", FType.DATE),
            Field("TARGET DATE", FType.DATE),
            Field("TECH STACK", FType.MULTI),
        ),
        groupField = "STATUS",
        summaryFields = listOf("CATEGORY", "TARGET DATE"),
        defaults = { mapOf("STATUS" to "IDEA", "START DATE" to todayIso()) },
    )

    val IDEAS = DbDef(
        key = "ideas", label = "창업 아이디어", emoji = "💡",
        defaultDsId = "4219c5b5-9244-80be-ad11-000b4379f7b8",
        fields = listOf(
            Field("IDEA", FType.TITLE),
            Field("STATUS", FType.SELECT, listOf("INBOX", "RESEARCHING", "VALIDATING", "DEVELOPING", "LAUNCHED", "ARCHIVED")),
            Field(
                "CATEGORY", FType.SELECT,
                listOf("AI/SOFTWARE", "PRODUCTIVITY", "EDUCATION", "FINANCE", "E-COMMERCE", "CONTENT", "HARDWARE", "OTHER"),
            ),
            Field("POTENTIAL", FType.SELECT, PRIORITY),
            Field("SCORE", FType.NUMBER),
            Field("NEXT ACTION", FType.TEXT),
            Field("CREATED", FType.DATE),
        ),
        groupField = "STATUS",
        summaryFields = listOf("CATEGORY", "POTENTIAL", "NEXT ACTION"),
        defaults = { mapOf("STATUS" to "INBOX", "CREATED" to todayIso()) },
    )

    val KNOWLEDGE = DbDef(
        key = "knowledge", label = "지식 노트", emoji = "📚",
        defaultDsId = "4219c5b5-9244-80a0-8b3e-000bfbb4c388",
        fields = listOf(
            Field("NAME", FType.TITLE),
            Field("TYPE", FType.SELECT, listOf("Concept", "Insight", "Idea", "Article", "Book note", "Course")),
            Field(
                "CATEGORY", FType.SELECT,
                listOf("Computer science", "AI&Technology", "Mathmetics", "Finance", "Psychology", "Books", "Ideas"),
            ),
            Field("STATUS", FType.SELECT, listOf("Captured", "Processed", "Applied")),
            Field("DATE", FType.DATE),
            Field("SOURCE", FType.URL),
        ),
        groupField = "STATUS",
        summaryFields = listOf("TYPE", "CATEGORY", "DATE"),
        defaults = { mapOf("STATUS" to "Captured", "DATE" to todayIso()) },
    )

    val TX = DbDef(
        key = "tx", label = "가계부", emoji = "💰",
        defaultDsId = "4219c5b5-9244-80a4-ad0c-000b80d55a77",
        fields = listOf(
            Field("TRANSACTION", FType.TITLE),
            Field("TYPE", FType.SELECT, listOf("EXPENSE", "INCOME", "TRANSFER")),
            Field("AMOUNT", FType.NUMBER),
            Field(
                "CATEGORY", FType.SELECT,
                listOf("Food", "Cafe", "Transportation", "Shopping", "Entertainment", "Health", "Finance", "Other"),
            ),
            Field("NATURE", FType.SELECT, listOf("Need", "Want", "Investment")),
            Field("IMPULSE", FType.CHECKBOX),
            Field("SATISFACTION", FType.NUMBER, hint = "1~5"),
            Field("DATE", FType.DATE),
            Field("NOTE", FType.TEXT),
        ),
        groupField = "CATEGORY",
        summaryFields = listOf("DATE", "AMOUNT", "NATURE"),
        defaults = { mapOf("TYPE" to "EXPENSE", "DATE" to todayIso(), "IMPULSE" to "false") },
    )

    /** 순서 중요: 과목을 과제보다 먼저 올려야 새 과목에 연결된 과제가 올바른 ID를 받음 */
    val all = listOf(COURSES, TASK, ASSIGN, PROJECTS, IDEAS, KNOWLEDGE, TX)

    fun byKey(key: String): DbDef = all.first { it.key == key }
}
