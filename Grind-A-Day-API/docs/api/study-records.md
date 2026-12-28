# 학습 기록 API (3단계)

한 사용자의 진도, 답안, 세션, 설정을 읽고 저장합니다. 코드: `study/` 패키지, 웹 호출부: `Grind-A-Day-Web/src/engine/storage.ts`, `outbox.ts`

- **누구의 기록인가:** 요청에 사용자 번호를 넣지 않습니다. 서버가 정합니다(`@CurrentUserId`). 아직 로그인이 없어 항상 `t_users.id = 1`입니다. **이 서버에 접속할 수 있으면 누구나 같은 기록을 보고 바꿀 수 있습니다.**
- **채점과 단계 계산은 아직 브라우저가 합니다.** 서버는 결과를 받아 저장합니다. 2단계에서 `POST /api/attempts`가 채점까지 맡게 되면 요청 모양이 바뀝니다.
- **저장 요청은 멱등입니다.** 같은 요청을 여러 번 보내도 결과가 같습니다. 그래서 클라이언트는 응답을 못 받으면 그대로 다시 보내면 됩니다. 세션과 답안의 `id`(uuid)를 클라이언트가 만드는 이유입니다.
- 저장에 성공하면 모두 `204 No Content`이고 본문이 없습니다.

| Method | URL | 하는 일 |
|---|---|---|
| GET | `/api/study-records` | 기록 전부 읽기 |
| DELETE | `/api/study-records` | 진도, 답안, 세션 지우기 (설정은 남김) |
| POST | `/api/study-records/import` | 백업이나 브라우저 기록 옮기기 |
| PUT | `/api/settings` | 설정 저장 |
| PUT | `/api/progress` | 진도 저장 (새 단어 등록) |
| PUT | `/api/study-sessions/{id}` | 세션 시작, 종료 |
| POST | `/api/attempts` | 답안과 그 답으로 바뀐 진도 저장 |

## `GET /api/study-records`

```json
{
  "user_settings": { "timezone": "Asia/Seoul", "day_start_hour": 4, "daily_new_limit": 12, "review_cap": 160, "backlog_stop": 100,
                     "no_new_weekday": null, "leech_threshold": 3, "leech_daily_cap": 5, "tts_rate": 0.9, "auto_advance_correct": false },
  "user_progress": [
    { "item_id": 1, "policy_id": 1, "status": "active", "due_date": "2026-12-29",
      "state": { "card_state": "review", "stage": 1, "introduced_on": "2026-12-28", "last_reviewed_at": "2026-12-28T06:00:00.123Z",
                 "graduated_on": null, "mastered_on": null, "review_count": 1, "lapse_count": 0, "is_leech": false } }
  ],
  "attempts": [
    { "id": "3f0c…", "question_id": 11, "session_id": "9a1b…", "outcome": "correct", "score": 1,
      "response": { "text": null, "choice": "D", "transcript": null },
      "grade_detail": { "stage_before": 0, "stage_after": 1, "is_retry": false, "study_date": "2026-12-28", "target_word_hit": null },
      "response_ms": 3200, "created_at": "2026-12-28T06:00:00Z" }
  ],
  "study_sessions": [
    { "id": "9a1b…", "study_date": "2026-12-28", "started_at": "2026-12-28T05:50:00Z", "ended_at": null, "new_count": 0, "review_count": 0 }
  ]
}
```
- `user_settings`는 한 번도 저장하지 않았으면 `null`입니다.
- 답안을 전부 내려줍니다. 하루 100개면 1년에 약 10MB(압축 전)라, 커지면 화면에 필요한 집계만 주도록 바꿉니다.

## 저장 요청 본문

위 응답에 나온 객체를 그대로 보냅니다.

| 요청 | 본문 |
|---|---|
| `PUT /api/settings` | `user_settings` 객체 |
| `PUT /api/progress` | `{ "user_progress": [ … ] }` (1,000개까지) |
| `PUT /api/study-sessions/{id}` | `study_sessions` 원소 1개. 이미 있으면 `ended_at`, `new_count`, `review_count`만 고침 |
| `POST /api/attempts` | `{ "attempts": [ … ], "user_progress": [ … ] }` (답안 1~1,000개, 진도는 생략 가능). 한 트랜잭션에 저장 |
| `POST /api/study-records/import` | `{ "replace": false, "user_settings": …, "user_progress": [ … ], "study_sessions": [ … ] }`. 답안은 이어서 `POST /api/attempts`로 나눠 보냄 |

- 진도는 `state.last_reviewed_at`이 이미 저장된 것보다 옛날이면 무시합니다(204).
- `import`를 답안과 나눈 이유: 운영 nginx 는 요청 하나를 1MB 까지만 받습니다. 중간에 실패하면 `replace: true`로 처음부터 다시 보냅니다.

## 실패

본문은 `{ "status", "code", "message" }`입니다.

| 상태 | code | 언제 |
|---|---|---|
| 400 | `INVALID_INPUT` | 범위를 벗어난 값 (예: `stage` 9) |
| 400 | `INVALID_JSON` | JSON 이 깨졌거나 꼭 필요한 필드가 없음 |
| 404 | `SESSION_NOT_FOUND` | 다른 사용자의 세션 id |
| 409 | `CONFLICT` | 없는 단어·문제·세션을 가리킴 |
| 409 | `RECORDS_EXIST` | `replace: false`로 옮기려는데 이미 기록이 있음 |

웹은 연결 실패, 403, 5xx 이면 같은 요청을 다시 보내고(2초부터 30초까지 간격을 늘림), 400·404·409·413 이면 버리고 화면에 알립니다.

## 직접 확인

```bash
curl -s http://localhost:8080/api/study-records | head -c 500
curl -i -X PUT http://localhost:8080/api/progress -H 'Content-Type: application/json' -d '{"user_progress":[{"item_id":1,"policy_id":1,"status":"active","due_date":"2026-12-29","state":{"card_state":"review","stage":1,"introduced_on":"2026-12-28","review_count":1,"lapse_count":0,"is_leech":false}}]}'
docker compose exec db psql -U grindaday -c 'select vocab_entry_id, stage, due_date from t_user_progress'
```
