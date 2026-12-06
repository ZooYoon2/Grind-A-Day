# 문서 목차

| 분류 | 문서 | 내용 |
|---|---|---|
| 시작 | [getting-started.md](getting-started.md) | 사전 준비, 실행 모드 3가지, 테스트, 단어 데이터 수정 |
| 설계 | [architecture.md](architecture.md) | 전체 구조, 요청이 흐르는 길, 폴더 구조, 계층별 역할 |
| 설계 | [domain-model.md](domain-model.md) | 테이블 구조, 관계, JSON 컬럼 |
| API | [api/README.md](api/README.md) | 공통 규칙, 엔드포인트 목록과 구현 상태 |
| API | [api/content.md](api/content.md) | 학습 콘텐츠 조회 API 상세 (1단계) |
| 배포 | [deployment.md](deployment.md) | WEB(nginx) · WAS(Spring) · DB 컨테이너, 베이스·앱 이미지, 로드밸런서, `Grind-A-Day-Deploy` 저장소 |
| 프론트 연동 | [frontend-api-guide.md](frontend-api-guide.md) | 프론트엔드가 API를 부르는 원리 (fetch, CORS, API 주소 환경 변수) |
| 학습 | [study-notes/01-cors-client-separation.md](study-notes/01-cors-client-separation.md) | 프론트·백엔드 서버 분리와 CORS |
| 계획 | [roadmap.md](roadmap.md) | 단계별 개발 계획과 단계마다 배울 것 |
| 학습 | [study-notes/](study-notes/README.md) | 기능 구현마다 정리한 학습 노트 |

학습 로직(SRS 단계, 문제 형태 9종, 데이터 변환 스크립트) 상세는 웹 저장소 `Grind-A-Day-Web/README.md`에 있습니다.

## 문서 추가 규칙

- 새 API 묶음이 생기면 `api/<묶음>.md`를 추가하고 [api/README.md](api/README.md) 목록에 등록
- 기능 하나를 구현하면 `study-notes/NN-주제.md` 추가
- 설계가 바뀌면 해당 문서를 함께 수정 (코드와 문서가 어긋나지 않게)
