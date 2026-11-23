# 윤후 일정표

노션 일정표(🏠 MY PERSONAL OS)를 휴대폰에서 보는 안드로이드 앱입니다.
Kotlin · Jetpack Compose · WorkManager · Notion API로 만들었고, Dot과 같은 미니멀 다크 스타일(하늘색 포인트)입니다.

| 탭 | 내용 | 노션 데이터베이스 |
|---|---|---|
| **오늘** | 오늘 수업(수업 중/다음 표시) · 오늘 할 일 · 7일 안 마감 | 전부 |
| **시간표** | 주간 시간표 격자, 과목 누르면 상세 | 🎓 UNIVERSITY › 📚 COURSES |
| **과제** | 마감 지남 / 다가오는 / 날짜 없음 / 완료, 동그라미로 완료 체크(노션에도 반영) | 🎓 UNIVERSITY › 과제·시험 |
| **할 일** | 할 일(상태·영역 필터, 완료 체크, 상태 변경, 아래 입력창으로 추가) / 프로젝트(상태별 목록) | 📋 TASK MANAGEMENT › TASK DATABASE, 🚀 PROJECTS |
| **메모** | HOME 목록, 아래 입력창으로 빠른 메모·오늘 할 일 추가(노션에 저장) | HOME |

- **오늘** 탭의 할 일에는 TASK DATABASE에서 마감이 오늘이거나 지난 할 일이 함께 나오고, 진행 중 프로젝트도 보입니다.

- 노션이 원본이고, 앱은 받은 내용을 휴대폰에 저장해 오프라인에서도 보여줍니다.
- 앱을 열 때 · 화면을 아래로 당길 때 · 3시간마다 새로 받습니다.
- 개강 전에는 **설정 → 예시 데이터로 보기**로 화면을 미리 볼 수 있습니다 (노션에는 저장 안 됨).

## 1. 빌드 (GitHub Actions)

1. (권장) 저장소 **Settings → Secrets and variables → Actions**에 `DEBUG_KEYSTORE_BASE64`를 Dot 앱과 같은 값으로 넣습니다.
   없으면 빌드마다 임시 키로 서명돼서 업데이트할 때 앱을 지우고 다시 설치해야 합니다.
2. `main`에 푸시하면 **Actions**에서 빌드됩니다. 끝난 실행의 **Artifacts → yunhu-release-apk**를 받아 설치합니다.
   Actions에서 **Run workflow**로 돌리면 **Releases**에도 APK가 올라갑니다 (휴대폰에서 받기 편함).

## 2. 노션 연결 (한 번만)

1. PC에서 <https://www.notion.so/profile/integrations> → **새 통합** (내부 통합, 워크스페이스는 일정표가 있는 곳)
2. 기능: **콘텐츠 읽기 · 콘텐츠 업데이트 · 콘텐츠 입력** 켜기 → 저장 → 토큰(`ntn_…`) 복사
3. 노션에서 **🎓 UNIVERSITY**, **MY Personal OS**, **📋 TASK MANAGEMENT**, **🚀 PROJECTS** 페이지를 각각 열고 오른쪽 위 `···` → **연결** → 방금 만든 통합 추가
   - TASK MANAGEMENT·PROJECTS 연결이 빠져도 일정표는 보이고, 위쪽에 연결하라는 안내만 나옵니다.
4. 앱 **설정**에 토큰 붙여넣기 → **저장하고 불러오기**

데이터베이스 ID는 기본값이 들어 있습니다. 노션에서 데이터베이스를 새로 만들었다면 설정의 "데이터베이스 ID 바꾸기"에 노션 링크를 붙여넣으세요.

## 3. 노션 속성 (이름을 바꾸지 마세요)

앱은 속성 **이름**으로 값을 찾습니다.

- **📚 COURSES**: 과목명(제목), 교수님, 수업요일(월~일 다중 선택), **시작 시간 · 종료 시간**(텍스트, `09:00` 형식), 강의실, 학점, 학기, 과목 상태, 수업자료
  - 시간표에는 과목 상태가 '수강 완료'·'휴학/미수강'이 아닌 과목이 나옵니다.
  - 종료 시간이 비어 있으면 75분 수업으로 그립니다.
- **과제·시험**: 제목, 과목(COURSES 연결), 종류(과제/시험/퀴즈/발표), 마감일, 완료, 메모
- **HOME**: 이름(제목), 분류(Today / This Week / Quick Capture), 날짜, 태그
  - '오늘 할 일' = 날짜가 오늘이거나, 날짜 없이 분류가 Today인 항목

- **📋 TASK DATABASE**: TASK(제목), STATUS(INBOX / NOT STATED / IN PROGRESS / DONE), PRIORITY, AREA, DUE DATE
  - 동그라미를 누르면 DONE ↔ NOT STATED, 상태 칩을 누르면 원하는 상태로 바꿉니다.
- **🚀 PROJECTS DATABASE**: PROJECT(제목), STATUS, CATEGORY, PRIORITY, START DATE, TARGET DATE, TECH STACK

## 다음 단계 (계획)

- 홈 화면 위젯 (다음 수업 · 오늘 마감)
- 수업 10분 전 · 마감 하루 전 알림
- 요일마다 시간이 다른 과목 지원 (필요하면 '수업 시간' 데이터베이스 분리)
