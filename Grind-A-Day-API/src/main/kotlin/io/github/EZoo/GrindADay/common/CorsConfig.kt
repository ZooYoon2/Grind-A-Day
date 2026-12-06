package io.github.EZoo.GrindADay.common

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * CORS 허용 출처 설정값.
 *
 * @ConfigurationProperties("app.cors") — application.properties 의 `app.cors.*` 값을 이 객체에 묶어 준다.
 *   app.cors.allowed-origins=http://localhost:5173,http://localhost:4173  →  allowedOrigins = [두 주소]
 *   쉼표로 나눈 문자열을 List 로 바꿔 주는 것도 Spring 이 한다.
 * 환경 변수로도 덮어쓸 수 있다: APP_CORS_ALLOWED_ORIGINS=https://grind-a-day.example.com
 *   (Spring 의 relaxed binding: 대문자 + '_' 이름이 app.cors.allowed-origins 로 연결된다)
 *
 * @Value("\${...}") 로 값 하나씩 받는 방법도 있지만, 묶음 설정은 이렇게 타입이 있는 객체로 받는 편이
 * 오타를 일찍 잡고(기동 실패) 테스트에서 값을 바꾸기도 쉽다.
 */
@ConfigurationProperties("app.cors")
data class CorsProperties(
    val allowedOrigins: List<String> = emptyList(),
)

/**
 * 프론트엔드(다른 포트/도메인)의 브라우저가 이 API 를 호출할 수 있게 허락하는 설정.
 *
 * 왜 필요한가: 브라우저는 페이지의 출처(origin = 프로토콜+호스트+포트)와 다른 곳으로 fetch 하면
 *   응답에 `Access-Control-Allow-Origin` 헤더가 있어야만 JS 에 결과를 넘겨준다 (Same-Origin Policy).
 *   http://localhost:5173 (프론트) → http://localhost:8080 (백엔드) 는 포트가 달라 "다른 출처"다.
 * 없으면: 서버는 정상 200 을 보내도 브라우저 콘솔에 CORS 에러가 나고 fetch 가 실패한다.
 *   curl·안드로이드 앱·서버 간 호출은 브라우저가 아니라서 CORS 와 무관하다 (이 설정이 없어도 된다).
 *
 * @Configuration — 이 클래스가 스프링 설정(빈 등록)용임을 표시.
 * @EnableConfigurationProperties — 위 CorsProperties 를 빈으로 만들어 생성자에 주입되게 한다.
 * WebMvcConfigurer — Spring MVC 기본 설정에 "덧붙이는" 인터페이스. 필요한 메서드만 오버라이드한다.
 */
@Configuration
@EnableConfigurationProperties(CorsProperties::class)
class CorsConfig(private val props: CorsProperties) : WebMvcConfigurer {

    override fun addCorsMappings(registry: CorsRegistry) {
        registry.addMapping("/api/**")                        // API 경로에만 적용
            .allowedOrigins(*props.allowedOrigins.toTypedArray()) // Kotlin: List → vararg 로 펼치기(*)
            .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            .allowedHeaders("*")
            .maxAge(3600)                                      // 사전 요청(preflight) 결과를 브라우저가 1시간 캐시
        // allowCredentials(쿠키 전송)는 아직 끔. 4단계 로그인 방식(세션/JWT)을 정할 때 다시 본다.
    }
}
