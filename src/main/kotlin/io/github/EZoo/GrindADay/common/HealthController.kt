package io.github.EZoo.GrindADay.common

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 헬스체크 전용 주소. 배포 compose 가 15초마다 `curl http://localhost:8080/api/health` 로 찔러 본다 (docs/design/glossary.md "헬스체크").
 *
 * 파일도 DB 도 보지 않고 바로 응답한다. 200 이 나오면 "이 api 컨테이너의 Spring 앱이 떠서 요청을 받는다"는 뜻.
 *  - 요청을 받을 수 있다 = Flyway 마이그레이션까지 끝나고 기동이 완료됐다 (그 전에는 포트가 열리지 않는다)
 *  - DB 가 기동 뒤에 죽은 것은 여기서 잡지 않는다. 그때는 /api/items 같은 요청이 500 으로 실패한다
 */
@RestController
class HealthController {

    @GetMapping("/api/health")
    fun health() = mapOf("status" to "UP")
}
