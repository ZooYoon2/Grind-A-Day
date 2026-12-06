package io.github.EZoo.GrindADay

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.testcontainers.junit.jupiter.Testcontainers

/**
 * 전체 앱이 뜨는지 확인한다. 이 한 번으로 아래가 모두 검사된다:
 *  Flyway 마이그레이션 실행 → Hibernate validate(엔티티 ↔ 테이블) → 시드 JSON 적재(jsonb 변환 포함)
 *
 * @Testcontainers(disabledWithoutDocker = true): Docker 가 없는 PC 에서는 실패 대신 "건너뜀(skipped)"으로 표시
 */
@SpringBootTest
@Import(TestcontainersConfiguration::class)
@Testcontainers(disabledWithoutDocker = true)
class GrindADayApplicationTests {

	@Test
	fun contextLoads() {
	}

}
