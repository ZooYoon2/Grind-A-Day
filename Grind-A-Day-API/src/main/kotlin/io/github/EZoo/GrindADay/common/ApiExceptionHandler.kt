package io.github.EZoo.GrindADay.common

import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/** 실패 응답 모양 (docs/api/README.md "에러 응답 형식"). code 는 클라이언트가 구분하는 값, message 는 사람이 읽는 글 */
data class ErrorResponse(val status: Int, val code: String, val message: String)

/** 서비스가 "이 요청은 이런 이유로 안 된다"고 알릴 때 던진다. 아래 핸들러가 HTTP 응답으로 바꾼다 */
class ApiException(val status: HttpStatus, val code: String, override val message: String) : RuntimeException(message)

/**
 * @RestControllerAdvice: 모든 컨트롤러에서 빠져나온 예외를 한곳에서 받아 JSON 응답으로 바꾼다.
 * 없으면: 컨트롤러마다 try-catch 를 쓰거나, 클라이언트가 이유를 알 수 없는 500 을 받는다.
 */
@RestControllerAdvice
class ApiExceptionHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(ApiException::class)
    fun handle(e: ApiException) = error(e.status, e.code, e.message)

    /** @Valid 검사에 걸림 (범위를 벗어난 값, 너무 긴 목록 …) */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handle(e: MethodArgumentNotValidException): ResponseEntity<ErrorResponse> {
        val fields = e.bindingResult.fieldErrors.joinToString { "${it.field}: ${it.defaultMessage}" }
        return error(HttpStatus.BAD_REQUEST, "INVALID_INPUT", fields)
    }

    /** JSON 이 깨졌거나, 꼭 있어야 하는 필드가 없거나, 타입이 다름 */
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handle(e: HttpMessageNotReadableException) =
        error(HttpStatus.BAD_REQUEST, "INVALID_JSON", "요청 본문을 읽을 수 없습니다.")

    /** DB 제약(FK, UNIQUE, CHECK)에 걸림. 없는 단어 번호나 남의 세션 번호를 보낸 경우다. 자세한 내용은 로그에만 남긴다 */
    @ExceptionHandler(DataIntegrityViolationException::class)
    fun handle(e: DataIntegrityViolationException): ResponseEntity<ErrorResponse> {
        log.warn("DB 제약 위반: {}", e.mostSpecificCause.message)
        return error(HttpStatus.CONFLICT, "CONFLICT", "저장할 수 없는 값이 있습니다.")
    }

    private fun error(status: HttpStatus, code: String, message: String) =
        ResponseEntity.status(status).body(ErrorResponse(status.value(), code, message))
}
