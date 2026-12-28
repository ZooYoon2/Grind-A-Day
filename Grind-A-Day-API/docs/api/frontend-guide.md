# 프론트엔드는 백엔드 API를 어떻게 부르는가

이 프로젝트의 프론트엔드는 대부분 AI가 만들었습니다. 그래서 화면 코드를 한 줄씩 이해할 필요는 없습니다.
다만 백엔드 개발자로서 **"내가 만든 API가 브라우저에서 어떻게 소비되는지"**는 알아야 합니다.
이 문서는 그 연결 고리만 설명합니다.

---

## 1. 한 장 요약

```
[브라우저]                                  [Spring Boot]
  JS: fetch('http://localhost:8080/api/items')
      │
      │  HTTP 요청
      │  GET /api/items HTTP/1.1
      │  Host: localhost:8080
      │  Origin: http://localhost:5173      ← 브라우저가 자동으로 붙임 (페이지 출처)
      ▼
                                   @GetMapping("/api/items")
                                   fun items(): List<ItemResponse>
                                         │
                                         │ Kotlin 객체 → Jackson이 JSON 문자열로 변환
                                         ▼
      │  HTTP 응답
      │  HTTP/1.1 200 OK
      │  Content-Type: application/json
      │  Access-Control-Allow-Origin: http://localhost:5173   ← CORS 허락 (없으면 브라우저가 차단)
      │
      │  [{"id":1,"title":"go", ...}, ...]
      ▼
  res.json()  → JS 배열/객체
  → React가 화면에 그림
```

핵심은 **양쪽이 "JSON 모양"이라는 약속(계약)만 공유한다**는 점입니다.
프론트는 Kotlin을 모르고, 백엔드는 React를 모릅니다. 서로 아는 건 URL, HTTP 메서드, JSON 필드 이름뿐입니다.

---

## 2. 실제 코드로 보기

### 프론트엔드 — `Grind-A-Day-Web/src/engine/data.ts`

```ts
// 백엔드는 별도 서버. 주소는 빌드/실행 환경 변수에서 받는다 (.env.development → http://localhost:8080)
const API_BASE = import.meta.env.VITE_API_BASE_URL.replace(/\/+$/, '');

async function api<T>(path: string): Promise<T> {
  const res = await fetch(`${API_BASE}/api/${path}`); // ① HTTP GET 요청 보내기 (절대 주소)
  if (!res.ok) throw new Error(`${path} 로드 실패 (${res.status})`); // ② 상태 코드 확인 (200~299가 아니면 실패)
  return res.json();                                // ③ 응답 본문(JSON 문자열)을 JS 객체로 파싱
}

export async function loadDataset(): Promise<Dataset> {
  const [items, questions, /* ... */] = await Promise.all([   // ④ 8개 요청을 동시에 보냄
    api<Dataset['items']>('items'),
    api<Dataset['questions']>('questions'),
    // ...
  ]);
  return { items, questions, /* ... */ };
}
```

| 번호 | 의미 | 백엔드 개발자가 챙길 점 |
|---|---|---|
| ① | `fetch`는 브라우저 내장 HTTP 클라이언트. 메서드를 안 적으면 `GET`. 주소가 다른 출처라 CORS 검사를 받음 | URL 경로가 컨트롤러 매핑과 같아야 하고, 프론트 출처가 CORS 허용 목록에 있어야 함 |
| ② | `res.ok`는 상태 코드가 2xx인지 확인 | 실패 시 **알맞은 상태 코드**(404, 400, 500)를 돌려줘야 프론트가 구분 가능 |
| ③ | 본문을 JSON으로 해석 | 응답 `Content-Type`이 JSON이어야 하고, 필드 이름이 프론트 타입과 같아야 함 |
| ④ | `Promise.all` = 병렬 요청. 하나라도 실패하면 전체 실패 | 8개 API 중 하나만 없어도 앱이 안 뜸 → 1단계에서 8개를 모두 구현해야 함 |

