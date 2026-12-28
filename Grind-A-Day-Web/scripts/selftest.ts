// 채점·단계 전이·학습일 계산 자가 테스트. 실행: npm test
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { grade, worst } from '../src/engine/grader';
import { addDays, studyDate } from '../src/engine/dates';
import { newProgress, planToday, transition } from '../src/engine/scheduler';
import { DEFAULT_SETTINGS, parseBackup } from '../src/engine/backup';
import { pickReviewFormat } from '../src/engine/order';
import type { Dataset, Question, StudyPolicy } from '../src/engine/types';

const policy: StudyPolicy = JSON.parse(fs.readFileSync('scripts/fixtures/study_policies.json', 'utf8'))[0];
const S = DEFAULT_SETTINGS;
const now = new Date();

// --- 학습일: 서울 03:59 → 전날, 04:00 → 당일
assert.equal(studyDate(new Date('2026-11-24T18:59:00Z'), 'Asia/Seoul', 4), '2026-11-24'); // KST 11-25 03:59
assert.equal(studyDate(new Date('2026-11-24T19:00:00Z'), 'Asia/Seoul', 4), '2026-11-25'); // KST 11-25 04:00
assert.equal(addDays('2026-12-31', 1), '2027-01-01');

// --- 채점
const spell: Question = { id: 1, format: 'spell_nohint', answer_type: 'exact_text', prompt: { time_limit_ms: 8000 }, answer_key: { accepted: ['reduce'], allow_typo: 1 }, difficulty: 1, status: 'approved', version: 1 };
assert.equal(grade(spell, { text: ' Reduce ', responseMs: 3000 }).outcome, 'correct');
assert.equal(grade(spell, { text: 'reduse', responseMs: 3000 }).outcome, 'near_miss');
assert.equal(grade(spell, { text: 'remove', responseMs: 3000 }).outcome, 'wrong');
assert.equal(grade(spell, { text: 'reduce', responseMs: 9000 }).outcome, 'slow_correct');
const short: Question = { ...spell, answer_key: { accepted: ['go'], allow_typo: 1 } };
assert.equal(grade(short, { text: 'do', responseMs: 1000 }).outcome, 'wrong');
const mc: Question = { ...spell, format: 'mc_en_ko', answer_type: 'choice', prompt: { choices: { A: 'x', B: 'y' }, time_limit_ms: 8000 }, answer_key: { correct: ['B'] } };
assert.equal(grade(mc, { choice: 'B', responseMs: 100 }).outcome, 'correct');
assert.equal(grade(mc, { choice: 'A', responseMs: 100 }).outcome, 'wrong');
assert.equal(worst(['correct', 'ungraded', 'slow_correct']), 'slow_correct');
assert.equal(worst(['ungraded']), 'correct');

// --- 단계 전이: 전부 정답이면 0→1→…→6→mastered, 누적 간격 1+3+7+14+30+60
let day = '2026-11-24';
let p = newProgress(1, policy, day);
const dues: string[] = [];
for (let i = 0; i < 7; i++) {
  p = transition(p, 'correct', policy, S, day, now);
  dues.push(p.due_date ?? 'null');
  if (p.due_date) day = p.due_date;
}
assert.deepEqual(dues, ['2026-11-25', '2026-11-28', '2026-12-05', '2026-12-19', '2027-01-18', '2027-03-19', 'null']);
assert.equal(p.state.card_state, 'mastered');

