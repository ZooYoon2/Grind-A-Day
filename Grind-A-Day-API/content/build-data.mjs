// content/vocab_raw.json (단어 원본) → src/main/resources/db/migration/V2__seed_content.sql (Flyway 초기 데이터)
// 실행 (저장소 루트에서): node content/build-data.mjs [--force]   — Node 내장 모듈만 써서 npm install 불필요
// 흐름 전체 설명: docs/db/content-pipeline.md
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const RAW = path.join(HERE, 'vocab_raw.json');
const OUT = path.join(HERE, '..', 'src', 'main', 'resources', 'db', 'migration', 'V2__seed_content.sql');
const FORCE = process.argv.includes('--force');

const raw = JSON.parse(fs.readFileSync(RAW, 'utf8'));
const errors = [];
const err = (w, msg) => errors.push(`[Part ${w.day}] ${w.word}: ${msg}`);

// ---------- 출제 형태 (stage_test 와 동일) ----------
const FORMATS = [
  'mc_en_ko', 'mc_ko_en', 'listen_pick', 'spell_hint', 'cloze_typed',
  'spell_nohint', 'cloze_fresh', 'speak_read', 'speak_sentence',
];
const TIME_LIMIT = 8000;

const POLICY = {
  id: 1,
  name: 'vocab_srs_v1',
  type: 'srs_stage',
  params: {
    // interval = 직전 성공 복습일로부터 간격(일). stage 6 통과 → mastered
    stages: [
      { stage: 0, label: '당일',             interval: 0,  on_wrong: 0, on_near_miss: 0, tests: ['mc_en_ko', 'mc_ko_en'] },
      { stage: 1, label: '+1일',             interval: 1,  on_wrong: 1, on_near_miss: 1, tests: ['mc_en_ko', 'listen_pick'] },
      { stage: 2, label: '+3일',             interval: 3,  on_wrong: 1, on_near_miss: 1, tests: ['spell_hint'] },
      { stage: 3, label: '+7일',             interval: 7,  on_wrong: 1, on_near_miss: 2, tests: ['cloze_typed'] },
      { stage: 4, label: '+14일',            interval: 14, on_wrong: 2, on_near_miss: 3, tests: ['spell_nohint', 'speak_read'] },
      { stage: 5, label: '+30일(습득 시험)', interval: 30, on_wrong: 3, on_near_miss: 4, tests: ['cloze_fresh', 'speak_sentence'] },
      { stage: 6, label: '+60일(생존 확인)', interval: 60, on_wrong: 4, on_near_miss: 5, tests: ['cloze_fresh'] },
    ],
    slow_ms: TIME_LIMIT,
    leech_threshold: 3,
  },
};

// ---------- 유틸 ----------
function hash(str) {
  let h = 2166136261;
  for (const c of str) { h ^= c.codePointAt(0); h = Math.imul(h, 16777619); }
  return h >>> 0;
}
function rng(seed) {
  let s = seed || 1;
  return () => { s ^= s << 13; s ^= s >>> 17; s ^= s << 5; return ((s >>> 0) % 100000) / 100000; };
}
function shuffled(arr, seed) {
  const r = rng(seed); const a = [...arr];
  for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(r() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; }
  return a;
}
const words = (s) => s.trim().split(/\s+/).length;
const esc = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

// 문장에서 blank를 찾아 "____"로 바꾸고 실제 표면형을 돌려준다
function makeCloze(sentence, blank) {
  const re = new RegExp(`(?<![A-Za-z'])${esc(blank)}(?![A-Za-z])`, 'i');
  const m = sentence.match(re);
  if (!m) return null;
  return { text: sentence.replace(re, '____'), surface: m[0] };
}
function choiceSet(answer, distractors, seed) {
  const opts = shuffled([answer, ...distractors], seed);
  const keys = ['A', 'B', 'C', 'D'];
  const choices = {}; let correct = '';
  opts.forEach((o, i) => { choices[keys[i]] = o; if (o === answer) correct = keys[i]; });
  return { choices, correct };
}

