# CLAUDE.md — Grind-A-Day

API, 웹, 배포를 하위 폴더로 함께 관리하는 저장소다. 이 파일에는 폴더 안내와 폴더 사이의 규칙만 둔다. 작업할 폴더의 `CLAUDE.md`를 먼저 읽는다.

| 폴더 | 내용 | 규칙 |
|---|---|---|
| `Grind-A-Day-API/` | 백엔드 (본체, 포트폴리오). Kotlin + Spring Boot API, `content/`, `docs/` (API 명세 포함) | [Grind-A-Day-API/CLAUDE.md](Grind-A-Day-API/CLAUDE.md) — 학습 모드 |
| `Grind-A-Day-Web/` | 웹 클라이언트. React + Vite | [Grind-A-Day-Web/CLAUDE.md](Grind-A-Day-Web/CLAUDE.md) — API 연결부 설명 |
| `Grind-A-Day-Deploy/` | 배포 이미지와 운영 compose | [Grind-A-Day-Deploy/CLAUDE.md](Grind-A-Day-Deploy/CLAUDE.md) |

## 폴더 사이의 규칙

- 하위 문서에 "별도 저장소", "API 저장소"처럼 적힌 것은 이제 이 저장소의 해당 폴더를 뜻한다. "저장소 루트"는 그 폴더의 루트다.
- 폴더끼리 코드·빌드가 서로의 파일에 의존하지 않는다. 공유하는 것은 **API 명세**(`Grind-A-Day-API/docs/api/`)뿐이다.
  - 예외: `Grind-A-Day-Deploy`는 API·Web의 **빌드 결과물**(jar, dist)을 가져다 쓴다. 그래서 세 폴더는 나란히 있어야 한다.
- API를 바꿀 때 순서: API 폴더에서 명세·구현 → 웹 폴더에서 호출부 반영.
- 이 저장소는 공개다. `.env`, DB 백업, `Grind-A-Day-API/config/`는 커밋하지 않는다.
