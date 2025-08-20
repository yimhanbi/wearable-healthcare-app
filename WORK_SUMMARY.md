### 작업 요약 (최근 세션)

- **화면 흐름 정리**
  - `MainActivity -> LoadingActivity -> LoginActivity -> RegisterActivity -> BeforeHomeActivity`
  - `RegisterActivity` 뒤로가기: `onBackPressedDispatcher`로 `LoginActivity` 복귀
  - `LoginActivity`의 회원가입 버튼: 화면 이동 대신 Toast("기능 구현 중입니다") 표시

- **UI/레이아웃 변경**
  - `activity_login.xml`
    - Hexar 로고 단독 배치, 좌측 정렬/간격 조정
    - 버튼 라운드 적용: `@drawable/btn_blue_rounded` 사용 (단색 배경→라운드 배경)
  - `activity_register.xml`
    - Hexar 로고 단독 배치 및 상/하 여백 조정
    - 자동로그인 체크박스 추가 및 커스텀 드로어블 연결
    - 하단 링크(회원가입/아이디 찾기/비밀번호 찾기) 추가 및 간격 조정
    - 라벨-입력 필드 간격 6dp로 통일, 기타 세부 여백 조정
  - `activity_before_home.xml`
    - 상단 헤더 `LinearLayout` 제거 → Hexar 로고 단독 `ImageView`로 변경
    - 로고 좌측 정렬 및 `card_user_info` 상단 간격 축소(16dp)
    - 사용자 정보(TextView) 간 여백 최적화(8dp/4dp/12dp/4dp)

- **체크박스 드로어블/테마**
  - `app/src/main/res/drawable/cb_light_gray_checked.xml`
    - 상태별 모양 정의(체크: 배경 `light_gray`, 체크 해제: 테두리 `light_gray`)
    - 모양: 사각형(`rectangle` + `corners radius=0~5dp`), 크기 20dp
  - `themes.xml`
    - `colorSecondary`를 `@color/hexar_blue`로 교체(민트색 포인트 제거)

- **네비게이션/컨트롤러**
  - `LoginController`: Intent 직접 사용, 예외 처리 및 상세 로그 추가
  - `RegisterController`: 뒤로가기/로그인 시 안전한 이동 처리
  - `RegisterActivity`: 삭제된 `btn_back` 참조 제거, 현대식 뒤로가기 처리 유지

- **버그/빌드 오류 수정**
  - 잘못 생성된 `activityalic_login.xml` 삭제
  - 버튼 `cornerRadius`의 px→dp 수정, 단색 배경→라운드 드로어블로 교체
  - 잘못된 색상 참조(`@color/text_dark_gray`) 교체
  - 드로어블 `shape="square"`로 인한 AAPT 오류 → `rectangle`로 수정
  - `Unresolved reference 'btn_back'` → 코드에서 참조 제거

- **커밋 이력(주요)**
  - `e9a2bcb` xml UI 수정 및 오류 개선
  - `29b4fa6` feat: register.xml UI 수정 및
  - `f1cd2fc` feat: Register UI 및 체크박스 드로어블/테마 조정
  - `7b03bd4` chore: 홈/로그인 UI 여백 및 레이아웃 조정 (로고 단독화, 사용자 정보 간격)

- **테스트 메모**
  - Gradle 빌드 성공 확인(`:app:assembleDebug`)
  - 체크박스/라운드 버튼/여백 조정 반영 상태 UI에서 확인

### 주요 수정 파일 경로
- `app/src/main/res/layout/activity_login.xml`
- `app/src/main/res/layout/activity_register.xml`
- `app/src/main/res/layout/activity_before_home.xml`
- `app/src/main/res/drawable/cb_light_gray_checked.xml`
- `app/src/main/res/values/themes.xml`
- `app/src/main/java/com/example/hexarworkdemo/view/Register/RegisterActivity.kt`
- `app/src/main/java/com/example/hexarworkdemo/controller/{Login,Register}/*.kt`