### 프론트엔드가 기대하는 JSON 모양 — `Grind-A-Day-Web/src/engine/types.ts`

```ts
export interface Item { id: number; item_type: 'vocab'; title: string; note: VocabNote }
```

→ 백엔드 응답은 반드시 `id`, `item_type`, `title`, `note` 필드를 가져야 합니다.
**필드 이름이 `snake_case`인 점에 주의.** Kotlin은 보통 `camelCase`(`itemType`)를 쓰므로
`@JsonProperty("item_type")`을 붙이거나 Jackson 전역 설정(`SNAKE_CASE`)으로 맞춰야 합니다.
이 부분은 1단계 구현 때 자세히 다룹니다.

---

## 3. 데이터를 보낼 때 (PUT, POST)

조회(GET)와 달리, 답안 저장처럼 **서버에 데이터를 보낼 때**는 이렇게 생깁니다. (원리를 보기 위해 줄인 코드입니다. 실제 호출은 `storage.ts` → `outbox.ts` → `data.ts`의 `api()`이고, 전체 모양은 [study-records.md](study-records.md)에 있습니다)

```ts
const res = await fetch(`${API_BASE}/api/attempts`, {
  method: 'POST',                                   // 동작: 새 데이터 생성
  headers: { 'Content-Type': 'application/json' },  // "본문은 JSON이에요"라고 알려줌
  body: JSON.stringify({ questionId: 11, choice: 'D', responseMs: 3200 }), // JS 객체 → JSON 문자열
});
const result = await res.json();                     // { outcome: 'correct', ... }
```

백엔드 쪽 짝:

```kotlin
@PostMapping("/api/attempts")
fun submit(@RequestBody @Valid req: AttemptRequest): AttemptResponse
//         ^^^^^^^^^^^^ JSON 본문 → Kotlin 객체로 변환 (Jackson)
//                       ^^^^^^ 값 검증 (빈 값, 범위 등)
```

---

## 4. 두 서버가 연결되는 방식 (CORS)

프론트와 백엔드는 **완전히 다른 서버**입니다. 개발할 때도, 배포할 때도 마찬가지입니다.

```
Grind-A-Day-Web/ npm run dev      → Vite 서버  http://localhost:5173  (화면 파일만 줌)
Grind-A-Day-API/ ./gradlew bootRun → Spring 서버 http://localhost:8080  (/api 만 있음)

브라우저: 화면은 :5173 에서 받고, 데이터는 :8080 으로 직접 fetch
```

### 출처(origin)와 Same-Origin Policy
- **출처 = 프로토콜 + 호스트 + 포트.** `http://localhost:5173`과 `http://localhost:8080`은 포트가 달라 **다른 출처**입니다.
- 브라우저는 보안상, 페이지가 **다른 출처**로 보낸 요청의 응답을 JS에 넘겨주기 전에 서버의 허락을 확인합니다.
  허락 = 응답 헤더 `Access-Control-Allow-Origin: <페이지 출처>`. 이것이 **CORS**(Cross-Origin Resource Sharing)입니다.
- 서버는 요청을 정상 처리했는데 브라우저가 결과를 버리는 것이라, 서버 로그에는 에러가 없고 **브라우저 콘솔에만** 에러가 뜹니다.

### 사전 요청(preflight)
`POST` + `Content-Type: application/json` 처럼 "단순하지 않은" 요청은 브라우저가 먼저 `OPTIONS` 요청으로 물어봅니다.
```
OPTIONS /api/attempts
Origin: http://localhost:5173
Access-Control-Request-Method: POST
        ↓
200 OK
Access-Control-Allow-Origin: http://localhost:5173
Access-Control-Allow-Methods: GET,POST,PUT,PATCH,DELETE,OPTIONS
Access-Control-Max-Age: 3600        ← 1시간 동안은 다시 묻지 않음
```
허락을 받아야 진짜 `POST`가 나갑니다. Spring은 이 `OPTIONS` 요청을 컨트롤러 없이 CORS 설정만으로 응답합니다.

