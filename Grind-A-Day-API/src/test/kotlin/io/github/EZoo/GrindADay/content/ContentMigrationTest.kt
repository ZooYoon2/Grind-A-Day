package io.github.EZoo.GrindADay.content

import io.github.EZoo.GrindADay.TestcontainersConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.testcontainers.junit.jupiter.Testcontainers

/**
 * 빈 PostgreSQL(Testcontainers)에서 앱을 띄우면 Flyway 가 V1(테이블) → V2(데이터) → … 를 실행한다.
 * 그 결과가 API 로 제대로 나오는지 본다.
 *
 * jsonPath("$.counts.items"): 응답 JSON 안의 값을 경로로 꺼내 비교한다. $ = 응답 전체.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
@Testcontainers(disabledWithoutDocker = true)
class ContentMigrationTest(@Autowired val mvc: MockMvc, @Autowired val jdbc: JdbcTemplate) {

    @Test
    fun `V2 마이그레이션으로 콘텐츠가 모두 들어간다`() {
        mvc.get("/api/meta").andExpect {
            status { isOk() }
            jsonPath("$.counts.items") { value(900) }
            jsonPath("$.counts.questions") { value(8100) }
            jsonPath("$.counts.explanations") { value(6300) }
            jsonPath("$.counts.parts") { value(30) }
            // meta.json 과 함께 없앤 필드가 다시 나오지 않는지
            jsonPath("$.generated_at") { doesNotExist() }
        }
    }

    @Test
    fun `jsonb 컬럼이 문자열이 아니라 JSON 객체로 나온다`() {
        // SQL 리터럴('...'::jsonb)로 넣은 값이 @JsonRawValue 를 거쳐 객체 그대로 응답되는지
        mvc.get("/api/items/1").andExpect {
            status { isOk() }
            jsonPath("$.title") { value("go") }
            jsonPath("$.note.meaning_ko") { value("가다") }
            jsonPath("$.note.examples.length()") { value(2) }
        }
        mvc.get("/api/questions/11").andExpect {
            status { isOk() }
            jsonPath("$.format") { value("mc_en_ko") }
            jsonPath("$.prompt.choices.A") { exists() }
        }
    }

    @Test
    fun `DB 이름이 바뀌어도 API 응답 필드 이름은 그대로다`() {
        // DB: t_vocab_entries.lemma / t_questions.type / t_collections.part_number, 지운 컬럼 item_type·role·target·reveal_when
        // API: 웹 클라이언트가 쓰는 예전 이름과 값을 DTO 가 유지해야 한다 (decisions.md D-008)
        mvc.get("/api/items/1").andExpect {
            jsonPath("$.item_type") { value("vocab") }
            jsonPath("$.lemma") { doesNotExist() }
        }
        mvc.get("/api/question-items").andExpect {
            jsonPath("$[0].item_id") { value(1) }
            jsonPath("$[0].role") { value("tests") }
        }
        mvc.get("/api/explanations").andExpect {
            jsonPath("$[0].kind") { value("summary") }
            jsonPath("$[0].reveal_when") { value("after_attempt") }
        }
        mvc.get("/api/study-policies").andExpect {
            jsonPath("$[0].policy_type") { value("srs_stage") }
        }
        mvc.get("/api/collections/1").andExpect {
            jsonPath("$.part_no") { value(1) }
        }
        mvc.get("/api/collection-items").andExpect {
            jsonPath("$[0].item_id") { value(1) }
        }
    }

    @Test
    fun `단어 묶음 이름이 모두 Part 로 바뀐다`() {
        // V2 가 넣은 'Day N' 을 V4 가 바꾼다. 주제는 그대로여야 한다 (decisions.md D-013)
        mvc.get("/api/collections").andExpect {
            jsonPath("$.length()") { value(30) }
            jsonPath("$[4].type") { value("part") }
            jsonPath("$[4].part_no") { value(5) }
            jsonPath("$[4].title") { value("Part 5") }
            jsonPath("$[4].topics[0]") { value("home") }
            jsonPath("$[4].day_no") { doesNotExist() }
        }
        val leftover = jdbc.queryForObject(
            "SELECT count(*) FROM t_collections WHERE type <> 'part' OR title <> 'Part ' || part_number OR part_number <> id",
            Int::class.java,
        )
        assertEquals(0, leftover)
    }

    @Test
    fun `컬럼과 예문 테이블로 나눈 단어가 예전 note 모양으로 조립된다`() {
        // DB: t_vocab_entries 컬럼 + t_vocab_examples 2행 → API: note 객체 하나 (decisions.md D-009)
        mvc.get("/api/items/1").andExpect {
            jsonPath("$.note.pos") { value("verb") }
            jsonPath("$.note.collocation") { value("go shopping") }
            jsonPath("$.note.topic") { value("core_verbs") }
            jsonPath("$.note.examples[0].role") { value("primary") }
            jsonPath("$.note.examples[1].role") { value("fresh") }
            jsonPath("$.note.examples[1].blank") { value("went") }   // 예문 속 실제 형태
            jsonPath("$.note.category") { value("basic") }           // DB 에서 지운 값은 고정값
            jsonPath("$.note.level") { value(1) }
        }
        // 목록에서도 모든 단어에 예문이 붙는지 (IN 절로 묶어 읽은 결과가 빠짐없이 짝지어지는지)
        mvc.get("/api/items").andExpect {
            jsonPath("$.length()") { value(900) }
            jsonPath("$[899].note.examples.length()") { value(2) }
        }
        mvc.get("/api/collections/2/items").andExpect {
            jsonPath("$[0].note.examples.length()") { value(2) }
        }
    }

    @Test
    fun `DB 제약이 잘못된 단어와 예문을 거절한다`() {
        // CHECK: 허용 목록에 없는 품사
        assertThrows<DataIntegrityViolationException> {
            jdbc.update(
                "INSERT INTO t_vocab_entries VALUES (9001, 'run', 'verbb', '달리다', 'run fast', '빨리 달리다', 't', 'tip')",
            )
        }
        // UNIQUE: 같은 (철자, 품사) — id 1 이 이미 ('go', 'verb')
        assertThrows<DataIntegrityViolationException> {
            jdbc.update("INSERT INTO t_vocab_entries VALUES (9002, 'go', 'verb', '가다', 'x', 'x', 't', 'tip')")
        }
        // UNIQUE: 한 단어에 같은 종류 예문 두 개
        assertThrows<DataIntegrityViolationException> {
            jdbc.update("INSERT INTO t_vocab_examples VALUES (9003, 1, 'primary', 's', 's', 'go')")
        }
        // FK: 없는 단어의 예문
        assertThrows<DataIntegrityViolationException> {
            jdbc.update("INSERT INTO t_vocab_examples VALUES (9004, 99999, 'fresh', 's', 's', 'go')")
        }
    }
}
