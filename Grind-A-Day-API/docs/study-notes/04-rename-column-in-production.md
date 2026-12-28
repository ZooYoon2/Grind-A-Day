# 04. 운영 중인 컬럼 이름 바꾸기

## 무엇을 만들었나

- 단어 묶음 이름을 Day 에서 Part 로 바꿨습니다. DB, API, 웹이 함께 바뀝니다. 이유: [D-013](../design/decisions.md)
- `V4__rename_day_to_part.sql`, `Collection.partNumber`, `CollectionDto.partNo`

## 요청이 처리되는 흐름

`GET /api/collections/5`:

```
DispatcherServlet → ContentController.collection(5)
  → CollectionRepository.findById → SELECT id, part_number, title, topics, type FROM t_collections WHERE id = 5
  → Collection 엔티티 → toDto() → CollectionDto(partNo = 5)
  → Jackson (전역 SNAKE_CASE) → {"id":5,"type":"part","part_no":5,"title":"Part 5","topics":["home"]}
```

이름이 바뀌는 곳은 세 군데입니다. `@Column(name = "part_number")`가 DB 이름을 Kotlin 이름에 잇고, DTO 프로퍼티 이름 `partNo`가 JSON 이름 `part_no`를 정합니다.

## 새로 쓴 개념 / 어노테이션

| 이름 | 역할 | 없으면 어떻게 되나 |
|---|---|---|
| `ALTER TABLE … RENAME COLUMN` | 데이터는 그대로 두고 이름만 바꿈 | 지우고 다시 만들면 값을 잃음 |
| 트랜잭션 DDL | PostgreSQL 은 테이블 변경도 트랜잭션에 묶임. Flyway 가 파일 하나를 한 트랜잭션으로 실행 | 이름만 바뀌고 값은 옛날인 상태로 멈출 수 있음 (MySQL 은 이렇게 됨) |
| `ddl-auto=validate` | 기동할 때 엔티티와 테이블을 비교 | 이름이 어긋난 채로 떠서 첫 요청 때 500 |

## 설계 선택과 이유

- **V2 를 고치지 않고 V4 를 더한 이유:** 운영 DB 는 V2 의 체크섬을 기억합니다. 파일을 고치면 기동이 막힙니다. 빈 DB 는 V2 가 `Day 1`로 넣고 V4 가 `Part 1`로 바꿔 같은 결과가 됩니다.
- **한 번에 바꾼 이유:** 옛 api 와 새 api 가 동시에 떠 있으면 한쪽은 컬럼을 찾지 못합니다. 무중단으로 하려면 새 컬럼을 더하고(확장), 값을 옮기고(이동), 옛 컬럼을 지우는(축소) 배포를 나눠서 합니다. 지금은 잠깐 멈춰도 되므로 한 번에 했습니다.

## Kotlin 포인트

- 생성자 프로퍼티 이름을 바꾸면 이름 있는 인자(`partNo = …`)와 `Sort.by("partNumber")` 같은 문자열도 살펴야 합니다. 문자열은 컴파일러가 잡아 주지 않습니다.

## 테스트

```bash
./gradlew test --tests '*ContentMigrationTest'
docker compose exec db psql -U grindaday -c "SELECT part_number, title, type, topics FROM t_collections ORDER BY 1 LIMIT 3"
curl -s http://localhost:8080/api/collections/5
```

## 실수 / 막혔던 점

- 되돌리기가 전보다 어려워집니다. V4 가 적용된 DB 에 옛 이미지를 띄우면 `validate`에서 멈춥니다. 배포 직전 백업이 필요합니다.

## 더 공부할 것

- 무중단 스키마 변경 (expand / contract), `ALTER TABLE`이 잡는 잠금
