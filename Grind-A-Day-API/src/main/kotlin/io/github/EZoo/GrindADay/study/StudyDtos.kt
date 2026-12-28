package io.github.EZoo.GrindADay.study

import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

// 요청·응답 JSON 모양. 웹 types.ts 와 같다 (필드는 snake_case 로 나간다).
// 읽을 때와 쓸 때의 모양이 같아서 DTO 하나를 양쪽에 쓴다. user_id 는 일부러 넣지 않았다: 누구인지는 서버가 정한다 (@CurrentUserId).
//
// @field:Min … : Kotlin 생성자 프로퍼티는 "파라미터 + 필드 + getter"라서, 검증 규칙을 필드에 붙인다고 명시한다.
//  안 붙이면 어디에 붙을지가 컴파일러 옵션에 달려 있고, 엉뚱한 곳에 붙으면 검증이 조용히 건너뛰어진다.
// 컨트롤러의 @Valid 가 검사를 시작시킨다. 목록 안의 객체까지 검사하려면 List<@Valid T> 로 한 번 더 적어야 한다.

data class SettingsDto(
    @field:Size(min = 1, max = 64) val timezone: String,
    @field:Min(0) @field:Max(23) val dayStartHour: Int,
    @field:Min(0) @field:Max(50) val dailyNewLimit: Int,
    @field:Min(1) @field:Max(1000) val reviewCap: Int,
    @field:Min(1) @field:Max(1000) val backlogStop: Int,
    @field:Min(0) @field:Max(6) val noNewWeekday: Int?,
    @field:Min(1) @field:Max(20) val leechThreshold: Int,
    @field:Min(0) @field:Max(50) val leechDailyCap: Int,
    val ttsRate: Double,
    val autoAdvanceCorrect: Boolean,
)

data class ProgressStateDto(
    @field:Pattern(regexp = "learning|review|graduated|mastered|suspended") val cardState: String,
    @field:Min(0) @field:Max(6) val stage: Int,
    val introducedOn: LocalDate,
    val lastReviewedAt: Instant?,
    val graduatedOn: LocalDate?,
    val masteredOn: LocalDate?,
    @field:Min(0) val reviewCount: Int,
    @field:Min(0) val lapseCount: Int,
    val isLeech: Boolean,
)

data class ProgressDto(
    val itemId: Long,   // = t_vocab_entries.id. API 에서는 예전 이름 item 을 쓴다 (D-008)
    val policyId: Long,
    @field:Pattern(regexp = "active|done|suspended") val status: String,
    val dueDate: LocalDate?,
    @field:Valid val state: ProgressStateDto,
)

data class StudySessionDto(
    val id: UUID,
    val studyDate: LocalDate,
    val startedAt: Instant,
    val endedAt: Instant?,
    @field:Min(0) val newCount: Int,
    @field:Min(0) val reviewCount: Int,
)

/** 셋 중 하나만 온다: 고르기 = choice, 쓰기 = text, 말하기 = transcript */
data class AttemptResponseDto(
    @field:Size(max = 500) val text: String? = null,
    @field:Size(max = 500) val choice: String? = null,
    @field:Size(max = 2000) val transcript: String? = null,
)

data class GradeDetailDto(
    @field:Min(0) @field:Max(6) val stageBefore: Int,
    @field:Min(0) @field:Max(6) val stageAfter: Int?,
    val isRetry: Boolean,
    val studyDate: LocalDate,
    val targetWordHit: Boolean? = null,
)

data class AttemptDto(
    val id: UUID,
    val questionId: Long,
    val sessionId: UUID?,
    @field:Pattern(regexp = "correct|slow_correct|near_miss|wrong|ungraded") val outcome: String,
    val score: Double?,
    @field:Valid val response: AttemptResponseDto,
    @field:Valid val gradeDetail: GradeDetailDto,
    @field:Min(0) val responseMs: Int,
    val createdAt: Instant,
)

/** 한 사용자의 기록 전부. user_settings 는 한 번도 저장하지 않았으면 null (클라이언트 기본값을 쓴다) */
data class StudyRecordsDto(
    val userSettings: SettingsDto?,
    val userProgress: List<ProgressDto>,
    val attempts: List<AttemptDto>,
    val studySessions: List<StudySessionDto>,
)

data class SaveProgressRequest(@field:Size(max = 1000) val userProgress: List<@Valid ProgressDto>)

/** 답안과, 그 답안 때문에 바뀐 진도. 둘을 한 요청으로 받아 한 트랜잭션에 저장한다 */
data class SaveAttemptsRequest(
    @field:Size(min = 1, max = 1000) val attempts: List<@Valid AttemptDto>,
    @field:Size(max = 1000) val userProgress: List<@Valid ProgressDto> = emptyList(),
)

data class ImportRequest(
    /** true: 서버에 이미 있는 내 기록을 지우고 넣는다. false: 기록이 있으면 409 로 거절한다 */
    val replace: Boolean = false,
    @field:Valid val userSettings: SettingsDto?,
    @field:Size(max = 5000) val userProgress: List<@Valid ProgressDto>,
    @field:Size(max = 20000) val studySessions: List<@Valid StudySessionDto>,
)
