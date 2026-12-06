package io.github.EZoo.GrindADay.content

import com.fasterxml.jackson.annotation.JsonRawValue
import org.springframework.core.io.ClassPathResource
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import tools.jackson.databind.ObjectMapper

// 응답 JSON 은 전역 SNAKE_CASE (application.properties). JSON 컬럼은 @JsonRawValue 로 문자열 그대로 내보낸다.
data class ItemDto(val id: Long, val itemType: String, val title: String, @get:JsonRawValue val note: String)
data class QuestionDto(
    val id: Long, val format: String, val answerType: String,
    @get:JsonRawValue val prompt: String, @get:JsonRawValue val answerKey: String,
    val difficulty: Int, val status: String, val version: Int,
)
data class QuestionItemDto(val questionId: Long, val itemId: Long, val role: String)
data class ExplanationDto(
    val id: Long, val questionId: Long, val kind: String, val target: String?, val body: String, val revealWhen: String,
)
data class StudyPolicyDto(val id: Long, val name: String, val policyType: String, @get:JsonRawValue val params: String)
data class CollectionDto(val id: Long, val type: String, val dayNo: Int, val title: String, @get:JsonRawValue val topics: String)
data class CollectionItemDto(val collectionId: Long, val itemId: Long, val position: Int)
data class MetaDto(val schemaVersion: Int, val generatedAt: String, val counts: Map<String, Long>)

fun Item.toDto() = ItemDto(id, itemType, title, note)
fun Question.toDto() = QuestionDto(id, format, answerType, prompt, answerKey, difficulty, status, version)
fun QuestionItem.toDto() = QuestionItemDto(questionId, itemId, role)
fun Explanation.toDto() = ExplanationDto(id, questionId, kind, target, body, revealWhen)
fun StudyPolicy.toDto() = StudyPolicyDto(id, name, policyType, params)
fun Collection.toDto() = CollectionDto(id, type, dayNo, title, topics)
fun CollectionItem.toDto() = CollectionItemDto(collectionId, itemId, position)

@RestController
@RequestMapping("/api")
class ContentController(
    private val items: ItemRepository,
    private val questions: QuestionRepository,
    private val questionItems: QuestionItemRepository,
    private val explanations: ExplanationRepository,
    private val policies: StudyPolicyRepository,
    private val collections: CollectionRepository,
    private val collectionItems: CollectionItemRepository,
    mapper: ObjectMapper,
) {
    private val byId = Sort.by("id")
    private val seedMeta = ClassPathResource("seed/meta.json").inputStream.use { mapper.readTree(it) }

    @GetMapping("/items")
    fun items() = items.findAll(byId).map { it.toDto() }

    @GetMapping("/items/{id}")
    fun item(@PathVariable id: Long) = items.findById(id).orElseThrow(::notFound).toDto()

    @GetMapping("/questions")
    fun questions() = questions.findAll(byId).map { it.toDto() }

    @GetMapping("/questions/{id}")
    fun question(@PathVariable id: Long) = questions.findById(id).orElseThrow(::notFound).toDto()

    @GetMapping("/question-items")
    fun questionItems() = questionItems.findAll(Sort.by("questionId", "itemId")).map { it.toDto() }

    @GetMapping("/explanations")
    fun explanations() = explanations.findAll(byId).map { it.toDto() }

    @GetMapping("/study-policies")
    fun policies() = policies.findAll(byId).map { it.toDto() }

    @GetMapping("/collections")
    fun collections() = collections.findAll(byId).map { it.toDto() }

    @GetMapping("/collections/{id}")
    fun collection(@PathVariable id: Long) = collections.findById(id).orElseThrow(::notFound).toDto()

    @GetMapping("/collections/{id}/items")
    fun collectionItemsOf(@PathVariable id: Long): List<ItemDto> {
        val ids = collectionItems.findByCollectionIdOrderByPosition(id).map { it.itemId }
        val found = items.findAllById(ids).associateBy { it.id }
        return ids.mapNotNull { found[it]?.toDto() }
    }

    @GetMapping("/collection-items")
    fun collectionItems() = collectionItems.findAll(Sort.by("collectionId", "position")).map { it.toDto() }

    @GetMapping("/meta")
    fun meta() = MetaDto(
        schemaVersion = seedMeta.get("schema_version").asInt(),
        generatedAt = seedMeta.get("generated_at").asString(),
        counts = mapOf(
            "items" to items.count(),
            "questions" to questions.count(),
            "explanations" to explanations.count(),
            "days" to collections.count(),
        ),
    )

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
