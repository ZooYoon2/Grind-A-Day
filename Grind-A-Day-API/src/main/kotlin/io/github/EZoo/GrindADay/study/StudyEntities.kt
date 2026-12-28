package io.github.EZoo.GrindADay.study

import jakarta.persistence.*
import java.io.Serializable
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

// 사용자 학습 기록 테이블 (V3__user_tables.sql). 콘텐츠 엔티티와 달리 앱이 쓰기도 하므로 바뀌는 값은 var 이다.
// 트랜잭션 안에서 읽어 온 엔티티의 var 를 바꾸면, 끝날 때 Hibernate 가 달라진 행만 UPDATE 한다(변경 감지, dirty checking).

@Entity
@Table(name = "t_user_settings")
class UserSettings(
    @Id @Column(name = "user_id") val userId: Long,
    @Column(nullable = false) var timezone: String,
    @Column(name = "day_start_hour", nullable = false) var dayStartHour: Int,
    @Column(name = "daily_new_limit", nullable = false) var dailyNewLimit: Int,
    @Column(name = "review_cap", nullable = false) var reviewCap: Int,
    @Column(name = "backlog_stop", nullable = false) var backlogStop: Int,
    @Column(name = "no_new_weekday") var noNewWeekday: Int?,
    @Column(name = "leech_threshold", nullable = false) var leechThreshold: Int,
    @Column(name = "leech_daily_cap", nullable = false) var leechDailyCap: Int,
    @Column(name = "tts_rate", nullable = false) var ttsRate: Double,
    @Column(name = "auto_advance_correct", nullable = false) var autoAdvanceCorrect: Boolean,
)

/** 복합 기본키 (사용자, 단어). @IdClass 는 equals/hashCode 가 필요해서 data class 로 만든다 (엔티티 자체는 data class 로 만들지 않는다) */
data class UserProgressId(val userId: Long = 0, val vocabEntryId: Long = 0) : Serializable

@Entity
@Table(name = "t_user_progress")
@IdClass(UserProgressId::class)
class UserProgress(
    @Id @Column(name = "user_id") val userId: Long,
    @Id @Column(name = "vocab_entry_id") val vocabEntryId: Long,
    @Column(name = "policy_id", nullable = false) var policyId: Long,
    @Column(nullable = false) var status: String,
    @Column(name = "due_date") var dueDate: LocalDate?,
    @Column(name = "card_state", nullable = false) var cardState: String,
    @Column(nullable = false) var stage: Int,
    @Column(name = "introduced_on", nullable = false) var introducedOn: LocalDate,
    @Column(name = "last_reviewed_at") var lastReviewedAt: Instant?,
    @Column(name = "graduated_on") var graduatedOn: LocalDate?,
    @Column(name = "mastered_on") var masteredOn: LocalDate?,
    @Column(name = "review_count", nullable = false) var reviewCount: Int,
    @Column(name = "lapse_count", nullable = false) var lapseCount: Int,
    @Column(name = "is_leech", nullable = false) var isLeech: Boolean,
)

@Entity
@Table(name = "t_study_sessions")
class StudySession(
    @Id val id: UUID,
    @Column(name = "user_id", nullable = false) val userId: Long,
    @Column(name = "study_date", nullable = false) var studyDate: LocalDate,
    @Column(name = "started_at", nullable = false) var startedAt: Instant,
    @Column(name = "ended_at") var endedAt: Instant?,
    @Column(name = "new_count", nullable = false) var newCount: Int,
    @Column(name = "review_count", nullable = false) var reviewCount: Int,
)

/** 답안은 쌓기만 하고 고치지 않으므로 모두 val */
@Entity
@Table(name = "t_attempts")
class Attempt(
    @Id val id: UUID,
    @Column(name = "user_id", nullable = false) val userId: Long,
    @Column(name = "question_id", nullable = false) val questionId: Long,
    @Column(name = "session_id") val sessionId: UUID?,
    @Column(nullable = false) val outcome: String,
    val score: Double?,
    @Column(nullable = false, columnDefinition = "jsonb") val response: String,
    @Column(name = "response_ms", nullable = false) val responseMs: Int,
    @Column(name = "stage_before", nullable = false) val stageBefore: Int,
    @Column(name = "stage_after") val stageAfter: Int?,
    @Column(name = "is_retry", nullable = false) val isRetry: Boolean,
    @Column(name = "target_word_hit") val targetWordHit: Boolean?,
    @Column(name = "study_date", nullable = false) val studyDate: LocalDate,
    @Column(name = "created_at", nullable = false) val createdAt: Instant,
)