### 백엔드 설정 — `src/main/kotlin/.../common/CorsConfig.kt`
```kotlin
registry.addMapping("/api/**")
    .allowedOrigins(*props.allowedOrigins.toTypedArray())   // app.cors.allowed-origins
    .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
```
```properties
# application.properties — 개발용 기본값. 배포 시 APP_CORS_ALLOWED_ORIGINS 환경 변수로 덮어씀
app.cors.allowed-origins=http://localhost:5173,http://localhost:4173
```

| 요청 | 결과 |
|---|---|
| `Origin: http://localhost:5173` (허용 목록에 있음) | 200 + `Access-Control-Allow-Origin` 헤더 |
| `Origin: http://evil.example.com` (목록에 없음) | **403** (Spring이 거절) |
| `Origin` 헤더 없음 (curl, 안드로이드 앱, 서버 간 호출) | 200 — **CORS는 브라우저만의 규칙**이라 상관없음 |

> CORS는 "브라우저 사용자 보호" 장치이지 **API 보안(인증)이 아닙니다.** curl로는 누구나 부를 수 있습니다.
> 누가 부를 수 있는지는 4단계 로그인(인증)에서 막습니다.

### 이전 방식(프록시)과 비교
| | 프록시 (이전) | 직접 호출 + CORS (현재) |
|---|---|---|
| 브라우저가 부르는 곳 | `:5173/api/...` (같은 출처) → Vite가 `:8080`으로 전달 | `:8080/api/...` 직접 |
| CORS 설정 | 불필요 | 필요 |
| 배포 | 프론트 서버가 API를 대신 전달해야 함 | 프론트는 정적 파일만, 백엔드는 API만 → **각자 독립 배포** |

### 백엔드 주소를 프론트에 알려 주는 방법 — 환경 변수
- `Grind-A-Day-Web/.env.development` → `npm run dev`일 때 `VITE_API_BASE_URL=http://localhost:8080`
- 배포 빌드: `VITE_API_BASE_URL=https://api.example.com npm run build`. **빌드 시점에 JS에 문자열로 박힙니다.**
- `VITE_`로 시작하는 변수만 브라우저 코드에 노출됩니다. 그러니 비밀 값(DB 비밀번호 등)은 절대 여기에 넣지 않습니다.

---

## 5. API가 잘 되는지 프론트 없이 확인하기

화면을 띄우지 않고도 백엔드만 테스트할 수 있어야 합니다.

```bash
curl -i http://localhost:8080/api/meta
# -i : 상태 코드와 헤더까지 출력
```

- 브라우저 개발자 도구(F12) → **Network 탭**에서 프론트가 보낸 요청/응답을 그대로 볼 수 있습니다.
  상태 코드, 요청 헤더, 응답 본문을 확인하는 습관을 들이면 "프론트 문제인지 백엔드 문제인지"를 바로 가를 수 있습니다.
- IntelliJ의 `.http` 파일이나 Postman도 같은 용도입니다.

---

## 6. 지금 상태와 다음 단계

| 프론트가 호출하는 것 | 백엔드 상태 |
|---|---|
| `GET /api/items` 외 7개 | 코드 있음 (`content/` 패키지) — 학습 정리 전이라 명세 상태는 ⬜ |
| 답안 채점 | 브라우저(`grader.ts`)에서 처리 중 → 2단계에서 서버로 이동 |
| 학습 기록 | `GET /api/study-records`로 받아 메모리에 두고, 바뀔 때마다 저장 요청을 보냄. 못 보낸 요청은 `localStorage`에 적어 두었다가 다시 보냄 (`outbox.ts`) |

> 새 화면이나 API 호출이 AI로 추가될 때마다, 이 문서의 "실제 코드로 보기" 패턴에 맞춰
> **어떤 URL을 어떤 메서드로 부르고, 어떤 JSON을 주고받는지**를 함께 기록합니다.
