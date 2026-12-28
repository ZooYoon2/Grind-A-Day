package io.github.EZoo.GrindADay.user

import jakarta.persistence.*
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant

/**
 * 사용자. id 는 DB 가 붙인다(IDENTITY). 저장 전에는 0 이고, INSERT 뒤에 Hibernate 가 실제 번호를 채워 준다.
 * 그래서 val 이 아니라 var 이다. 콘텐츠 엔티티는 읽기만 하므로 모두 val 이었다.
 */
@Entity
@Table(name = "t_users")
class User(
    @Column(name = "display_name", nullable = false) var displayName: String,
    @Column(name = "created_at", nullable = false) val createdAt: Instant = Instant.now(),
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long = 0,
)

interface UserRepository : JpaRepository<User, Long>
