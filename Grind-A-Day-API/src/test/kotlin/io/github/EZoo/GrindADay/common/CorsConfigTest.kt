package io.github.EZoo.GrindADay.common

import io.github.EZoo.GrindADay.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.options
import org.testcontainers.junit.jupiter.Testcontainers

/**
 * 브라우저가 보내는 CORS 요청을 MockMvc 로 흉내 내서 응답 헤더를 확인한다.
 * MockMvc: 실제 포트를 열지 않고 DispatcherServlet 에 요청을 직접 넣어 보는 테스트 도구.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
@Testcontainers(disabledWithoutDocker = true)
class CorsConfigTest(@Autowired val mvc: MockMvc) {

    @Test
    fun `허용된 출처의 GET 에는 Access-Control-Allow-Origin 이 붙는다`() {
        mvc.get("/api/meta") { header(HttpHeaders.ORIGIN, "http://localhost:5173") }
            .andExpect {
                status { isOk() }
                header { string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173") }
            }
    }

    @Test
    fun `사전 요청(preflight)에 허용 메서드를 알려 준다`() {
        mvc.options("/api/meta") {
            header(HttpHeaders.ORIGIN, "http://localhost:5173")
            header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
        }.andExpect {
            status { isOk() }
            header { string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173") }
            header { exists(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS) }
        }
    }

    @Test
    fun `허용되지 않은 출처는 403 으로 거절된다`() {
        mvc.get("/api/meta") { header(HttpHeaders.ORIGIN, "http://evil.example.com") }
            .andExpect {
                status { isForbidden() }
                header { doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN) }
            }
    }

    @Test
    fun `Origin 헤더가 없는 요청(curl, 안드로이드 앱)은 CORS 와 무관하게 통과한다`() {
        mvc.get("/api/meta").andExpect { status { isOk() } }
    }
}
