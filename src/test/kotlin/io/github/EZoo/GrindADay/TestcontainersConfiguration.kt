package io.github.EZoo.GrindADay

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.testcontainers.postgresql.PostgreSQLContainer

/**
 * 테스트용 PostgreSQL. 테스트가 시작될 때 Docker 로 컨테이너를 하나 띄우고, 끝나면 지운다.
 *
 * - @TestConfiguration: 테스트에서만 쓰는 설정 클래스. 테스트 클래스에서 @Import 로 가져다 쓴다.
 *   (proxyBeanMethods = false: @Bean 메서드끼리 호출할 일이 없으니 CGLIB 프록시를 만들지 않음 → 기동이 조금 빠름)
 * - @ServiceConnection: 컨테이너가 뜬 뒤의 주소·포트·계정을 spring.datasource.* 대신 자동으로 꽂아 준다.
 *   이게 없으면 application.properties 의 localhost:5432 로 붙으려다 실패한다.
 *   (컨테이너 포트는 매번 랜덤이라 properties 에 적어 둘 수가 없다)
 *
 * 같은 설정을 쓰는 테스트 클래스들은 Spring 이 컨텍스트를 캐시해서 컨테이너도 한 번만 뜬다.
 */
@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    fun postgres(): PostgreSQLContainer =
        // 운영(docker-compose.yml)과 같은 메이저 버전. H2 로 흉내 내지 않고 진짜 PostgreSQL 로 검사한다.
        PostgreSQLContainer("postgres:17-alpine")
            // @ServiceConnection 은 컨테이너의 JDBC URL 을 그대로 쓴다. jsonb 에 String 을 넣으려면 이 파라미터가 필요
            .withUrlParam("stringtype", "unspecified")
}
