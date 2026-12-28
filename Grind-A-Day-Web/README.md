# 영단어 SRS (임시 웹)

정식 서비스 전에 한 달 동안 쓸 영단어 간격 반복 학습 사이트입니다.
콘텐츠(단어·문제)는 **백엔드 API**(`VITE_API_BASE_URL`)에서 받고, 학습 기록도 **서버 DB**에 저장합니다. 이 폴더는 백엔드와 독립된 정적 사이트입니다.
데이터 모양은 설계해 둔 서비스 스키마
(`items`, `questions`, `question_items`, `explanations`, `study_policies`, `user_progress`, `attempts`)와 같습니다.
그래서 나중에 DB로 옮길 때 파일을 거의 그대로 INSERT 할 수 있습니다.

- 1단계 기초 어휘 900개 (Part 1~30, Part마다 30개)
- 단어당 문제 9개 = 총 8,100문제
- 하루 새 단어 12개, 복습 상한 80개 (설정에서 변경)

## 실행

```bash
npm install
npm test         # 채점·단계 전이·학습일 계산 테스트
npm run dev      # http://localhost:5173  (백엔드 주소: .env.development)
VITE_API_BASE_URL=https://api.example.com npm run build    # dist/ 생성 (주소 없으면 빌드 실패)
npm run preview  # http://localhost:4173
```

## 배포

`dist/`를 아무 정적 호스팅(GitHub Pages, Netlify, Nginx 등)에 올립니다. 백엔드는 따로 배포되며, 백엔드 CORS 허용 목록(`APP_CORS_ALLOWED_ORIGINS`)에 이 사이트 주소를 넣어야 합니다.
자세한 내용은 API 저장소의 `Grind-A-Day-API/docs/getting-started.md`.

## 폴더 구조

```
Grind-A-Day-API/content/vocab_raw.json   단어 원본 (API 저장소에 있음, 이 저장소 밖)
Grind-A-Day-API/content/build-data.mjs   원본 → 검증 → Flyway 마이그레이션 SQL (백엔드가 기동 시 DB에 적재)
                                         상세: Grind-A-Day-API/docs/db/content-pipeline.md
scripts/selftest.ts         엔진 테스트 (scripts/fixtures/study_policies.json 사용)
(API 응답 = DB 테이블과 같은 모양)
  /api/items                = items            (단어 + 학습 노트: 뜻, 연어, 예문 2개, 팁)
  /api/questions            = questions        (format, answer_type, prompt=공개, answer_key=정답)
  /api/question-items       = question_items
  /api/explanations         = explanations
  /api/study-policies       = study_policies   (기존 stage_rule / stage_test 가 params 로)
  /api/collections          = collections      (Part 묶음)
  /api/collection-items     = collection_items
  /api/meta                 개수
src/engine/                 화면과 무관한 로직 (나중에 서버로 옮길 부분)
  grader.ts                 Grader: answer_type별 채점, 오타 1글자 = near_miss, 8초 초과 = slow_correct
  scheduler.ts              Scheduler: 단계 전이, 오늘 큐 (복습 상한, 신규 한도, 밀린 복습 중단, 난적 상한)
  dates.ts                  학습일 계산 (Asia/Seoul, 새벽 4시 전은 전날)
  storage.ts                학습 기록: 서버에서 받아 메모리에 두고, 바뀌면 저장 요청을 보냄
  outbox.ts                 저장 요청을 순서대로 전송. 연결이 끊기면 localStorage 에 적어 두었다가 다시 보냄
  backup.ts                 백업 파일과 예전 브라우저 기록을 서버로 보낼 모양으로 변환, 설정 기본값
  data.ts                   JSON 로드 + 인덱스
  speech.ts                 브라우저 TTS·음성 인식 (음성 파일 없음)
src/components/QuestionView.tsx   Renderer: format별 문제 화면
src/pages/                  홈, 학습, 단어장, 기록, 설정
```

## 단계와 출제 형태

