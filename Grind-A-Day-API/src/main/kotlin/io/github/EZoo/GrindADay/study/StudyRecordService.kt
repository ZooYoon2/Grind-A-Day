package io.github.EZoo.GrindADay.study

import com.fasterxml.jackson.annotation.JsonInclude
import io.github.EZoo.GrindADay.common.ApiException
import jakarta.persistence.EntityManager
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper

/**
 * 학습 기록 읽기·저장. 이 프로젝트의 첫 Service 다.
 *
 * Service 가 따로 있는 이유: "답안과 진도를 함께 저장" 같은 묶음 규칙이 여기 있다. 컨트롤러는 HTTP 만, Repository 는 SQL 만 안다.
 *
 * @Transactional: 메서드가 끝나면 COMMIT, 예외가 나가면 ROLLBACK. 없으면 SQL 마다 따로 COMMIT 되어
 *  답안은 저장됐는데 진도는 안 바뀐 상태가 남을 수 있다.
 *  Spring 은 이 클래스를 상속한 대리 객체(프록시)로 감싸 트랜잭션을 시작한다. Kotlin 클래스는 기본이 final 이라 상속이 안 되는데,
 *  Gradle 의 plugin.spring 이 @Service 클래스를 자동으로 open 으로 바꿔 준다.
 *
 * userId 는 컨트롤러의 @CurrentUserId 가 넘겨준다. 여기 모든 조회와 저장은 그 사용자의 행만 다룬다.
 */
