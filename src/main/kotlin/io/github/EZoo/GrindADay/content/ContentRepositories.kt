package io.github.EZoo.GrindADay.content

import org.springframework.data.jpa.repository.JpaRepository

interface ItemRepository : JpaRepository<Item, Long>
interface QuestionRepository : JpaRepository<Question, Long>
interface QuestionItemRepository : JpaRepository<QuestionItem, QuestionItemId>
interface ExplanationRepository : JpaRepository<Explanation, Long>
interface StudyPolicyRepository : JpaRepository<StudyPolicy, Long>
interface CollectionRepository : JpaRepository<Collection, Long>
interface CollectionItemRepository : JpaRepository<CollectionItem, CollectionItemId> {
    fun findByCollectionIdOrderByPosition(collectionId: Long): List<CollectionItem>
}
