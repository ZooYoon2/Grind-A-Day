package io.github.EZoo.GrindADay.content

import jakarta.persistence.*
import java.io.Serializable

// 콘텐츠(읽기 전용) 테이블. 프론트 types.ts 의 Dataset 과 같은 모양이다.
// 테이블은 Flyway(db/migration/V1__content_tables.sql)가 만들고, Hibernate 는 모양이 맞는지 검사만 한다(ddl-auto=validate).
//
// JSON 필드(note, prompt, answer_key, params, topics)는 PostgreSQL jsonb 컬럼이다.
//  - Kotlin 쪽은 String 그대로 둔다. 서버가 안을 들여다보지 않고 문자열 그대로 내려주기 때문(@JsonRawValue).
//  - PostgreSQL 은 varchar 값을 jsonb 컬럼에 넣으면 거절한다("column is of type jsonb but expression is of type
//    character varying"). JDBC URL 의 stringtype=unspecified 가 문자열을 "타입 미정"으로 보내 DB가 jsonb 로 바꾸게 한다.
//  - jsonb 는 저장할 때 파싱해서 이진 형태로 보관한다. 잘못된 JSON 은 INSERT 단계에서 막히고,
//    공백이 정리되며 객체 키 순서가 바뀔 수 있다(키 길이·사전순). 의미는 같으므로 API 에는 영향이 없다.

@Entity
@Table(name = "items")
class Item(
    @Id val id: Long,
    @Column(name = "item_type", nullable = false) val itemType: String,
    @Column(nullable = false) val title: String,
    @Column(nullable = false, columnDefinition = "jsonb") val note: String,
)

@Entity
@Table(name = "questions")
class Question(
    @Id val id: Long,
    @Column(nullable = false) val format: String,
    @Column(name = "answer_type", nullable = false) val answerType: String,
    @Column(nullable = false, columnDefinition = "jsonb") val prompt: String,
    @Column(name = "answer_key", nullable = false, columnDefinition = "jsonb") val answerKey: String,
    @Column(nullable = false) val difficulty: Int,
    @Column(nullable = false) val status: String,
    @Column(nullable = false) val version: Int,
)

data class QuestionItemId(val questionId: Long = 0, val itemId: Long = 0) : Serializable

@Entity
@Table(name = "question_items", indexes = [Index(columnList = "item_id")])
@IdClass(QuestionItemId::class)
class QuestionItem(
    @Id @Column(name = "question_id") val questionId: Long,
    @Id @Column(name = "item_id") val itemId: Long,
    @Column(nullable = false) val role: String,
)

@Entity
@Table(name = "explanations", indexes = [Index(columnList = "question_id")])
class Explanation(
    @Id val id: Long,
    @Column(name = "question_id", nullable = false) val questionId: Long,
    @Column(nullable = false) val kind: String,
    val target: String?,
    @Column(nullable = false, columnDefinition = "text") val body: String,
    @Column(name = "reveal_when", nullable = false) val revealWhen: String,
)

@Entity
@Table(name = "study_policies")
class StudyPolicy(
    @Id val id: Long,
    @Column(nullable = false) val name: String,
    @Column(name = "policy_type", nullable = false) val policyType: String,
    @Column(nullable = false, columnDefinition = "jsonb") val params: String,
)

@Entity
@Table(name = "collections")
class Collection(
    @Id val id: Long,
    @Column(nullable = false) val type: String,
    @Column(name = "day_no", nullable = false) val dayNo: Int,
    @Column(nullable = false) val title: String,
    @Column(nullable = false, columnDefinition = "jsonb") val topics: String,
)

data class CollectionItemId(val collectionId: Long = 0, val itemId: Long = 0) : Serializable

@Entity
@Table(name = "collection_items", indexes = [Index(columnList = "item_id")])
@IdClass(CollectionItemId::class)
class CollectionItem(
    @Id @Column(name = "collection_id") val collectionId: Long,
    @Id @Column(name = "item_id") val itemId: Long,
    @Column(nullable = false) val position: Int,
)