// ---------- 검증 ----------
const POS = new Set(['verb', 'noun', 'adjective', 'adverb', 'preposition', 'conjunction', 'phrasal verb', 'pronoun', 'determiner', 'interjection']);
const seen = new Set();
for (const w of raw) {
  for (const k of ['day', 'word', 'pos', 'meaning_ko', 'topic', 'collocation', 'collocation_ko', 'example_en', 'example_ko', 'example_blank', 'fresh_en', 'fresh_ko', 'fresh_blank', 'tip_ko']) {
    if (w[k] === undefined || w[k] === '') err(w, `missing ${k}`);
  }
  if (!POS.has(w.pos)) err(w, `bad pos ${w.pos}`);
  const key = String(w.word).toLowerCase();
  if (seen.has(key)) err(w, 'duplicate word'); seen.add(key);
  for (const [k, b] of [['example_en', 'example_blank'], ['fresh_en', 'fresh_blank']]) {
    if (!w[k]) continue;
    const n = words(w[k]);
    if (n < 6 || n > 16) err(w, `${k} has ${n} words`);
    if (!makeCloze(w[k], w[b] ?? '')) err(w, `${b} "${w[b]}" not found in ${k}`);
  }
  if (w.example_en && w.fresh_en && w.example_en.trim() === w.fresh_en.trim()) err(w, 'fresh == example');
  for (const k of ['distractors_ko', 'distractors_en']) {
    const d = w[k];
    if (!Array.isArray(d) || d.length !== 3) { err(w, `${k} must have 3`); continue; }
    const ans = k === 'distractors_ko' ? w.meaning_ko : w.word;
    if (new Set(d.map((x) => x.toLowerCase())).size !== 3) err(w, `${k} duplicated`);
    if (d.some((x) => x.trim().toLowerCase() === String(ans).toLowerCase())) err(w, `${k} contains answer`);
  }
}
if (errors.length) {
  console.error(`검증 실패 ${errors.length}건\n` + errors.slice(0, 60).join('\n'));
  process.exit(1);
}

// ---------- 변환 ----------
const sorted = [...raw].sort((a, b) => a.day - b.day);
const posInDay = {};
const vocabEntries = [], vocabExamples = [], questions = [], questionVocabEntries = [], explanations = [], collections = [], collectionVocabEntries = [];

