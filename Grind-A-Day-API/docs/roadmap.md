# 개발 로드맵

각 단계마다 **"무엇을 만드는가"**와 **"무엇을 배우는가"**를 함께 적습니다.
단계가 끝나면 체크하고, 관련 학습 노트 링크를 답니다.

## 0. 프로젝트 셋업 ✅
- [x] Gradle Kotlin DSL, Spring Boot 기동
- [x] `GET /hello`
- [x] 프론트·백엔드 서버 분리 (백엔드 = API 전용, CORS 허용 출처 설정) — [노트 01](study-notes/01-cors-client-separation.md)

## 1. 읽기 전용 API
콘텐츠 원본 → DB 적재 → JPA 엔티티 → 조회 API 8개 ([api/content.md](api/content.md), [content-pipeline.md](db/content-pipeline.md))
- [x] 엔티티 설계 (JSON 컬럼 매핑 포함)
- [x] 서버 기동 시 시드 데이터 적재 → Flyway `V2__seed_content.sql`로 이전 — [노트 02](study-notes/02-seed-to-flyway-migration.md)
- [x] 조회 API 8개 + 응답 DTO
- [ ] 프론트 화면이 실제로 뜨는 것 확인

**배울 것:** `@Entity`/`@Id`, Spring Data JPA Repository, `ApplicationRunner`, DTO 분리, Jackson 네이밍 전략, H2 콘솔, `@WebMvcTest`/`@DataJpaTest`

## 2. 서버 채점
- [ ] `POST /api/attempts` — 답안 제출과 채점 결과
- [ ] 조회 응답에서 `answer_key` 제거
- [ ] `grader.ts` 로직을 Kotlin으로 이전하고 단위 테스트 작성

**배울 것:** 요청 DTO + `@Valid`, 서비스 계층 설계, 순수 로직 단위 테스트, `@RestControllerAdvice` 전역 예외 처리

## 3. 학습 기록 서버 이전
- [x] 사용자, 진도, 답안, 세션, 설정 테이블 (`V3__user_tables.sql`) — [노트 03](study-notes/03-study-records-to-db.md)
- [x] 저장 API ([study-records.md](api/study-records.md)). 로그인 전까지는 사용자 1번의 기록 ([D-011](design/decisions.md))
- [ ] `scheduler.ts` 로직 이전 (오늘 큐, 단계 전이)
- [x] 프론트를 localStorage 대신 API로 저장하도록 변경, 백업 파일과 옛 브라우저 기록 옮기기

**배울 것:** `@Transactional`, 연관관계 매핑, N+1 문제, 날짜·타임존 처리(Asia/Seoul, 새벽 4시 기준)

## 4. 사용자 인증
- [ ] 회원가입 / 로그인
- [ ] `user/CurrentUser.kt`가 로그인한 사용자를 돌려주게 바꾸기 (기록은 이미 사용자별로 나뉘어 있음)
- [ ] 구글 로그인 검토: https 주소(Tailscale)와 구글 콘솔 등록이 필요

**배울 것:** Spring Security, 비밀번호 해싱, 세션 vs JWT

## 5. 운영 준비
- [ ] PostgreSQL 전환 (Docker Compose 개발 DB, 환경 변수로 접속 정보 주입) — 코드 작성됨, Docker 설치 후 실행 확인 필요
- [ ] DB 마이그레이션 (Flyway `V1__schema.sql`, `ddl-auto=validate`, JSON 컬럼 → jsonb) — 코드 작성됨, 실행 확인 필요
- [ ] Testcontainers 통합 테스트 — 코드 작성됨, 실행 확인 필요
- [x] 콘텐츠 시드 갱신 규칙 — 적용된 V 파일은 고치지 않고 새 버전으로 추가 ([content-pipeline.md](db/content-pipeline.md#콘텐츠를-바꾸는-법), [노트 02](study-notes/02-seed-to-flyway-migration.md))
- [ ] 운영 DB 가 생기면: 원본에 추가한 단어만 새 `V*.sql`로 뽑는 생성기 기능
- [x] 헬스체크 전용 주소 `/api/health` (DB 를 거치지 않음) — [decisions.md D-006](design/decisions.md#d-006-헬스체크는-db-를-안-거치는-apihealth로)
- [ ] DB 상태까지 나눠 볼 필요가 생기면 Spring Boot Actuator `/actuator/health` (liveness / readiness) 검토
- [ ] 배포 이미지: WEB(nginx) · WAS(Spring) · DB 컨테이너 분리, 베이스 2개 + 앱 2개 — `Grind-A-Day-Deploy`에 작성됨, 빌드 확인 필요 ([deployment.md](deploy/deployment.md))
- [ ] CI에서 이미지 빌드 → 레지스트리(GHCR) push → 서버는 pull만

**배울 것:** `application-{profile}.properties`, Flyway, Testcontainers 통합 테스트

## 5-1. 로드밸런서 실습 (API 여러 대)
nginx 하나 뒤에 api 컨테이너 여러 대 (`docker compose up -d --scale api=3`) — [deployment.md](deploy/deployment.md)
- [ ] 분산 확인: `X-Upstream` 응답 헤더로 처리 서버 보기, 라운드 로빈 / `least_conn` 비교
- [ ] 장애 대응: 요청을 보내는 중에 api 한 대 중지 → `max_fails`, `proxy_next_upstream` 동작 확인
- [ ] 무중단 배포: 한 대씩 교체하는 롤링 배포, graceful shutdown
- [x] 동시 기동 문제: 빈 DB에서 api 여러 대 동시 기동 시 시드 중복 적재 → 시드를 Flyway 로 옮겨 DB 잠금으로 해결 ([decisions.md D-004](design/decisions.md#d-004-콘텐츠-초기-데이터를-flyway-마이그레이션으로)). 빈 DB 에 `--scale api=3`으로 직접 띄워 확인해 보기
- [ ] nginx DNS 캐시: scale 후 새 컨테이너를 못 찾는 문제 → `resolver` + `resolve`로 해결
- [ ] 부하 테스트: k6 등으로 1대 vs 3대 처리량 비교, 병목이 API인지 DB인지 확인
- [ ] (4단계 인증 때) stateless: 세션을 서버 메모리에 두면 생기는 문제 → Redis 세션 또는 JWT

**배울 것:** 로드밸런싱 알고리즘, 헬스 체크(수동/능동), 롤링 배포, 분산 환경의 동시성(DB advisory lock, ShedLock), stateless 설계
