package io.github.EZoo.GrindADay.content

import com.fasterxml.jackson.annotation.JsonRawValue
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

// 응답 JSON 은 전역 SNAKE_CASE (application.properties). JSON 컬럼은 @JsonRawValue 로 문자열 그대로 내보낸다.
//
// API 응답 필드 이름은 DB 이름과 따로 간다. 2026-12-05 DB 이름을 정리했지만(items → t_vocab_entries, title → lemma …)
// 응답은 예전 이름(items, item_id, title, format …)을 유지해서 웹 클라이언트를 바꾸지 않았다. (decisions.md D-008)
// DB 에서 지운 컬럼(item_type, role, target, reveal_when)은 모든 행이 같은 값이었으므로 그 값을 고정으로 채운다.
//
// 단어장 note: DB 에서는 컬럼(t_vocab_entries) + 자식 테이블(t_vocab_examples)로 나눴지만(D-009),
// 응답은 예전 jsonb 시절의 note 객체 모양 그대로 조립한다. category·level 은 DB 에서 지웠고 모든 단어가
// basic·1 이었으므로 고정값으로 채운다 (웹 types.ts 의 VocabNote 에 남아 있음. 화면에서는 쓰지 않음).
data class ItemDto(val id: Long, val itemType: String, val title: String, val note: VocabNoteDto)
data class VocabNoteDto(
    val pos: String, val meaningKo: String, val collocation: String, val collocationKo: String,
    val examples: List<VocabExampleDto>, val tipKo: String, val category: String, val level: Int, val topic: String,
)
data class VocabExampleDto(val role: String, val en: String, val ko: String, val blank: String)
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
data class CollectionDto(val id: Long, val type: String, val partNo: Int, val title: String, @get:JsonRawValue val topics: String)
data class CollectionItemDto(val collectionId: Long, val itemId: Long, val position: Int)
// counts 는 매번 DB 에서 센다. 예전의 schema_version·generated_at 은 seed/meta.json 파일에만 있던 값이라 파일과 함께 없앴다.
data class MetaDto(val counts: Map<String, Long>)

fun VocabEntry.toDto(examples: List<VocabExample>) = ItemDto(
    id, itemType = "vocab", title = lemma,
    note = VocabNoteDto(
        pos = partOfSpeech, meaningKo = meaningKo, collocation = collocation, collocationKo = collocationKo,
        examples = examples.map { VocabExampleDto(role = it.type, en = it.sentence, ko = it.sentenceKo, blank = it.blank) },
        tipKo = tipKo, category = "basic", level = 1, topic = topic,
    ),
)
fun Question.toDto() = QuestionDto(id, type, answerType, prompt, answerKey, difficulty, status, version)
fun QuestionVocabEntry.toDto() = QuestionItemDto(questionId, itemId = vocabEntryId, role = "tests")
fun Explanation.toDto() = ExplanationDto(id, questionId, kind = type, target = null, body = body, revealWhen = "after_attempt")
fun StudyPolicy.toDto() = StudyPolicyDto(id, name, type, params)
fun Collection.toDto() = CollectionDto(id, type, partNumber, title, topics)
fun CollectionVocabEntry.toDto() = CollectionItemDto(collectionId, itemId = vocabEntryId, position = position)

@RestController
@RequestMapping("/api")
class ContentController(
    private val vocabEntries: VocabEntryRepository,
    private val vocabExamples: VocabExampleRepository,
    private val questions: QuestionRepository,
    private val questionVocabEntries: QuestionVocabEntryRepository,
    private val explanations: ExplanationRepository,
    private val policies: StudyPolicyRepository,
    private val collections: CollectionRepository,
    private val collectionVocabEntries: CollectionVocabEntryRepository,
) {
    private val byId = Sort.by("id")

    @GetMapping("/items")
    fun items() = toItemDtos(vocabEntries.findAll(byId))

    @GetMapping("/items/{id}")
    fun item(@PathVariable id: Long) = toItemDtos(listOf(vocabEntries.findById(id).orElseThrow(::notFound))).single()

    /**
     * 단어 목록에 예문을 붙여 응답 DTO 로 만든다. 쿼리는 단어 수와 상관없이 1번 (+ 단어 목록 1번).
     * 단어마다 예문을 따로 조회하면 900개 목록에 쿼리 901번 = N+1 문제. 여기서는 IN 절로 한꺼번에 읽고
     * groupBy 로 "단어 id → 예문 목록" 지도를 만들어 메모리에서 짝을 맞춘다.
     */
    private fun toItemDtos(entries: List<VocabEntry>): List<ItemDto> {
        val examplesByEntry = vocabExamples.findByVocabEntryIdInOrderById(entries.map { it.id }).groupBy { it.vocabEntryId }
        return entries.map { it.toDto(examplesByEntry[it.id].orEmpty()) }
    }

    @GetMapping("/questions")
    fun questions() = questions.findAll(byId).map { it.toDto() }

    @GetMapping("/questions/{id}")
    fun question(@PathVariable id: Long) = questions.findById(id).orElseThrow(::notFound).toDto()

    // Sort 에는 DB 컬럼 이름이 아니라 엔티티 속성 이름(vocabEntryId)을 쓴다.
    @GetMapping("/question-items")
    fun questionItems() = questionVocabEntries.findAll(Sort.by("questionId", "vocabEntryId")).map { it.toDto() }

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
        val ids = collectionVocabEntries.findByCollectionIdOrderByPosition(id).map { it.vocabEntryId }
        val found = vocabEntries.findAllById(ids).associateBy { it.id }
        return toItemDtos(ids.mapNotNull { found[it] })   // Part 안의 순서(position) 유지
    }

    @GetMapping("/collection-items")
    fun collectionItems() = collectionVocabEntries.findAll(Sort.by("collectionId", "position")).map { it.toDto() }

    // 웹 설정 화면의 "단어 N개" 표시용. 헬스체크는 DB 를 안 거치는 /api/health (common/HealthController.kt) 가 맡는다.
    @GetMapping("/meta")
    fun meta() = MetaDto(
        counts = mapOf(
            "items" to vocabEntries.count(),
            "questions" to questions.count(),
            "explanations" to explanations.count(),
            "parts" to collections.count(),
        ),
    )

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
