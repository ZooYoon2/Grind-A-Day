package io.github.EZoo.GrindADay.user

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.core.MethodParameter
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * 컨트롤러 파라미터에 붙이면 "지금 요청한 사용자"의 번호(t_users.id)가 들어온다: `fun f(@CurrentUserId userId: Long)`
 *
 * 사용자 번호를 요청 본문이나 URL 로 받지 않는 것이 핵심이다. 받으면 남의 번호를 적어 남의 기록을 볼 수 있다.
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
annotation class CurrentUserId

/**
 * @CurrentUserId 파라미터에 넣을 값을 정하는 곳.
 *
 * 아직 로그인이 없어서 누가 부르든 app.user.default-id 의 사용자로 본다. 즉 이 서버에 접속할 수 있는 사람은 모두 같은 기록을 쓴다.
 * 로그인을 붙이면 resolveArgument 만 "로그인한 사용자의 번호"로 바꾸면 된다. 학습 기록 코드와 테이블은 그대로다. (D-011)
 *
 * HandlerMethodArgumentResolver: @PathVariable, @RequestBody 처럼 "파라미터에 값을 채워 주는 규칙"을 직접 만드는 Spring MVC 인터페이스.
 *  supportsParameter 가 true 인 파라미터마다 resolveArgument 가 불린다. 등록하지 않으면 Spring 이 userId 를 쿼리 파라미터에서 찾는다.
 */
@Configuration
class CurrentUserConfig(@Value("\${app.user.default-id}") private val defaultUserId: Long) : WebMvcConfigurer {

    override fun addArgumentResolvers(resolvers: MutableList<HandlerMethodArgumentResolver>) {
        resolvers.add(object : HandlerMethodArgumentResolver {
            override fun supportsParameter(parameter: MethodParameter) = parameter.hasParameterAnnotation(CurrentUserId::class.java)

            override fun resolveArgument(
                parameter: MethodParameter, mavContainer: ModelAndViewContainer?,
                webRequest: NativeWebRequest, binderFactory: WebDataBinderFactory?,
            ): Any = defaultUserId
        })
    }
}
