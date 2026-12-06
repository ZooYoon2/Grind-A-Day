package io.github.EZoo.GrindADay.content

import jakarta.persistence.EntityManager
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.SmartInitializingSingleton
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper

/**
 * 기동 시 classpath:seed/ 아래 JSON (node content/build-data.mjs 결과)을 DB에 넣는다. items 가 비어 있을 때만.
 * PostgreSQL 은 재시작해도 데이터가 남으므로, 두 번째 기동부터는 건너뛴다.
 * (주의) 그래서 시드 JSON 을 고쳐도 기존 DB 에는 반영되지 않는다 → 지금은 docker compose down -v 로 DB를 비우고 다시 띄운다.
 * 웹 서버가 열리기 전(빈 초기화 직후)에 끝나서, 시드 도중의 빈 응답이 나가지 않는다.
 * id 가 정해진 행이라 saveAll(=merge, 행마다 SELECT) 대신 persist 로 넣는다.
 */
@Component
class ContentSeeder(
    private val em: EntityManager,
    private val mapper: ObjectMapper,
    private val items: ItemRepository,
    private val tx: TransactionTemplate,
) : SmartInitializingSingleton {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun afterSingletonsInstantiated() {
        tx.executeWithoutResult { seedAll() }
    }

    private fun seedAll() {
        if (items.count() > 0) return
        val started = System.currentTimeMillis()

        seed("items.json") { Item(it.long("id"), it.str("item_type"), it.str("title"), it.json("note")) }
        seed("questions.json") {
            Question(
                it.long("id"), it.str("format"), it.str("answer_type"), it.json("prompt"), it.json("answer_key"),
                it.int("difficulty"), it.str("status"), it.int("version"),
            )
        }
        seed("question_items.json") { QuestionItem(it.long("question_id"), it.long("item_id"), it.str("role")) }
        seed("explanations.json") {
            Explanation(
                it.long("id"), it.long("question_id"), it.str("kind"), it.strOrNull("target"),
                it.str("body"), it.str("reveal_when"),
            )
        }
        seed("study_policies.json") { StudyPolicy(it.long("id"), it.str("name"), it.str("policy_type"), it.json("params")) }
        seed("collections.json") {
            Collection(it.long("id"), it.str("type"), it.int("day_no"), it.str("title"), it.json("topics"))
        }
        seed("collection_items.json") { CollectionItem(it.long("collection_id"), it.long("item_id"), it.int("position")) }

        log.info("콘텐츠 시드 완료 ({} ms)", System.currentTimeMillis() - started)
    }

    private fun seed(file: String, toEntity: (JsonNode) -> Any) {
        val root = ClassPathResource("seed/$file").inputStream.use { mapper.readTree(it) }
        root.forEachIndexed { i, node ->
            em.persist(toEntity(node))
            if (i % BATCH == BATCH - 1) { em.flush(); em.clear() }
        }
        em.flush(); em.clear()
        log.info("seed {}: {}행", file, root.size())
    }

    private fun JsonNode.req(f: String): JsonNode =
        get(f)?.takeUnless { it.isNull } ?: error("시드 필드 누락: $f in $this")
    private fun JsonNode.long(f: String) = req(f).asLong()
    private fun JsonNode.int(f: String) = req(f).asInt()
    private fun JsonNode.str(f: String) = req(f).asString()
    private fun JsonNode.strOrNull(f: String) = get(f)?.takeUnless { it.isNull }?.asString()
    private fun JsonNode.json(f: String) = req(f).toString()

    companion object { const val BATCH = 500 }
}