| 단계 | 간격 | 시험 | 오답 시 | 오타 시 |
|---|---|---|---|---|
| 0 당일 | 0 | 영→한 선택, 한→영 선택 | 0 | 0 |
| 1 | +1일 | 영→한 선택, 듣고 고르기 | 1 | 1 |
| 2 | +3일 | 철자 (첫 글자 힌트) | 1 | 1 |
| 3 | +7일 | 예문 빈칸 | 1 | 2 |
| 4 | +14일 | 철자 (힌트 없음), 연어 소리 내어 읽기 | 2 | 3 |
| 5 | +30일 | 새 예문 빈칸, 한 문장 말하기 | 3 | 4 |
| 6 | +60일 | 새 예문 빈칸 → 통과 시 장기 기억 | 4 | 5 |

숫자를 바꾸려면 API 저장소 `content/build-data.mjs`의 `POLICY`를 고칩니다. 이미 적용된 DB에 반영하는 방법은 API 저장소 `docs/db/content-pipeline.md`를 보세요 (테스트용 사본 `scripts/fixtures/study_policies.json`도 갱신).
한 단계에 시험이 여러 개면 가장 나쁜 결과로 판정합니다 (wrong > near_miss > slow_correct > correct). 말하기는 채점하지 않습니다.
세션 안에서 틀린 카드는 끝에 다시 나오지만(최대 2번) 단계는 바뀌지 않습니다.

## 단어 고치기 · 추가

API 저장소의 `content/vocab_raw.json`을 고치고 `node content/build-data.mjs`를 실행하면 검증(예문 길이, 빈칸이 예문에 있는지, 오답 보기 중복·정답 포함 여부, 단어 중복)을 통과해야만 변환됩니다. 절차는 API 저장소 `docs/db/content-pipeline.md`.

```json
{"day": 1, "word": "reserve", "pos": "verb", "meaning_ko": "예약하다", "topic": "restaurant",
 "category": "basic", "level": 1,
 "collocation": "reserve a table", "collocation_ko": "테이블을 예약하다",
 "example_en": "...", "example_ko": "...", "example_blank": "reserved",
 "fresh_en": "...", "fresh_ko": "...", "fresh_blank": "reserve",
 "distractors_ko": ["...", "...", "..."], "distractors_en": ["...", "...", "..."],
 "tip_ko": "..."}
```

`day`는 하루가 아니라 **Part 번호**입니다 (원본 파일의 예전 이름).

> 주의: item id는 원본 순서(Part → 파일 순서)로 매겨지고 question id = item id × 10 + 형태 번호(1~9)입니다.
> 학습을 시작한 뒤에는 **중간에 단어를 끼워 넣거나 지우지 말고 맨 뒤에 추가**하세요. 순서가 바뀌면 기존 학습 기록이 다른 단어를 가리키게 됩니다.

## 학습 기록

기록은 서버 DB에 있어서 어느 기기에서 열어도 같습니다. 아직 로그인이 없어 접속한 사람은 모두 같은 기록을 씁니다. API는 `Grind-A-Day-API/docs/api/study-records.md`.

- **설정 → 백업 내보내기 / 불러오기**: JSON 파일로 받고 되돌립니다. localStorage 시절의 백업 파일도 불러올 수 있습니다.
- 예전 버전이 이 브라우저에 남긴 기록이 있으면 홈과 설정에 "서버로 옮기기" 버튼이 보입니다. 옮긴 뒤에도 원본은 지우지 않습니다.

## 정식 서비스로 옮길 때

- 콘텐츠 → 백엔드 DB 테이블로 이전 (id 유지, Flyway 마이그레이션) — 완료
- `src/engine/grader.ts`, `scheduler.ts` → 서버 채점·스케줄 로직으로 이동 (순수 함수라 그대로 사용 가능)
- 지금은 `answer_key`가 API 응답에 들어 있어 브라우저에서 보입니다. 서비스에서는 API가 `answer_key`를 내려주지 않고 서버에서 채점하세요.
