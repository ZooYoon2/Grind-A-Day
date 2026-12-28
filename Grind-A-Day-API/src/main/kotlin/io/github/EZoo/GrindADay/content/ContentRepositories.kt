package io.github.EZoo.GrindADay.content

import org.springframework.data.jpa.repository.JpaRepository

interface VocabEntryRepository : JpaRepository<VocabEntry, Long>
interface VocabExampleRepository : JpaRepository<VocabExample, Long> {
    // 메서드 이름으로 쿼리를 만든다: WHERE vocab_entry_id IN (...) ORDER BY id
    //  In = IN 절, OrderById = 정렬. 단어 여러 개의 예문을 쿼리 한 번에 가져온다
    //  (매개변수를 Collection<Long> 으로 쓰면 같은 패키지의 엔티티 Collection(Part 묶음)으로 읽혀서 List 로 둔다)
    fun findByVocabEntryIdInOrderById(vocabEntryIds: List<Long>): List<VocabExample>
}
interface QuestionRepository : JpaRepository<Question, Long>
interface QuestionVocabEntryRepository : JpaRepository<QuestionVocabEntry, QuestionVocabEntryId>
interface ExplanationRepository : JpaRepository<Explanation, Long>
interface StudyPolicyRepository : JpaRepository<StudyPolicy, Long>
interface CollectionRepository : JpaRepository<Collection, Long>
interface CollectionVocabEntryRepository : JpaRepository<CollectionVocabEntry, CollectionVocabEntryId> {
    fun findByCollectionIdOrderByPosition(collectionId: Long): List<CollectionVocabEntry>
}
