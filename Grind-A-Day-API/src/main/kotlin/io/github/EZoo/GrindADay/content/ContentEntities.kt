package io.github.EZoo.GrindADay.content

import jakarta.persistence.*
import java.io.Serializable

// 콘텐츠(읽기 전용) 테이블.
// 테이블은 Flyway(db/migration/V1__schema.sql)가 만들고, Hibernate 는 모양이 맞는지 검사만 한다(ddl-auto=validate).
// 데이터도 Flyway(V2__seed_content.sql, content/build-data.mjs 가 생성)가 넣는다. 앱 코드는 이 테이블을 읽기만 한다.
//
// 이름: DB 는 t_ 접두어 + snake_case(t_collections.part_number), Kotlin 은 접두어 없는 camelCase(Collection.partNumber).
//  @Table(name)·@Column(name) 이 둘을 잇는다. API 응답 필드 이름은 DB 와 별개로 ContentController 의 DTO 가 정한다.
//
// JSON 필드(prompt, answer_key, params, topics)는 PostgreSQL jsonb 컬럼이다.
//  - Kotlin 쪽은 String 그대로 둔다. 서버가 안을 들여다보지 않고 문자열 그대로 내려주기 때문(@JsonRawValue).
//  - PostgreSQL 은 varchar 값을 jsonb 컬럼에 넣으면 거절한다("column is of type jsonb but expression is of type
//    character varying"). JDBC URL 의 stringtype=unspecified 가 문자열을 "타입 미정"으로 보내 DB가 jsonb 로 바꾸게 한다.
//  - jsonb 는 저장할 때 파싱해서 이진 형태로 보관한다. 잘못된 JSON 은 INSERT 단계에서 막히고,
//    공백이 정리되며 객체 키 순서가 바뀔 수 있다(키 길이·사전순). 의미는 같으므로 API 에는 영향이 없다.

/**
 * 단어장 항목: 학습할 영어 표제어 하나.
 * UNIQUE·CHECK 제약은 V1__schema.sql 에만 있다. validate 는 컬럼 이름·타입만 비교하고 제약은 보지 않으므로
 * 여기 다시 적지 않는다 (적어도 DB 에 영향 없음 — 테이블을 만드는 건 Flyway).
 */
@Entity
@Table(name = "t_vocab_entries")
class VocabEntry(
    @Id val id: Long,
    @Column(nullable = false) val lemma: String,
    @Column(name = "part_of_speech", nullable = false) val partOfSpeech: String,
    @Column(name = "meaning_ko", nullable = false) val meaningKo: String,
    @Column(nullable = false) val collocation: String,
    @Column(name = "collocation_ko", nullable = false) val collocationKo: String,
    @Column(nullable = false) val topic: String,
    @Column(name = "tip_ko", nullable = false, columnDefinition = "text") val tipKo: String,
)

/**
 * 단어장 예문 (단어 하나에 여러 개).
 * 외래키를 @ManyToOne VocabEntry 객체가 아니라 id 숫자(vocabEntryId)로 둔다. 다른 연결 엔티티와 같은 방식이다.
 *  - 객체로 두면 예문을 읽을 때 단어도 따라 읽혀(지연 로딩이라도 접근 순간 쿼리) N+1 을 신경 써야 한다.
 *  - 지금은 "단어 목록 + 예문 목록"을 각각 한 번에 읽어 메모리에서 묶으면 충분하다 (ContentController.toItemDtos).
 */
@Entity
@Table(name = "t_vocab_examples")
class VocabExample(
    @Id val id: Long,
    @Column(name = "vocab_entry_id", nullable = false) val vocabEntryId: Long,
    @Column(nullable = false) val type: String,
    @Column(nullable = false, columnDefinition = "text") val sentence: String,
    @Column(name = "sentence_ko", nullable = false, columnDefinition = "text") val sentenceKo: String,
    @Column(nullable = false) val blank: String,
)

@Entity
@Table(name = "t_questions")
class Question(
    @Id val id: Long,
    @Column(nullable = false) val type: String,
    @Column(name = "answer_type", nullable = false) val answerType: String,
    @Column(nullable = false, columnDefinition = "jsonb") val prompt: String,
    @Column(name = "answer_key", nullable = false, columnDefinition = "jsonb") val answerKey: String,
    @Column(nullable = false) val difficulty: Int,
    @Column(nullable = false) val status: String,
    @Column(nullable = false) val version: Int,
)

data class QuestionVocabEntryId(val questionId: Long = 0, val vocabEntryId: Long = 0) : Serializable

@Entity
@Table(name = "t_question_vocab_entries", indexes = [Index(columnList = "vocab_entry_id")])
@IdClass(QuestionVocabEntryId::class)
class QuestionVocabEntry(
    @Id @Column(name = "question_id") val questionId: Long,
    @Id @Column(name = "vocab_entry_id") val vocabEntryId: Long,
)

@Entity
@Table(name = "t_explanations", indexes = [Index(columnList = "question_id")])
class Explanation(
    @Id val id: Long,
    @Column(name = "question_id", nullable = false) val questionId: Long,
    @Column(nullable = false) val type: String,
    @Column(nullable = false, columnDefinition = "text") val body: String,
)

@Entity
@Table(name = "t_study_policies")
class StudyPolicy(
    @Id val id: Long,
    @Column(nullable = false) val name: String,
    @Column(nullable = false) val type: String,
    @Column(nullable = false, columnDefinition = "jsonb") val params: String,
)

@Entity
@Table(name = "t_collections")
class Collection(
    @Id val id: Long,
    @Column(nullable = false) val type: String,
    @Column(name = "part_number", nullable = false) val partNumber: Int,
    @Column(nullable = false) val title: String,
    @Column(nullable = false, columnDefinition = "jsonb") val topics: String,
)

data class CollectionVocabEntryId(val collectionId: Long = 0, val vocabEntryId: Long = 0) : Serializable

@Entity
@Table(name = "t_collection_vocab_entries", indexes = [Index(columnList = "vocab_entry_id")])
@IdClass(CollectionVocabEntryId::class)
class CollectionVocabEntry(
    @Id @Column(name = "collection_id") val collectionId: Long,
    @Id @Column(name = "vocab_entry_id") val vocabEntryId: Long,
    @Column(nullable = false) val position: Int,
)
