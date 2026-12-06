# 01. 프론트·백엔드 서버 분리와 CORS

## 무엇을 만들었나
- 백엔드를 **API 전용 서버**로 만들고, 웹 프론트를 **독립 정적 사이트**로 떼어 냈다 (개발·배포 모두 별도 포트/도메인).
- 브라우저가 다른 출처의 API를 부를 수 있도록 CORS 허용 설정을 추가했다.
- 파일: [`common/CorsConfig.kt`](../../src/main/kotlin/io/github/EZoo/GrindADay/common/CorsConfig.kt), [`application.properties`](../../src/main/resources/application.properties), 테스트 [`CorsConfigTest.kt`](../../src/test/kotlin/io/github/EZoo/GrindADay/common/CorsConfigTest.kt)
- 프론트 쪽: `Grind-A-Day-Web/src/engine/data.ts` (`VITE_API_BASE_URL`), `Grind-A-Day-Web/.env.development` (웹 저장소)

## 요청이 처리되는 흐름
```
브라우저 (:5173 페이지)
  │ GET http://localhost:8080/api/meta
  │ Origin: http://localhost:5173            ← 브라우저가 자동으로 붙임
  ▼
Tomcat → DispatcherServlet
  │ ① 핸들러(컨트롤러 메서드)를 찾음: /api/meta → ContentController.meta()
  │ ② 그 경로에 CORS 설정(/api/**)이 있으면 CORS 처리기가 먼저 Origin 검사
  │      - 허용 목록에 있음 → 응답에 Access-Control-Allow-Origin 추가하고 계속
  │      - 목록에 없음     → 컨트롤러를 부르지 않고 403
  │      - Origin 없음     → CORS 요청이 아니므로 검사 생략
  ▼
ContentController.meta() → Repository → DB → DTO → Jackson(JSON)
  ▼
브라우저: 헤더 확인 → JS의 res.json()에 결과 전달
```
- `OPTIONS` 사전 요청(preflight)은 ②에서 바로 응답하고 끝난다. 컨트롤러에 `@RequestMapping(method = OPTIONS)`를 만들 필요가 없다.

## 새로 쓴 개념 / 어노테이션
| 이름 | 역할 | 없으면 어떻게 되나 |
|---|---|---|
| Same-Origin Policy | 브라우저가 다른 출처 응답을 JS에 주지 않는 규칙 | (브라우저 규칙이라 끌 수 없음) |
| CORS 헤더 `Access-Control-Allow-Origin` | 서버가 "이 출처는 읽어도 된다"고 허락 | 서버가 200을 보내도 브라우저 콘솔에 CORS 에러, fetch 실패 |
| preflight (`OPTIONS`) | JSON `POST` 같은 요청 전에 브라우저가 미리 허락을 물음 | 2단계 `POST /api/attempts`가 브라우저에서 막힘 |
| `WebMvcConfigurer.addCorsMappings` | Spring MVC에 경로별 CORS 규칙 등록 | CORS 헤더가 붙지 않음 |
| `@Configuration` | 이 클래스가 설정(빈 등록)용임을 표시 | `WebMvcConfigurer`가 스프링에 등록되지 않아 설정이 무시됨 |
| `@ConfigurationProperties("app.cors")` | `app.cors.*` 설정값을 타입 있는 객체로 묶음 | 값마다 `@Value`를 써야 하고, 리스트 변환·검증이 번거로움 |
| `@EnableConfigurationProperties` | 위 객체를 빈으로 만들어 주입 가능하게 함 | `CorsProperties` 빈이 없어 기동 실패 (주입할 대상 없음) |
| `server.port=${PORT:8080}` | 환경 변수 `PORT`가 있으면 쓰고, 없으면 8080 | 배포 환경마다 설정 파일을 고쳐야 함 |
| MockMvc / `@AutoConfigureMockMvc` | 실제 포트 없이 DispatcherServlet에 요청을 넣어 보는 테스트 도구 | 서버를 띄우고 curl로만 확인해야 함 |

