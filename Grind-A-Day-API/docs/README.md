# 문서 목차

처음이라면 **[getting-started](getting-started.md) → [design/architecture](design/architecture.md) → [db](db/README.md)** 순서로 읽으면 전체 그림이 잡힙니다.

```
docs/
├─ getting-started.md   처음 실행하기
├─ roadmap.md           개발 계획
├─ design/              전체 구조 · 결정 기록 · 용어
├─ db/                  tables/ 테이블별 스키마 · features/ 기능별 관계도 · 콘텐츠 적재 · 백업
├─ api/                 API 명세 · 프론트 연동
├─ deploy/              배포 구성
└─ study-notes/         기능별 학습 노트
```

## 시작·계획

| 문서 | 내용 |
|---|---|
| [getting-started.md](getting-started.md) | 사전 준비, 실행, DB 확인, 테스트, 단어 데이터 수정 |
| [roadmap.md](roadmap.md) | 단계별 개발 계획과 단계마다 배울 것 |

## design/ — 설계

| 문서 | 내용 |
|---|---|
| [architecture.md](design/architecture.md) | **중심 문서.** 전체 구조, 서버 기동 순서, 요청 흐름, 폴더 구조, 계층별 역할 |
| [decisions.md](design/decisions.md) | 설계 결정 기록 — 왜 이렇게 했고 무엇을 버렸나 |
| [glossary.md](design/glossary.md) | 문서·코드에 나오는 용어 (헬스체크, 마이그레이션, 체크섬, DTO …) |

## db/ — 데이터베이스

| 문서 | 내용 |
|---|---|
| [README.md](db/README.md) | **DB 문서 입구.** 전체 관계도, 공통 규칙, id 규칙, JSON 컬럼 |
| [features/](db/README.md#기능별-관계도--features) | 기능별 관계도 — Part별 단어 보기, 문제 풀기, 답안 제출·채점, 복습 스케줄 |
| [tables/](db/README.md#테이블별-스키마--tables) | 테이블별 스키마 — 컬럼·타입·NULL·키·인덱스·값 (테이블마다 파일 1개) |
| [content-pipeline.md](db/content-pipeline.md) | 콘텐츠 원본(`vocab_raw.json`) → 생성기 → Flyway → DB, 콘텐츠 바꾸는 법 |
| [backup.md](db/backup.md) | DB 백업·복원 운영 — 3-2-1 기준 현재 상태, `backup.sh`/`restore.sh`, 자동 실행, 복원 훈련 |

## api/ — API

| 문서 | 내용 |
|---|---|
| [README.md](api/README.md) | 공통 규칙, 엔드포인트 목록과 구현 상태 |
| [content.md](api/content.md) | 학습 콘텐츠 조회 API 상세 (1단계) |
| [study-records.md](api/study-records.md) | 학습 기록 읽기·저장·옮기기 API 상세 (3단계) |
| [frontend-guide.md](api/frontend-guide.md) | 프론트엔드가 API를 부르는 원리 (fetch, CORS, API 주소 환경 변수) |

## deploy/ — 배포

| 문서 | 내용 |
|---|---|
| [deployment.md](deploy/deployment.md) | WEB(nginx) · WAS(Spring) · DB 컨테이너, 베이스·앱 이미지, 로드밸런서, 헬스체크, `Grind-A-Day-Deploy` 저장소 |

## study-notes/ — 학습 노트

기능 구현마다 정리한 노트: [study-notes/README.md](study-notes/README.md)

---

저장소에 묶이지 않는 개념 공부 노트(DB 백업 개념, PITR 등)는 작업 공간 `Grind-A-Day/docs/`에 있습니다 (Git 관리 밖).
학습 로직(SRS 단계, 문제 형태 9종) 화면 쪽 설명은 웹 저장소 `Grind-A-Day-Web/README.md`에 있습니다.

## 설계 문서 유지 규칙

코드와 문서가 어긋나지 않도록, **코드를 바꾸는 같은 커밋에서** 아래 문서를 함께 고칩니다.

| 이런 변경을 하면 | 고칠 문서 |
|---|---|
| 폴더·파일·계층 구조, 기동 순서, 요청 흐름이 바뀜 | [design/architecture.md](design/architecture.md) |
| 테이블·컬럼·id 규칙이 바뀜 (새 `V*.sql`) | `db/tables/<테이블>.md` + 그 테이블을 쓰는 `db/features/` 문서 + 관계도 그림 재생성 `python docs/db/diagrams/build.py` ([db/README.md](db/README.md)) |
| 테이블을 쓰는 기능이 새로 생김 | `db/features/<기능>.md` 추가, [db/README.md](db/README.md) 목록에 등록 |
| 원본 필드, 생성기, 콘텐츠 적재 방식이 바뀜 | [db/content-pipeline.md](db/content-pipeline.md) |
| API 가 생기거나 응답 모양이 바뀜 | [api/](api/README.md) 상세 + 상태(⬜/🚧/✅). 웹 저장소 `types.ts`도 |
| 선택지를 비교해서 구조를 정함, 또는 예전 결정을 뒤집음 | [design/decisions.md](design/decisions.md)에 새 항목 |
| 문서에 새 용어가 처음 등장함 | [design/glossary.md](design/glossary.md) |
| 배포 구성(compose, 이미지, 헬스체크)이 바뀜 | [deploy/deployment.md](deploy/deployment.md) (+ Deploy 저장소 `docs/deploy-architecture.html`) |
| 백업·복원 방식이나 스크립트가 바뀜 | [db/backup.md](db/backup.md) |
| 기능 하나를 마침 | [study-notes/](study-notes/README.md) `NN-주제.md` + [roadmap.md](roadmap.md) 체크 |

- 새 문서는 알맞은 폴더에 두고 위 목차에 등록합니다. 어느 폴더에도 안 맞으면 새 폴더를 만들기 전에 목차부터 고민합니다.
- 새 API 묶음이 생기면 `api/<묶음>.md`를 추가하고 [api/README.md](api/README.md) 목록에 등록합니다.
