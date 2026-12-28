# t_users — 사용자

[← DB 문서](../README.md) · 정의: `V3__user_tables.sql` · 엔티티: `user/UserEntities.kt`

| 컬럼 | 타입 | NULL | 키 | 설명 | 예시 |
|---|---|---|---|---|---|
| `id` | bigint | X | PK | DB 가 1부터 붙임 (IDENTITY) | `1` |
| `display_name` | varchar(255) | X | | 화면에 보여 줄 이름 | `기본 사용자` |
| `created_at` | timestamptz | X | | 만든 시각 | |

- **아직 로그인이 없습니다.** V3 가 만든 `id = 1` 행이 모든 기록의 주인입니다 (`app.user.default-id`).
- 구글 계정 번호나 비밀번호 같은 로그인 정보는 이 표에 넣지 않습니다. 방식을 정하면 이 표를 가리키는 표를 따로 만듭니다 ([D-011](../../design/decisions.md)).
