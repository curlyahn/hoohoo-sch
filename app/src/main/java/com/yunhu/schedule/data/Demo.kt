package com.yunhu.schedule.data

import java.time.LocalDate

/** 개강 전 화면 확인용 예시 데이터 (노션에는 저장되지 않음) */
object Demo {
    fun snapshot(today: LocalDate = LocalDate.now()): Snapshot {
        fun d(plus: Long) = today.plusDays(plus).toString()
        fun dt(plus: Long, hhmm: String) = "${today.plusDays(plus)}T$hhmm:00"

        val courses = listOf(
            Course("demo-c1", "미적분학", "김교수", listOf("월", "수"), "09:00", "10:15", "공학관 301", 3.0, "1학년 1학기", "수강 중"),
            Course("demo-c2", "일반물리학", "이교수", listOf("화", "목"), "10:30", "11:45", "자연대 105", 3.0, "1학년 1학기", "수강 중"),
            Course("demo-c3", "프로그래밍기초", "박교수", listOf("월"), "13:00", "15:45", "IT관 PC실", 3.0, "1학년 1학기", "수강 중"),
            Course("demo-c4", "대학영어", "Smith", listOf("수", "금"), "15:00", "16:15", "인문관 202", 2.0, "1학년 1학기", "수강 중"),
            Course("demo-c5", "선형대수", "최교수", listOf("목"), "13:30", "16:15", "공학관 410", 3.0, "1학년 1학기", "수강 중"),
            Course("demo-c6", "신입생 세미나", null, emptyList(), null, null, null, 1.0, "1학년 1학기", "수강 중"),
        )
        val assignments = listOf(
            Assignment("demo-a1", "프로그래밍 과제 1", listOf("demo-c3"), "과제", d(-1)),
            Assignment("demo-a2", "물리 실험 보고서", listOf("demo-c2"), "과제", dt(2, "23:59")),
            Assignment("demo-a3", "영어 에세이 초안", listOf("demo-c4"), "과제", d(5), done = true),
            Assignment("demo-a4", "미적분 퀴즈", listOf("demo-c1"), "퀴즈", dt(6, "09:00")),
            Assignment("demo-a5", "미적분 중간고사", listOf("demo-c1"), "시험", dt(13, "09:00"), memo = "1~5장"),
            Assignment("demo-a6", "팀 프로젝트 주제 정하기", listOf("demo-c3"), "발표", null),
        )
        val home = listOf(
            HomeItem("demo-h1", "수강신청 결과 확인", "Today", d(0)),
            HomeItem("demo-h2", "동아리 첫 모임", "This Week", d(3)),
            HomeItem("demo-h3", "노트북 충전기 챙기기", "Today", null),
            HomeItem("demo-h4", "앱 아이디어: 학식 메뉴 위젯", "Quick Capture", null),
        )
        return Snapshot(courses, assignments, home, System.currentTimeMillis())
    }
}
