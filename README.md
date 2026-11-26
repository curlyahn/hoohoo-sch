# Personal OS (Android)

Notion **MY PERSONAL OS**의 데이터베이스 7개를 휴대폰에서 보고, 추가하고, 고치고, 지울 수 있는 안드로이드 앱입니다. 앱과 Notion은 양방향으로 동기화됩니다.

| 화면 | Notion 데이터베이스 | 주요 기능 |
|---|---|---|
| 오늘 | 전체 | 오늘 수업, 오늘까지 할 일, 2주 안 과제·시험(D-day), 진행 중 프로젝트, 이번 달 지출, 빠른 추가 |
| 할 일 | TASK DATABASE | 오늘 / 이번 주 / INBOX / 진행 중 / 전체 / 완료 필터, 체크로 완료 처리 |
| 학교 | COURSES, 과제·시험 | 요일별 시간표, 과제·시험 마감 관리, 과목 관리 |
| 가계부 | TRANSANCTION DATABASE | 월별 수입·지출·잔액, 카테고리별 그래프, Need/Want/Investment, 충동구매 합계 |
| 더보기 | PROJECTS, STARTUP IDEA, KNOWLEDGE (+ 전체 DB 목록) | 검색, 상태별 보기, 편집 |

그 밖에 오전 7시 이후 하루 한 번, 오늘 마감인 할 일과 오늘·내일 마감인 과제·시험을 알림으로 보내 줍니다.

## 1. APK 빌드하기 (GitHub Actions)

1. 이 폴더의 내용 전체를 GitHub 저장소(예: `curlyahn/hoohoo-sch`)에 올립니다. 숨김 폴더 `.github`도 꼭 포함해야 합니다.
2. 저장소의 **Actions** 탭에서 *Build APK* 작업이 끝날 때까지 기다립니다(약 5~8분).
3. 끝난 작업을 열고 **Artifacts → PersonalOS-apk**를 내려받아 압축을 풉니다.
4. 폰에서 `app-debug.apk`를 열어 설치합니다. 처음이라면 "출처를 알 수 없는 앱 설치"를 허용해야 합니다.

서명키(`app/debug.keystore`)가 고정되어 있어서, 새로 빌드한 APK를 기존 앱 위에 그대로 덮어 설치할 수 있습니다.

## 2. Notion 연결 (처음 한 번)

1. https://www.notion.so/profile/integrations 에서 **새 통합**을 만듭니다. 유형은 Internal, 권한은 콘텐츠 읽기·업데이트·삽입입니다.
2. **Internal Integration Secret**을 복사해 앱의 **설정**에 붙여 넣습니다.
3. Notion에서 아래 6개 페이지마다 오른쪽 위 `⋯` → **연결(Connections)** → 방금 만든 통합을 추가합니다.
   - UNIVERSITY (COURSES, 과제·시험)
   - TASK MANAGEMENT
   - PROJECTS
   - STARTUP
   - KNOWLEDGE
   - FINANCE
4. 앱의 **연결 테스트**에서 7개 항목이 모두 ✅로 나오면 준비가 끝난 것입니다.

## 3. 동기화 방식

- **Notion → 앱**: 앱을 열 때, ↻ 버튼을 누를 때, 그리고 백그라운드에서 15분마다(안드로이드가 허용하는 최소 주기) 가져옵니다.
- **앱 → Notion**: 저장하면 약 2초 뒤 Notion에 올라갑니다. 인터넷이 없으면 연결되는 대로 자동으로 올라갑니다.
- 노란 점(●)은 아직 Notion에 올라가지 않은 항목입니다.
- 양쪽에서 같은 항목을 고친 경우, 아직 전송되지 않은 앱의 수정이 우선합니다. 그 밖에는 Notion의 내용을 기준으로 맞춥니다.
- 앱에서 삭제하면 Notion에서는 휴지통으로 이동합니다(복구 가능).

## 4. 알아둘 점

- 앱은 데이터베이스의 **속성**(상태, 날짜, 금액 등)을 다룹니다. 페이지 본문(템플릿 내용, 메모 블록)은 편집 화면의 공유 버튼을 누르면 Notion에서 열립니다.
- Notion에서 **속성 이름이나 선택지 이름을 바꾸면** `app/src/main/java/.../data/Schema.kt`도 똑같이 바꿔야 합니다. 선택지를 새로 추가하는 정도는 앱에서도 그대로 표시됩니다.
- TASK의 상태값 `NOT STATED`는 Notion에 적힌 그대로 사용합니다.
- LIFE 아래의 HABITS, HEALTH&FITNESS 등과 STUDY LOG는 아직 데이터베이스가 아닌 일반 페이지라서 앱에 포함하지 않았습니다. 데이터베이스로 만들면 `Schema.kt`에 추가할 수 있습니다.

## 구조

```
data/Schema.kt      Notion DB 7개의 속성 정의 (이름·종류·선택지·data source ID)
data/NotionApi.kt   Notion REST API (2025-09-03) + JSON 변환
data/Repository.kt  로컬 저장 + 양방향 동기화
sync/Sync.kt        WorkManager 주기 동기화, 마감 알림
ui/                 Jetpack Compose 화면
```
