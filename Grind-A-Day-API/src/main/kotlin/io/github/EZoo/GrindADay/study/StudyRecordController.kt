package io.github.EZoo.GrindADay.study

import io.github.EZoo.GrindADay.user.CurrentUserId
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import java.util.UUID

/**
 * 지금 사용자의 학습 기록 (docs/api/study-records.md). 누구의 기록인지는 @CurrentUserId 가 정한다. 요청으로 받지 않는다.
 *
 * 채점과 단계 계산은 아직 브라우저가 한다. 서버는 결과를 받아 저장만 한다.
 * 저장 요청은 모두 여러 번 보내도 결과가 같다(멱등). 통신이 끊기면 클라이언트가 같은 요청을 다시 보내기 때문이다.
 */
@RestController
@RequestMapping("/api")
class StudyRecordController(private val service: StudyRecordService) {

    @GetMapping("/study-records")
    fun load(@CurrentUserId userId: Long) = service.load(userId)

    @DeleteMapping("/study-records")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun reset(@CurrentUserId userId: Long) = service.reset(userId)

    @PostMapping("/study-records/import")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun import(@CurrentUserId userId: Long, @Valid @RequestBody request: ImportRequest) = service.import(userId, request)

    @PutMapping("/settings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun saveSettings(@CurrentUserId userId: Long, @Valid @RequestBody request: SettingsDto) = service.saveSettings(userId, request)

    @PutMapping("/progress")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun saveProgress(@CurrentUserId userId: Long, @Valid @RequestBody request: SaveProgressRequest) =
        service.saveProgress(userId, request.userProgress)

    @PutMapping("/study-sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun saveSession(@CurrentUserId userId: Long, @PathVariable id: UUID, @Valid @RequestBody request: StudySessionDto) =
        service.saveSession(userId, request.copy(id = id))   // 주소의 id 를 기준으로 삼는다

    @PostMapping("/attempts")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun saveAttempts(@CurrentUserId userId: Long, @Valid @RequestBody request: SaveAttemptsRequest) =
        service.saveAttempts(userId, request)
}