sorted.forEach((w, idx) => {
  const entryId = idx + 1;
  posInDay[w.day] = (posInDay[w.day] ?? 0) + 1;
  const cz1 = makeCloze(w.example_en, w.example_blank);
  const cz2 = makeCloze(w.fresh_en, w.fresh_blank);

  // 원본의 category·level 은 넣지 않는다 (모든 단어가 basic·1 이었고, 분류·난이도는 단어장 밖의 개념. D-009)
  vocabEntries.push({
    id: entryId,
    lemma: w.word,
    part_of_speech: w.pos,
    meaning_ko: w.meaning_ko,
    collocation: w.collocation,
    collocation_ko: w.collocation_ko,
    topic: w.topic,
    tip_ko: w.tip_ko,
  });
  // 예문 id = 단어 id * 10 + 순번 (문제 id 와 같은 방식). primary 가 먼저라 id 순으로 읽으면 primary → fresh
  vocabExamples.push(
    { id: entryId * 10 + 1, vocab_entry_id: entryId, type: 'primary', sentence: w.example_en, sentence_ko: w.example_ko, blank: cz1.surface },
    { id: entryId * 10 + 2, vocab_entry_id: entryId, type: 'fresh', sentence: w.fresh_en, sentence_ko: w.fresh_ko, blank: cz2.surface },
  );
  collectionVocabEntries.push({ collection_id: w.day, vocab_entry_id: entryId, position: posInDay[w.day] });

  const seed = hash(w.word);
  const enKo = choiceSet(w.meaning_ko, w.distractors_ko, seed);
  const koEn = choiceSet(w.word, w.distractors_en, seed + 1);
  const listen = choiceSet(w.word, w.distractors_en, seed + 2);
  const exact = (accepted) => ({ accepted: [accepted], case_sensitive: false, allow_typo: 1 });
  const hintOf = (s) => s[0];
  // 철자 힌트 모양: 첫 글자 + 나머지 글자는 _ (공백·하이픈은 그대로) 예) wake up → w___ __
  const patternOf = (s) => s[0] + s.slice(1).replace(/[A-Za-z]/g, '_');

  const defs = {
    mc_en_ko:       ['choice',     { stem: w.word, pos: w.pos, choices: enKo.choices, time_limit_ms: TIME_LIMIT }, { correct: [enKo.correct] }],
    mc_ko_en:       ['choice',     { stem: w.meaning_ko, pos: w.pos, choices: koEn.choices, time_limit_ms: TIME_LIMIT }, { correct: [koEn.correct] }],
    listen_pick:    ['choice',     { tts_text: w.word, choices: listen.choices, time_limit_ms: TIME_LIMIT }, { correct: [listen.correct] }],
    spell_hint:     ['exact_text', { stem: w.meaning_ko, pos: w.pos, hint: hintOf(w.word), pattern: patternOf(w.word), time_limit_ms: TIME_LIMIT }, exact(w.word)],
    cloze_typed:    ['exact_text', { sentence: cz1.text, sentence_ko: w.example_ko, hint: hintOf(cz1.surface), time_limit_ms: TIME_LIMIT }, exact(cz1.surface)],
    spell_nohint:   ['exact_text', { stem: w.meaning_ko, pos: w.pos, time_limit_ms: TIME_LIMIT }, exact(w.word)],
    cloze_fresh:    ['exact_text', { sentence: cz2.text, sentence_ko: w.fresh_ko, hint: hintOf(cz2.surface), time_limit_ms: TIME_LIMIT }, exact(cz2.surface)],
    speak_read:     ['ungraded',   { text: w.collocation, text_ko: w.collocation_ko, target: w.word }, {}],
    speak_sentence: ['ungraded',   { word: w.word, meaning_ko: w.meaning_ko, model: w.example_en, instruction: `'${w.word}'를 넣어 나에 대한 문장 하나를 말해 보세요.` }, {}],
  };

  FORMATS.forEach((fmt, fi) => {
    const qid = entryId * 10 + (fi + 1);
    const [answer_type, prompt, answer_key] = defs[fmt];
    questions.push({ id: qid, type: fmt, answer_type, prompt, answer_key, difficulty: 1, status: 'approved', version: 1 });
    questionVocabEntries.push({ question_id: qid, vocab_entry_id: entryId });
    if (answer_type !== 'ungraded') {
      explanations.push({
        id: qid, question_id: qid, type: 'summary',
        body: `${w.word} (${w.pos}) = ${w.meaning_ko}. ${w.tip_ko}`,
      });
    }
  });
});

const days = [...new Set(sorted.map((w) => w.day))].sort((a, b) => a - b);
// V2 는 V1 테이블(day_number)에 넣는 파일이라 예전 이름 'Day' 로 만든다. 바로 뒤의 V4__rename_day_to_part.sql 이 Part 로 바꾼다 (D-013)
for (const d of days) {
  const topics = [...new Set(sorted.filter((w) => w.day === d).map((w) => w.topic))].slice(0, 3);
  collections.push({ id: d, type: 'day_pack', day_number: d, title: `Day ${d}`, topics });
}

// ---------- SQL 생성 ----------
// 값 → SQL 리터럴. 문자열 안의 ' 는 '' 로 두 번 쓴다 (SQL 표준 이스케이프).
//  PostgreSQL 은 standard_conforming_strings=on 이 기본이라 \ 는 특수 문자가 아니다 → 따로 처리하지 않는다.
const lit = (v) => {
  if (v === null || v === undefined) return 'NULL';
  if (typeof v === 'number') return String(v);
  if (typeof v === 'object') return `'${JSON.stringify(v).replace(/'/g, "''")}'::jsonb`; // JSON 컬럼
  return `'${String(v).replace(/'/g, "''")}'`;
};
const CHUNK = 500; // INSERT 문 하나에 넣을 행 수. 한 문장이 너무 길어지지 않게 나눈다
function inserts(table, cols, rows) {
  const out = [];
  for (let i = 0; i < rows.length; i += CHUNK) {
    const values = rows.slice(i, i + CHUNK).map((r) => `(${cols.map((c) => lit(r[c])).join(', ')})`);
    out.push(`INSERT INTO ${table} (${cols.join(', ')}) VALUES\n${values.join(',\n')};`);
  }
  return `-- ${table}: ${rows.length}행\n${out.join('\n\n')}`;
}

