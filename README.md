# AiQuotaWidget (4×1 Android Home Screen Widget)

뮤즈(Muse), 제미나이(Gemini), 안티그래비티(Antigravity), GPT **4개 AI 에이전트의 사용량 쿼터**와 **주간 초기화 정보**를 홈 화면에 **4×1 가로 한 줄 원형 게이지**로 표시하는 안드로이드 Kotlin 위젯 앱입니다.

## 주요 기능
- **4×1 가로형 원형 게이지**: 사용량이 많을수록 원이 시계 방향으로 채워지며, `85%` 이상은 주의 색상(`#F87171`)으로 표시됩니다.
- **주간 초기화 표시**: 각 원 아래에 초기화 일정(`월 09:00 · D-4` 등)을 작게 표시합니다.
- **NAS / JSON 파일 직접 수집**:
  - Tailscale 등 내부/외부 `http://` · `https://` · `ftp://` JSON 파일 URL을 입력해 직접 읽어옵니다.
  - FTP 예시: `ftp://100.x.x.x:21/경로/quota.json` (아래 ID·비밀번호 칸에 읽기 전용 계정 입력)
  - 선택형 인증 지원: **ID + 비밀번호** 입력 시 HTTP는 `Basic Auth`, FTP는 URL 인증으로 전송하며, **비밀번호/토큰**만 입력 시 HTTP `Bearer` 토큰으로 전송합니다.
  - *권장: NAS 관리자 계정 대신 **읽기 전용(Read-Only) 계정/토큰**을 사용하세요.*
- **로컬 Broadcast 수신 지원**: `com.example.aiquotawidget.ACTION_UPDATE_QUOTA` 인텐트로 Tasker / MacroDroid / Termux 등에서 값을 바로 밀어 넣을 수 있습니다.
- **샘플 조절 UI**: 위젯을 탭하면 열리는 화면에서 슬라이더로 값을 직접 움직여 즉시 위젯에 반영할 수 있습니다.

## 지원 JSON 형식
```json
{
  "services": [
    { "name": "Muse", "reset_at": "2026-12-24T09:24:00+09:00", "used_percent": 67 },
    { "name": "Gemini", "reset_at": "2026-12-29T15:13:00+09:00", "used_percent": 0 },
    { "name": "Antigravity", "reset_at": "2026-12-27T13:29:06+09:00", "used_percent": 11 },
    { "name": "GPT", "reset_at": "2027-01-11T20:12:00+09:00", "used_percent": 6 }
  ],
  "updated_at": "2026-12-22T15:17:37+09:00"
}
```
*(기존 `agents` 배열 형식 및 키-값 형식도 호환 지원합니다.)*

## 빌드 및 설치 방법
1. 이 저장소를 클론합니다.
   ```bash
   git clone https://github.com/9khj9/AiQuotaWidget.git
   ```
2. **Android Studio** → **Open** → `AiQuotaWidget` 폴더 선택
3. **Gradle Sync** 완료 대기
4. 안드로이드 기기 연결(USB 디버깅 ON) 또는 에뮬레이터 선택 후 **Run (▶)**
5. 홈 화면 빈 공간 길게 누르기 → **위젯** → **AI 사용량 (4개)** 추가

## 보안 참고
- Tailscale 내부 `http://100.x.x.x:...` 주소를 허용하기 위해 `app/src/main/res/xml/network_security_config.xml`에 `cleartextTrafficPermitted="true"`가 설정되어 있습니다. HTTPS(`https://`)로 전환하면 `false`로 변경하세요.
