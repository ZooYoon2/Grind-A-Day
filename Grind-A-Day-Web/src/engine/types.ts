// 서비스 스키마(items / questions / explanations / study_policies / user_progress / attempts)와
// 같은 모양을 유지한다. 나중에 DB로 옮길 때 그대로 INSERT 할 수 있게.

export type Format =
  | 'mc_en_ko' | 'mc_ko_en' | 'listen_pick' | 'spell_hint' | 'cloze_typed'
  | 'spell_nohint' | 'cloze_fresh' | 'speak_read' | 'speak_sentence';

export type AnswerType = 'choice' | 'exact_text' | 'ungraded';
export type Outcome = 'correct' | 'slow_correct' | 'near_miss' | 'wrong' | 'ungraded';

export interface VocabNote {
  pos: string;
  meaning_ko: string;
  collocation: string;
  collocation_ko: string;
  examples: { role: 'primary' | 'fresh'; en: string; ko: string; blank: string }[];
  tip_ko: string;
  category: string;
  level: number;
  topic: string;
}

export interface Item { id: number; item_type: 'vocab'; title: string; note: VocabNote }

export interface Question {
  id: number;
  format: Format;
  answer_type: AnswerType;
  prompt: Record<string, any>;
  answer_key: Record<string, any>;
  difficulty: number;
  status: string;
  version: number;
}

export interface QuestionItem { question_id: number; item_id: number; role: string }
export interface Explanation { id: number; question_id: number; kind: string; target: string | null; body: string; reveal_when: string }

export interface StageDef {
  stage: number; label: string; interval: number;
  on_wrong: number; on_near_miss: number; tests: Format[];
}
export interface StudyPolicy {
  id: number; name: string; policy_type: 'srs_stage';
  params: { stages: StageDef[]; slow_ms: number; leech_threshold: number };
}
export interface Collection { id: number; type: string; part_no: number; title: string; topics: string[] }
export interface CollectionItem { collection_id: number; item_id: number; position: number }

export interface Dataset {
  items: Item[];
  questions: Question[];
  questionItems: QuestionItem[];
  explanations: Explanation[];
  policies: StudyPolicy[];
  collections: Collection[];
  collectionItems: CollectionItem[];
  meta: { counts: Record<string, number> };   // GET /api/meta — 개수는 서버가 DB 에서 센다
}

// ---------- 학습 기록 (서버 DB). 모양은 API 명세 study-records.md 와 같다 ----------
export type CardState = 'learning' | 'review' | 'graduated' | 'mastered' | 'suspended';

export interface ProgressState {
  card_state: CardState;
  stage: number;
  introduced_on: string;
  last_reviewed_at: string | null;
  graduated_on: string | null;
  mastered_on: string | null;
  review_count: number;
  lapse_count: number;
  is_leech: boolean;
}

/** 단어 하나의 진도 */
export interface Progress {
  item_id: number;
  policy_id: number;
  status: 'active' | 'done' | 'suspended';
  due_date: string | null; // YYYY-MM-DD (학습일)
  state: ProgressState;
}

/** 푼 답안 1건. id 는 브라우저가 만든다 (다시 보내도 두 번 저장되지 않게) */
export interface Attempt {
  id: string;
  question_id: number;
  session_id: string | null;
  outcome: Outcome;
  score: number | null;
  response: { text?: string; choice?: string; transcript?: string };
  grade_detail: { stage_before: number; stage_after: number | null; is_retry: boolean; study_date: string; target_word_hit?: boolean };
  response_ms: number;
  created_at: string;
}

/** 학습 세션 */
export interface Session {
  id: string; study_date: string;
  started_at: string; ended_at: string | null;
  new_count: number; review_count: number;
}

/** 사용자 설정 */
export interface Settings {
  timezone: string;
  day_start_hour: number;
  daily_new_limit: number;
  review_cap: number;
  backlog_stop: number;
  no_new_weekday: number | null; // 0=일요일
  leech_threshold: number;
  leech_daily_cap: number;
  tts_rate: number;
  auto_advance_correct: boolean; // 정답이면 결과를 잠깐 보여 주고 자동으로 다음 문제
}

/** GET /api/study-records */
export interface StudyRecords {
  user_settings: Settings | null; // 한 번도 저장하지 않았으면 null
  user_progress: Progress[];
  attempts: Attempt[];
  study_sessions: Session[];
}