// 테이블 순서 = 외래키 순서 (참조당하는 쪽이 먼저)
const sql = [
  [
    '-- V2: 콘텐츠 초기 데이터. 테이블은 V1__schema.sql 이 만든다.',
    '-- ⚠ 자동 생성 파일 — 직접 고치지 않는다. 원본: content/vocab_raw.json, 생성: node content/build-data.mjs',
    '-- Flyway 가 한 번만 실행한다. 한 번 적용된 뒤에는 내용을 바꾸면 체크섬 불일치로 기동이 막힌다 (docs/db/content-pipeline.md).',
  ].join('\n'),
  inserts('t_vocab_entries', ['id', 'lemma', 'part_of_speech', 'meaning_ko', 'collocation', 'collocation_ko', 'topic', 'tip_ko'], vocabEntries),
  inserts('t_vocab_examples', ['id', 'vocab_entry_id', 'type', 'sentence', 'sentence_ko', 'blank'], vocabExamples),
  inserts('t_questions', ['id', 'type', 'answer_type', 'prompt', 'answer_key', 'difficulty', 'status', 'version'], questions),
  inserts('t_question_vocab_entries', ['question_id', 'vocab_entry_id'], questionVocabEntries),
  inserts('t_explanations', ['id', 'question_id', 'type', 'body'], explanations),
  inserts('t_study_policies', ['id', 'name', 'type', 'params'], [POLICY]),
  inserts('t_collections', ['id', 'type', 'day_number', 'title', 'topics'], collections),
  inserts('t_collection_vocab_entries', ['collection_id', 'vocab_entry_id', 'position'], collectionVocabEntries),
].join('\n\n') + '\n';

// Flyway 는 SQL 안의 ${이름} 을 "플레이스홀더"로 보고 치환하려 한다. 콘텐츠에 이 글자가 있으면 기동이 실패하므로 미리 막는다.
if (sql.includes('${')) { console.error('콘텐츠에 "${" 가 들어 있습니다 (Flyway 플레이스홀더와 충돌). 해당 문장을 고치세요.'); process.exit(1); }

// 이미 있는 V2 와 내용이 다르면 멈춘다.
//  V2 가 한 번이라도 적용된 DB 는 체크섬이 저장돼 있어서, 파일이 바뀌면 다음 기동이 실패한다.
//  적용된 DB 가 없거나(개발 DB 를 지울 수 있을 때) 일부러 바꾸는 경우에만 --force 로 덮어쓴다.
const norm = (s) => s.replace(/\r\n/g, '\n');
if (fs.existsSync(OUT) && norm(fs.readFileSync(OUT, 'utf8')) !== sql) {
  if (!FORCE) {
    console.error([
      'V2__seed_content.sql 의 내용이 바뀝니다. 이미 V2 가 적용된 DB 는 다음 기동 때 체크섬 오류로 멈춥니다.',
      '  - 단어를 추가하는 경우: V2 는 그대로 두고 새 마이그레이션(V3__...)으로 추가하세요 (docs/db/content-pipeline.md).',
      '  - 아직 어떤 DB 에도 적용하지 않았거나 개발 DB 를 비울 수 있다면: node content/build-data.mjs --force',
    ].join('\n'));
    process.exit(1);
  }
  console.warn('--force: V2 를 덮어씁니다. 개발 DB 는 docker compose down -v 로 비운 뒤 다시 기동하세요.');
}
fs.writeFileSync(OUT, sql);
console.log(`OK vocab_entries=${vocabEntries.length} vocab_examples=${vocabExamples.length} questions=${questions.length} explanations=${explanations.length} parts=${days.length} → ${path.relative(process.cwd(), OUT)}`);