// 오답: stage 4 → on_wrong 2, lapse +1 / 3번 틀리면 난적
let q = { ...newProgress(2, policy, day), state: { ...newProgress(2, policy, day).state, stage: 4, card_state: 'review' as const } };
q = transition(q, 'wrong', policy, S, day, now);
assert.equal(q.state.stage, 2); assert.equal(q.state.lapse_count, 1);
q = transition(q, 'wrong', policy, S, day, now);
q = transition(q, 'wrong', policy, S, day, now);
assert.equal(q.state.is_leech, true);
// stage 0 오답은 lapse 없음, 오늘 다시
let r = transition(newProgress(3, policy, day), 'wrong', policy, S, day, now);
assert.equal(r.state.stage, 0); assert.equal(r.due_date, day); assert.equal(r.state.lapse_count, 0);
// near_miss stage 3 → 2
r = { ...r, state: { ...r.state, stage: 3 } };
assert.equal(transition(r, 'near_miss', policy, S, day, now).state.stage, 2);

// --- 오늘 계획: 신규 한도, 밀린 복습 중단
const ds = {
  policies: [policy],
  collectionItems: Array.from({ length: 30 }, (_, i) => ({ collection_id: 1, item_id: i + 1, position: i + 1 })),
} as unknown as Dataset;
assert.equal(planToday(ds, {}, S, day).news.length, 12);
const many: Record<number, any> = {};
for (let i = 1; i <= 100; i++) many[1000 + i] = { ...newProgress(1000 + i, policy, '2026-01-01'), due_date: '2026-01-02' };
const plan = planToday(ds, many, S, day);
assert.equal(plan.news.length, 0); assert.equal(plan.reviews.length, Math.min(100, S.review_cap));

// --- 복습 출제: 단어당 1문제, 뜻 고르기 2종 + 철자(단계별 힌트 여부) 중 하나
const all = () => true;
for (let i = 0; i < 50; i++) {
  const f1 = pickReviewFormat(1, ['mc_en_ko', 'listen_pick'], all);
  assert.equal(f1.length, 1); assert.ok(['mc_en_ko', 'mc_ko_en', 'spell_hint'].includes(f1[0]));
  const f4 = pickReviewFormat(4, ['spell_nohint', 'speak_read'], all);
  assert.equal(f4.length, 1); assert.ok(['mc_en_ko', 'mc_ko_en', 'spell_nohint'].includes(f4[0]));
}
assert.deepEqual(pickReviewFormat(2, ['spell_hint'], (f) => f === 'spell_nohint'), ['spell_nohint']);
assert.deepEqual(pickReviewFormat(5, ['cloze_fresh', 'speak_sentence'], () => false), ['cloze_fresh']);

// --- 백업 변환: 예전 숫자 id 를 uuid 로 바꾸고, 답안이 가리키는 세션은 그대로 이어진다
const backup = parseBackup({
  schema_version: 1,
  user_settings: { daily_new_limit: 20 },
  user_progress: [{ user_id: 1, question_id: null, ...newProgress(1, policy, day) }],
  study_sessions: [{ id: 1, user_id: 1, study_date: day, started_at: 't1', ended_at: null, new_count: 0, review_count: 0 },
    { id: 2, user_id: 1, study_date: day, started_at: 't2', ended_at: 't3', new_count: 1, review_count: 2 }],
  attempts: [{ id: 1, user_id: 1, question_id: 11, session_id: 2, outcome: 'correct', score: 1, response: { choice: 'A' }, grade_detail: {}, response_ms: 1200.6, created_at: 't' },
    { id: 2, user_id: 1, question_id: 12, session_id: 99, outcome: 'wrong', score: 0, response: {}, grade_detail: {}, response_ms: 5, created_at: 't' }],
});
assert.match(backup.sessions[1].id, /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
assert.equal(backup.attempts[0].session_id, backup.sessions[1].id);
assert.equal(backup.attempts[1].session_id, null); // 없는 세션을 가리키던 답안
assert.equal(backup.attempts[0].response_ms, 1201);
assert.equal(backup.settings.daily_new_limit, 20); assert.equal(backup.settings.review_cap, DEFAULT_SETTINGS.review_cap);
assert.equal('user_id' in backup.progress[0], false);
assert.throws(() => parseBackup({ schema_version: 9 }));

console.log('selftest OK');
