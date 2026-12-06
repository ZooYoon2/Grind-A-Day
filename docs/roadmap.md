# 개발 로드맵

각 단계마다 **"무엇을 만드는가"**와 **"무엇을 배우는가"**를 함께 적습니다.
단계가 끝나면 체크하고, 관련 학습 노트 링크를 답니다.

## 0. 프로젝트 셋업 ✅
- [x] Gradle Kotlin DSL, Spring Boot 기동
- [x] `GET /hello`
- [x] 프론트·백엔드 서버 분리 (백엔드 = API 전용, CORS 허용 출처 설정) — [노트 01](study-notes/01-cors-client-separation.md)

## 1. 읽기 전용 API
시드 JSON → JPA 엔티티 → DB 적재 → 조회 API 8개 ([api/content.md](api/content.md))
- [x] 엔티티 설계 (JSON 컬럼 매핑 포함)
- [x] 서버 기동 시 시드 데이터 적재
- [x] 조회 API 8개 + 응답 DTO
- [ ] 프론트 화면이 실제로 뜨는 것 확인

**배울 것:** `@Entity`/`@Id`, Spring Data JPA Repository, `ApplicationRunner`, DTO 분리, Jackson 네이밍 전략, H2 콘솔, `@WebMvcTest`/`@DataJpaTest`

## 2. 서버 채점
- [ ] `POST /api/attempts` — 답안 제출과 채점 결과
- [ ] 조회 응답에서 `answer_key` 제거
- [ ] `grader.ts` 로직을 Kotlin으로 이전하고 단위 테스트 작성

**배울 것:** 요청 DTO + `@Valid`, 서비스 계층 설계, 순수 로직 단위 테스트, `@RestControllerAdvice` 전역 예외 처리

## 3. 학습 기록 서버 이전
- [ ] `user_progress`, `attempts`, `study_sessions`, `user_settings` 테이블
- [ ] `scheduler.ts` 로직 이전 (오늘 큐, 단계 전이)
- [ ] 프론트를 localStorage 대신 API로 저장하도록 변경

**배울 것:** `@Transactional`, 연관관계 매핑, N+1 문제, 날짜·타임존 처리(Asia/Seoul, 새벽 4시 기준)

## 4. 사용자 인증
- [ ] 회원가입 / 로그인
- [ ] 사용자별 데이터 분리

**배울 것:** Spring Security, 비밀번호 해싱, 세션 vs JWT

## 5. 운영 준비
- [ ] PostgreSQL 전환 (Docker Compose 개발 DB, 환경 변수로 접속 정보 주입) — 코드 작성됨, Docker 설치 후 실행 확인 필요
- [ ] DB 마이그레이션 (Flyway `V1__content_tables.sql`, `ddl-auto=validate`, JSON 컬럼 → jsonb) — 코드 작성됨, 실행 확인 필요
- [ ] Testcontainers 통합 테스트 — 코드 작성됨, 실행 확인 필요
- [ ] 콘텐츠 시드 갱신 규칙 (시드가 바뀌면 다시 적재)
- [ ] 배포 이미지: WEB(nginx) · WAS(Spring) · DB 컨테이너 분리, 베이스 2개 + 앱 2개 — `Grind-A-Day-Deploy`에 작성됨, 빌드 확인 필요 ([deployment.md](deployment.md))
- [ ] CI에서 이미지 빌드 → 레지스트리(GHCR) push → 서버는 pull만

**배울 것:** `application-{profile}.properties`, Flyway, Testcontainers 통합 테스트

## 5-1. 로드밸런서 실습 (API 여러 대)
nginx 하나 뒤에 api 컨테이너 여러 대 (`docker compose up -d --scale api=3`) — [deployment.md](deployment.md)
- [ ] 분산 확인: `X-Upstream` 응답 헤더로 처리 서버 보기, 라운드 로빈 / `least_conn` 비교
- [ ] 장애 대응: 요청을 보내는 중에 api 한 대 중지 → `max_fails`, `proxy_next_upstream` 동작 확인
- [ ] 무중단 배포: 한 대씩 교체하는 롤링 배포, graceful shutdown
- [ ] 동시 기동 문제: 빈 DB에서 api 3대 동시 기동 → `ContentSeeder` 중복 적재 재현 → DB 잠금 등으로 해결 (시드 갱신 규칙과 함께)
- [ ] nginx DNS 캐시: scale 후 새 컨테이너를 못 찾는 문제 → `resolver` + `resolve`로 해결
- [ ] 부하 테스트: k6 등으로 1대 vs 3대 처리량 비교, 병목이 API인지 DB인지 확인
- [ ] (4단계 인증 때) stateless: 세션을 서버 메모리에 두면 생기는 문제 → Redis 세션 또는 JWT

**배울 것:** 로드밸런싱 알고리즘, 헬스 체크(수동/능동), 롤링 배포, 분산 환경의 동시성(DB advisory lock, ShedLock), stateless 설계