## 설계 선택과 이유
| 선택지 | 장점 | 단점 | 결정 |
|---|---|---|---|
| 한 서버가 화면 + API (`static/`) | CORS 불필요, 배포 하나 | 백엔드가 웹 빌드에 묶임. 다른 클라이언트에겐 쓸모없는 화면 서빙 | ✗ |
| 개발 때만 Vite 프록시 | 개발 중 CORS 불필요 | 배포 형태와 개발 형태가 달라서, 배포하고 나서야 CORS 문제를 발견 | ✗ |
| **API 서버 + 독립 클라이언트 + CORS** | 웹·안드로이드가 같은 API를 각자 독립 개발·배포. 개발과 배포가 같은 형태 | CORS 설정·관리 필요 | ✅ |

- **허용 출처를 코드에 박지 않고 설정값으로** 뺐다 → 배포 환경마다 `APP_CORS_ALLOWED_ORIGINS`만 바꾸면 된다.
- `allowedOrigins("*")`(모두 허용)는 쓰지 않았다. 지금은 큰 문제가 없지만, 4단계에서 쿠키 인증(`allowCredentials(true)`)을 켜면 `*`와 함께 쓸 수 없다. 처음부터 목록 방식으로 둔다.
- 컨트롤러마다 `@CrossOrigin`을 붙이는 방법도 있다. 하지만 컨트롤러가 늘어날 때마다 빠뜨리기 쉬워서, 전역 설정 한 곳으로 모았다.

## Kotlin 포인트
- `allowedOrigins(*list.toTypedArray())` — Java의 가변 인자(`String...`)에 Kotlin `List`를 넘기려면 배열로 바꾼 뒤 **spread 연산자 `*`**로 펼친다.
- `@ConfigurationProperties`를 `data class` + 생성자 `val`로 쓰면 **생성자 바인딩**이 된다. 값이 불변(`val`)이라 실행 중에 누가 바꿀 수 없다.
- `.properties` 파일 안의 `${PORT:8080}`은 Spring 문법이다. Kotlin 코드 안의 `@Value("\${...}")`에서는 `$`가 Kotlin 문자열 템플릿과 겹쳐서 `\$`로 이스케이프해야 한다.

## 테스트
```bash
./gradlew test --tests "*CorsConfigTest"
```
- 허용 출처 → 200 + `Access-Control-Allow-Origin`
- preflight(`OPTIONS` + `Access-Control-Request-Method: POST`) → 허용 메서드 헤더
- 허용되지 않은 출처 → 403, 헤더 없음
- `Origin` 없음(curl·안드로이드) → 200

직접 확인:
```bash
curl -i -H "Origin: http://localhost:5173" http://localhost:8080/api/meta      # Access-Control-Allow-Origin 있음
curl -i -H "Origin: http://evil.example.com" http://localhost:8080/api/meta    # 403
curl -i http://localhost:8080/api/meta                                          # 200 (CORS 무관)
```
브라우저에서는 F12 → Network → 요청 선택 → Response Headers에서 `Access-Control-Allow-Origin`을 확인한다.

## 실수 / 막혔던 점
- **CORS 에러는 서버 로그에 안 남는다.** 서버는 정상 응답했고, 브라우저가 버리는 것이기 때문이다. 콘솔과 Network 탭을 먼저 본다.
- `localhost`와 `127.0.0.1`은 **다른 출처**다. 프론트를 `127.0.0.1:5173`으로 열면 허용 목록에 그 주소도 있어야 한다.
- 허용 목록 끝에 `/`를 붙이면(`http://localhost:5173/`) 일치하지 않는다. 출처에는 경로가 없다.
- CORS는 인증이 아니다. curl로는 누구나 API를 부를 수 있다 → 보호는 4단계(Spring Security)에서 한다.
- Spring Security를 붙이면 Security 필터가 MVC보다 먼저 돈다. 그래서 그때는 Security 설정에서도 `cors { }`를 켜야 한다.

## 더 공부할 것
- MDN — CORS: https://developer.mozilla.org/docs/Web/HTTP/CORS
- Spring Framework — CORS: https://docs.spring.io/spring-framework/reference/web/webmvc-cors.html
- Spring Boot — Externalized Configuration (`@ConfigurationProperties`, relaxed binding): https://docs.spring.io/spring-boot/reference/features/external-config.html
- 질문: 안드로이드 앱이 WebView로 웹 화면을 띄우면 CORS가 적용될까?
