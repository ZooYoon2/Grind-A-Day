# API 명세

## 공통 규칙

| 항목 | 규칙 |
|---|---|
| Base path | `/api` (서버 주소: 개발 `http://localhost:8080`) |
| 클라이언트 | 웹·안드로이드 등 어떤 클라이언트든 같은 API를 씀. 서버는 화면을 서빙하지 않음 |
| CORS | 브라우저 클라이언트는 `app.cors.allowed-origins`에 등록된 출처만 허용 (그 외 출처는 `403`) |
| 형식 | 요청·응답 본문 모두 `application/json; charset=UTF-8` |
| URL | kebab-case 복수형 명사 (`/api/study-policies`). 동작은 HTTP 메서드로 표현 |
| JSON 필드 | **snake_case** (프론트 `types.ts`와 같아야 함) |
| 성공 | `200 OK` 조회·수정, `201 Created` 생성, `204 No Content` 본문 없음 |
| 실패 | `400` 잘못된 입력, `404` 대상 없음, `409` 충돌, `500` 서버 오류 |

### 에러 응답 형식
```json
{ "status": 409, "code": "RECORDS_EXIST", "message": "이미 저장된 학습 기록이 있습니다." }
```
학습 기록 API 부터 이 모양입니다(`common/ApiExceptionHandler.kt`). 콘텐츠 조회의 404 는 아직 Spring 기본 모양입니다.

## 엔드포인트 목록

> 상태: ✅ 구현 완료 · 🚧 작업 중 · ⬜ 미구현

### 학습 콘텐츠 조회 — [content.md](content.md) (1단계)
| 상태 | Method | URL | 설명 |
|:-:|---|---|---|
| ✅ | GET | `/api/items` | 단어 목록 |
| ✅ | GET | `/api/questions` | 문제 목록 |
| ✅ | GET | `/api/question-items` | 문제 ↔ 단어 연결 |
| ✅ | GET | `/api/explanations` | 문제 해설 |
| ✅ | GET | `/api/study-policies` | SRS 단계 규칙 |
| ✅ | GET | `/api/collections` | Part 묶음 |
| ✅ | GET | `/api/collection-items` | Part ↔ 단어 연결 |
| ✅ | GET | `/api/meta` | 콘텐츠 개수 (웹 설정 화면) |

### 운영
| 상태 | Method | URL | 설명 |
|:-:|---|---|---|
| ✅ | GET | `/api/health` | 헬스체크 전용. 파일·DB 를 보지 않고 바로 `{"status":"UP"}` (200). 배포 compose 가 15초마다 호출 ([glossary.md](../design/glossary.md)) |

### 채점 (2단계, 계획)
| 상태 | Method | URL | 설명 |
|:-:|---|---|---|
| ⬜ | POST | `/api/attempts` | 답안 제출 → 서버에서 채점 후 결과 반환 (지금은 브라우저가 채점한 결과를 저장만 함, 아래) |

### 학습 기록 — [study-records.md](study-records.md) (3단계)
| 상태 | Method | URL | 설명 |
|:-:|---|---|---|
| ⬜ | GET | `/api/today` | 오늘 학습할 카드 큐 (신규 + 복습) |
| ✅ | GET / DELETE | `/api/study-records` | 내 기록 전부 읽기 / 지우기 |
| ✅ | POST | `/api/study-records/import` | 백업이나 브라우저 기록 옮기기 |
| ✅ | PUT | `/api/progress` | 단어별 진도 저장 |
| ✅ | PUT | `/api/study-sessions/{id}` | 학습 세션 시작 / 종료 |
| ✅ | POST | `/api/attempts` | 답안과 바뀐 진도 저장 |
| ✅ | PUT | `/api/settings` | 사용자 설정 저장 |

계획된 API는 설계를 확정할 때 `api/<묶음>.md` 상세 문서를 추가합니다.
