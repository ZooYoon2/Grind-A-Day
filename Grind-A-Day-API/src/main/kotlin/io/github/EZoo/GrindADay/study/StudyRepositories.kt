package io.github.EZoo.GrindADay.study

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.util.UUID

// 조회 메서드에는 모두 userId 조건이 있다. 빠뜨리면 다른 사람의 기록까지 나온다.
//
// @Modifying + @Query("delete …"): DELETE 문 한 번으로 지운다.
//  이름으로 만드는 deleteByUserId 는 행을 전부 읽어 온 뒤 하나씩 지우므로 답안이 수천 개면 느리다.
//  flush/clear: 메모리(영속성 컨텍스트)에 남은 엔티티와 DB 가 어긋나지 않게, 지우기 전에 내보내고 지운 뒤 비운다.

interface UserSettingsRepository : JpaRepository<UserSettings, Long>

interface UserProgressRepository : JpaRepository<UserProgress, UserProgressId> {
    fun findByUserIdOrderByVocabEntryId(userId: Long): List<UserProgress>
    fun findByUserIdAndVocabEntryIdIn(userId: Long, vocabEntryIds: List<Long>): List<UserProgress>
    fun existsByUserId(userId: Long): Boolean

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from UserProgress p where p.userId = :userId")
    fun deleteAllOf(userId: Long)
}

interface StudySessionRepository : JpaRepository<StudySession, UUID> {
    fun findByUserIdOrderByStartedAt(userId: Long): List<StudySession>

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StudySession s where s.userId = :userId")
    fun deleteAllOf(userId: Long)
}

interface AttemptRepository : JpaRepository<Attempt, UUID> {
    fun findByUserIdOrderByCreatedAt(userId: Long): List<Attempt>
    fun existsByUserId(userId: Long): Boolean

    @Query("select a.id from Attempt a where a.userId = :userId and a.id in :ids")
    fun findExistingIds(userId: Long, ids: List<UUID>): Set<UUID>

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Attempt a where a.userId = :userId")
    fun deleteAllOf(userId: Long)
}