@Service
class StudyRecordService(
    private val settings: UserSettingsRepository,
    private val progress: UserProgressRepository,
    private val sessions: StudySessionRepository,
    private val attempts: AttemptRepository,
    private val em: EntityManager,
    jsonMapper: JsonMapper,
) {
    // response 컬럼에 "text": null 같은 빈 칸을 남기지 않는다
    private val json: JsonMapper = jsonMapper.rebuild()
        .changeDefaultPropertyInclusion { it.withValueInclusion(JsonInclude.Include.NON_NULL) }.build()

    /** readOnly = true: 읽기만 한다고 알려 Hibernate 가 변경 감지를 건너뛴다. 네 번의 SELECT 가 한 트랜잭션에 묶인다 */
    @Transactional(readOnly = true)
    fun load(userId: Long) = StudyRecordsDto(
        userSettings = settings.findById(userId).map { it.toDto() }.orElse(null),
        userProgress = progress.findByUserIdOrderByVocabEntryId(userId).map { it.toDto() },
        attempts = attempts.findByUserIdOrderByCreatedAt(userId).map { it.toDto() },
        studySessions = sessions.findByUserIdOrderByStartedAt(userId).map { it.toDto() },
    )

    @Transactional
    fun saveSettings(userId: Long, dto: SettingsDto) {
        settings.save(dto.toEntity(userId))   // save: 같은 기본키가 있으면 UPDATE, 없으면 INSERT
    }

    @Transactional
    fun saveProgress(userId: Long, rows: List<ProgressDto>) = upsertProgress(userId, rows)

    /**
     * 답안 저장 + 그 답안으로 바뀐 진도 저장.
     * 클라이언트는 응답을 못 받으면 같은 요청을 다시 보낸다. 이미 있는 답안 id 는 건너뛰므로 몇 번을 보내도 결과가 같다(멱등).
     */
    @Transactional
    fun saveAttempts(userId: Long, request: SaveAttemptsRequest) {
        val existing = attempts.findExistingIds(userId, request.attempts.map { it.id })
        // persist = 무조건 INSERT. save() 는 "이미 있나?" SELECT 를 행마다 먼저 한다 (id 를 우리가 정하므로 Spring 이 새 행인지 모른다)
        request.attempts.filter { it.id !in existing }.distinctBy { it.id }.forEach { em.persist(it.toEntity(userId)) }
        upsertProgress(userId, request.userProgress)
    }

    @Transactional
    fun saveSession(userId: Long, dto: StudySessionDto) {
        val found = sessions.findById(dto.id).orElse(null)
        when {
            found == null -> em.persist(dto.toEntity(userId))
            // 남의 세션이면 "있지만 네 것이 아니다"가 아니라 "없다"고 답한다. 존재 여부도 알려 주지 않는다
            found.userId != userId -> throw ApiException(HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND", "학습 세션을 찾을 수 없습니다.")
            else -> found.apply {
                endedAt = dto.endedAt; newCount = dto.newCount; reviewCount = dto.reviewCount
            }
        }
    }

    /** 브라우저 기록이나 백업 파일 옮기기. 답안은 양이 많아 이 다음에 saveAttempts 로 나눠 받는다 */
    @Transactional
    fun import(userId: Long, request: ImportRequest) {
        if (progress.existsByUserId(userId) || attempts.existsByUserId(userId)) {
            if (!request.replace) {
                throw ApiException(HttpStatus.CONFLICT, "RECORDS_EXIST", "이미 저장된 학습 기록이 있습니다.")
            }
        }
        deleteRecords(userId)
        request.userSettings?.let { settings.save(it.toEntity(userId)) }
        request.studySessions.forEach { em.persist(it.toEntity(userId)) }
        upsertProgress(userId, request.userProgress)
    }

    @Transactional
    fun reset(userId: Long) = deleteRecords(userId)

    /** 답안이 세션을 가리키므로(FK) 답안부터 지운다. 설정은 남긴다 */
    private fun deleteRecords(userId: Long) {
        attempts.deleteAllOf(userId)
        sessions.deleteAllOf(userId)
        progress.deleteAllOf(userId)
    }

    /**
     * 진도는 "더 나중에 복습한 쪽"이 이긴다. 두 기기를 쓰다가 한 기기의 옛 요청이 뒤늦게 도착해도 새 진도를 덮어쓰지 않는다.
     */
    private fun isOlder(dto: ProgressDto, row: UserProgress): Boolean {
        val saved = row.lastReviewedAt ?: return false
        val sent = dto.state.lastReviewedAt ?: return true
        return sent < saved
    }

    private fun upsertProgress(userId: Long, rows: List<ProgressDto>) {
        if (rows.isEmpty()) return
        val byItem = rows.associateBy { it.itemId }
        val found = progress.findByUserIdAndVocabEntryIdIn(userId, byItem.keys.toList()).associateBy { it.vocabEntryId }
        for ((itemId, dto) in byItem) {
            val row = found[itemId]
            when {
                row == null -> em.persist(dto.toEntity(userId))
                !isOlder(dto, row) -> dto.copyTo(row)   // 읽어 온 행은 값만 바꾸면 UPDATE 된다
            }
        }
    }

    // ── 엔티티 ↔ DTO ──
    private fun UserSettings.toDto() = SettingsDto(
        timezone, dayStartHour, dailyNewLimit, reviewCap, backlogStop, noNewWeekday, leechThreshold, leechDailyCap, ttsRate, autoAdvanceCorrect,
    )
    private fun SettingsDto.toEntity(userId: Long) = UserSettings(
        userId, timezone, dayStartHour, dailyNewLimit, reviewCap, backlogStop, noNewWeekday, leechThreshold, leechDailyCap, ttsRate, autoAdvanceCorrect,
    )

    private fun UserProgress.toDto() = ProgressDto(
        itemId = vocabEntryId, policyId = policyId, status = status, dueDate = dueDate,
        state = ProgressStateDto(
            cardState, stage, introducedOn, lastReviewedAt, graduatedOn, masteredOn, reviewCount, lapseCount, isLeech,
        ),
    )
    private fun ProgressDto.toEntity(userId: Long) = UserProgress(
        userId = userId, vocabEntryId = itemId, policyId = policyId, status = status, dueDate = dueDate,
        cardState = state.cardState, stage = state.stage, introducedOn = state.introducedOn,
        lastReviewedAt = state.lastReviewedAt, graduatedOn = state.graduatedOn, masteredOn = state.masteredOn,
        reviewCount = state.reviewCount, lapseCount = state.lapseCount, isLeech = state.isLeech,
    )
    private fun ProgressDto.copyTo(row: UserProgress) {
        row.policyId = policyId; row.status = status; row.dueDate = dueDate
        row.cardState = state.cardState; row.stage = state.stage; row.introducedOn = state.introducedOn
        row.lastReviewedAt = state.lastReviewedAt; row.graduatedOn = state.graduatedOn; row.masteredOn = state.masteredOn
        row.reviewCount = state.reviewCount; row.lapseCount = state.lapseCount; row.isLeech = state.isLeech
    }

    private fun StudySession.toDto() = StudySessionDto(id, studyDate, startedAt, endedAt, newCount, reviewCount)
    private fun StudySessionDto.toEntity(userId: Long) =
        StudySession(id, userId, studyDate, startedAt, endedAt, newCount, reviewCount)

    private fun Attempt.toDto() = AttemptDto(
        id = id, questionId = questionId, sessionId = sessionId, outcome = outcome, score = score,
        response = json.readValue(response, AttemptResponseDto::class.java),
        gradeDetail = GradeDetailDto(stageBefore, stageAfter, isRetry, studyDate, targetWordHit),
        responseMs = responseMs, createdAt = createdAt,
    )
    private fun AttemptDto.toEntity(userId: Long) = Attempt(
        id = id, userId = userId, questionId = questionId, sessionId = sessionId, outcome = outcome, score = score,
        response = json.writeValueAsString(response), responseMs = responseMs,
        stageBefore = gradeDetail.stageBefore, stageAfter = gradeDetail.stageAfter, isRetry = gradeDetail.isRetry,
        targetWordHit = gradeDetail.targetWordHit, studyDate = gradeDetail.studyDate, createdAt = createdAt,
    )
}
