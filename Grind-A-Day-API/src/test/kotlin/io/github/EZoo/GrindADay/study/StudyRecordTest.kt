package io.github.EZoo.GrindADay.study

import io.github.EZoo.GrindADay.TestcontainersConfiguration
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import org.testcontainers.junit.jupiter.Testcontainers
import kotlin.test.assertEquals

/** 학습 기록 저장 API 를 진짜 PostgreSQL 로 확인한다. 응답 코드뿐 아니라 다시 읽었을 때 같은 값이 나오는지 본다. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
@Testcontainers(disabledWithoutDocker = true)
class StudyRecordTest(@Autowired val mvc: MockMvc, @Autowired val jdbc: JdbcTemplate) {

    private val session = "00000000-0000-4000-8000-000000000001"
    private val attempt = "00000000-0000-4000-8000-0000000000a1"

    @BeforeEach
    fun clean() {
        for (t in listOf("t_attempts", "t_study_sessions", "t_user_progress", "t_user_settings")) jdbc.update("DELETE FROM $t")
        jdbc.update("DELETE FROM t_users WHERE id <> 1")
    }

    private fun progress(item: Long, stage: Int = 1, status: String = "active") = """
        {"item_id":$item,"policy_id":1,"status":"$status","due_date":"2026-12-29","state":{"card_state":"review","stage":$stage,
         "introduced_on":"2026-12-28","last_reviewed_at":"2026-12-28T06:00:00.123Z","graduated_on":null,"mastered_on":null,
         "review_count":1,"lapse_count":0,"is_leech":true}}"""

    private fun attemptJson(id: String = attempt, sessionId: String? = session, question: Long = 11, outcome: String = "correct") = """
        {"id":"$id","question_id":$question,"session_id":${sessionId?.let { "\"$it\"" }},"outcome":"$outcome","score":1,"response":{"choice":"D"},
         "grade_detail":{"stage_before":0,"stage_after":1,"is_retry":false,"study_date":"2026-12-28"},
         "response_ms":3200,"created_at":"2026-12-28T06:00:00Z"}"""

    private fun sessionJson(ended: String? = null, new: Int = 0) = """
        {"id":"$session","study_date":"2026-12-28","started_at":"2026-12-28T05:50:00Z","ended_at":${ended?.let { "\"$it\"" }},
         "new_count":$new,"review_count":0}"""

    private val settings = """
        {"timezone":"Asia/Seoul","day_start_hour":4,"daily_new_limit":15,"review_cap":160,"backlog_stop":100,"no_new_weekday":0,
         "leech_threshold":3,"leech_daily_cap":5,"tts_rate":0.9,"auto_advance_correct":true}"""

    private fun put(url: String, body: String) = mvc.put(url) { contentType = MediaType.APPLICATION_JSON; content = body }
    private fun post(url: String, body: String) = mvc.post(url) { contentType = MediaType.APPLICATION_JSON; content = body }
    private fun count(table: String) = jdbc.queryForObject("SELECT count(*) FROM $table", Int::class.java)

    @Test
    fun `처음에는 기록이 비어 있고 설정은 null 이다`() {
        mvc.get("/api/study-records").andExpect {
            status { isOk() }
            jsonPath("$.user_settings") { value(null) }
            jsonPath("$.user_progress.length()") { value(0) }
            jsonPath("$.attempts.length()") { value(0) }
            jsonPath("$.study_sessions.length()") { value(0) }
        }
    }

    @Test
    fun `세션, 답안과 진도, 설정을 저장하고 같은 모양으로 다시 읽는다`() {
        put("/api/study-sessions/$session", sessionJson()).andExpect { status { isNoContent() } }
        put("/api/progress", """{"user_progress":[${progress(1, stage = 0)}]}""").andExpect { status { isNoContent() } }
        post("/api/attempts", """{"attempts":[${attemptJson()}],"user_progress":[${progress(1)}]}""").andExpect { status { isNoContent() } }
        put("/api/study-sessions/$session", sessionJson("2026-12-28T06:10:00Z", 1)).andExpect { status { isNoContent() } }
        put("/api/settings", settings).andExpect { status { isNoContent() } }

        mvc.get("/api/study-records").andExpect {
            jsonPath("$.user_settings.daily_new_limit") { value(15) }
            jsonPath("$.user_settings.no_new_weekday") { value(0) }
            jsonPath("$.user_progress.length()") { value(1) }
            jsonPath("$.user_progress[0].item_id") { value(1) }
            jsonPath("$.user_progress[0].due_date") { value("2026-12-29") }
            jsonPath("$.user_progress[0].state.stage") { value(1) }
            jsonPath("$.user_progress[0].state.is_leech") { value(true) }
            jsonPath("$.user_progress[0].state.last_reviewed_at") { value("2026-12-28T06:00:00.123Z") }
            jsonPath("$.attempts[0].response.choice") { value("D") }
            jsonPath("$.attempts[0].grade_detail.is_retry") { value(false) }
            jsonPath("$.attempts[0].grade_detail.study_date") { value("2026-12-28") }
            jsonPath("$.study_sessions.length()") { value(1) }
            jsonPath("$.study_sessions[0].new_count") { value(1) }
            jsonPath("$.study_sessions[0].ended_at") { value("2026-12-28T06:10:00Z") }
        }
        // jsonb 에는 실제로 온 답만 들어간다 ("text": null 없이)
        assertEquals("""{"choice": "D"}""", jdbc.queryForObject("SELECT response::text FROM t_attempts", String::class.java))
    }

    @Test
    fun `같은 답안을 다시 보내도 한 번만 저장된다`() {
        put("/api/study-sessions/$session", sessionJson())
        repeat(2) {
            post("/api/attempts", """{"attempts":[${attemptJson()}],"user_progress":[${progress(1)}]}""").andExpect { status { isNoContent() } }
        }
        assertEquals(1, count("t_attempts"))
        assertEquals(1, count("t_user_progress"))
    }

    @Test
    fun `뒤늦게 도착한 옛 진도는 새 진도를 덮어쓰지 않는다`() {
        put("/api/progress", """{"user_progress":[${progress(1, stage = 3)}]}""")
        val old = progress(1, stage = 1).replace("2026-12-28T06:00:00.123Z", "2026-12-27T06:00:00Z")
        val neverReviewed = progress(1, stage = 0).replace("\"2026-12-28T06:00:00.123Z\"", "null")
        for (p in listOf(old, neverReviewed)) put("/api/progress", """{"user_progress":[$p]}""").andExpect { status { isNoContent() } }
        assertEquals(3, jdbc.queryForObject("SELECT stage FROM t_user_progress", Int::class.java))
    }

    @Test
    fun `답안과 진도 중 하나라도 저장할 수 없으면 둘 다 저장되지 않는다`() {
        post("/api/attempts", """{"attempts":[${attemptJson(sessionId = null)}],"user_progress":[${progress(99999)}]}""")
            .andExpect { status { isConflict() }; jsonPath("$.code") { value("CONFLICT") } }
        assertEquals(0, count("t_attempts"))
    }

    @Test
    fun `잘못된 값은 400 으로 거절한다`() {
        put("/api/progress", """{"user_progress":[${progress(1, stage = 9)}]}""")
            .andExpect { status { isBadRequest() }; jsonPath("$.code") { value("INVALID_INPUT") } }
        post("/api/attempts", """{"attempts":[${attemptJson(outcome = "perfect")}]}""").andExpect { status { isBadRequest() } }
        put("/api/settings", settings.replace("\"day_start_hour\":4", "\"day_start_hour\":24")).andExpect { status { isBadRequest() } }
        put("/api/settings", "{").andExpect { status { isBadRequest() }; jsonPath("$.code") { value("INVALID_JSON") } }
    }

    @Test
    fun `가져오기는 기록이 있으면 409, replace 면 바꿔 넣는다`() {
        fun body(replace: Boolean, item: Long) =
            """{"replace":$replace,"user_settings":$settings,"user_progress":[${progress(item)}],"study_sessions":[${sessionJson()}]}"""
        post("/api/study-records/import", body(false, 1)).andExpect { status { isNoContent() } }
        post("/api/attempts", """{"attempts":[${attemptJson()}]}""").andExpect { status { isNoContent() } }

        post("/api/study-records/import", body(false, 2)).andExpect { status { isConflict() }; jsonPath("$.code") { value("RECORDS_EXIST") } }
        assertEquals(1, count("t_attempts"))

        post("/api/study-records/import", body(true, 2)).andExpect { status { isNoContent() } }
        assertEquals(0, count("t_attempts"))
        mvc.get("/api/study-records").andExpect {
            jsonPath("$.user_progress.length()") { value(1) }
            jsonPath("$.user_progress[0].item_id") { value(2) }
        }
    }

    @Test
    fun `다른 사용자의 기록은 보이지도, 바뀌지도, 지워지지도 않는다`() {
        val other = jdbc.queryForObject("INSERT INTO t_users (display_name, created_at) VALUES ('다른 사람', now()) RETURNING id", Long::class.java)
        jdbc.update("INSERT INTO t_study_sessions VALUES (?::uuid, ?, '2026-12-28', now(), NULL, 7, 0)", session, other)
        jdbc.update("INSERT INTO t_user_progress VALUES (?, 1, 1, 'active', '2026-12-29', 'review', 3, '2026-12-01', NULL, NULL, NULL, 3, 0, false)", other)

        mvc.get("/api/study-records").andExpect {
            jsonPath("$.user_progress.length()") { value(0) }
            jsonPath("$.study_sessions.length()") { value(0) }
        }
        put("/api/study-sessions/$session", sessionJson(new = 1)).andExpect { status { isNotFound() } }
        // 남의 세션에 내 답안을 붙이는 것은 복합 외래키가 막는다
        post("/api/attempts", """{"attempts":[${attemptJson()}]}""").andExpect { status { isConflict() } }

        put("/api/progress", """{"user_progress":[${progress(1)}]}""")
        mvc.delete("/api/study-records").andExpect { status { isNoContent() } }
        assertEquals(3, jdbc.queryForObject("SELECT stage FROM t_user_progress WHERE user_id = ?", Int::class.java, other))
        assertEquals(7, jdbc.queryForObject("SELECT new_count FROM t_study_sessions WHERE user_id = ?", Int::class.java, other))
        assertEquals(1, count("t_user_progress"))
    }

    @Test
    fun `DB 제약이 잘못된 진도를 거절한다`() {
        assertThrows<DataIntegrityViolationException> {
            jdbc.update("INSERT INTO t_user_progress VALUES (1, 1, 1, 'activ', NULL, 'review', 1, '2026-12-01', NULL, NULL, NULL, 1, 0, false)")
        }
    }
}
