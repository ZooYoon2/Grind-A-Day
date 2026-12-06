# CLAUDE.md — Grind-A-Day-Web

Grind-A-Day의 **웹 클라이언트** 저장소 (React 18 + TypeScript + Vite, 대부분 AI 생성).
이 프로젝트의 본체는 백엔드(`../Grind-A-Day-API`)이고, 이 저장소는 그 REST API를 호출하는 클라이언트다.

## 프로젝트 사실

- 개발 서버 `npm run dev` → `:5173`, 배포 빌드 `npm run build` → `dist/` (정적 호스팅)
- 백엔드 주소: `VITE_API_BASE_URL` (`.env.development`, 배포 시 빌드 환경 변수). 배포 빌드에서 없으면 실패하도록 `vite.config.ts`가 막는다
- API 호출 지점: `src/engine/data.ts` / 응답 JSON 모양: `src/engine/types.ts` (필드는 snake_case)
- API 명세의 기준은 API 저장소 `../Grind-A-Day-API/docs/api/`다. 이 저장소는 명세를 따른다
- 이 저장소의 빌드·테스트는 API 저장소 파일을 읽으면 안 된다 (SRS 정책은 `scripts/fixtures/`에 사본)

## 프론트엔드를 생성·수정할 때

프론트엔드 코드 자체는 상세히 설명하지 않아도 된다. 대신 **API와 연결되는 부분은 반드시 설명한다.**

- 새로 추가/변경된 API 호출마다 짧게 정리:
  - 어떤 URL을 어떤 HTTP 메서드로 부르는지
  - 요청 본문/쿼리 파라미터의 JSON 모양
  - 기대하는 응답 JSON 모양과 상태 코드, 실패 시 프론트 동작
  - 이에 대응해 백엔드에 무엇이 필요한지 (컨트롤러, DTO 필드 이름 등)
- 개념이 처음 등장하면 (fetch 옵션, Content-Type, CORS, 프록시, 쿼리스트링 등) 1~3줄로 원리를 설명한다.
- 새 API 호출이 생기면 API 저장소의 `docs/frontend-api-guide.md`와 `docs/api/` 명세를 갱신한다 (커밋은 각 저장소에 따로).
