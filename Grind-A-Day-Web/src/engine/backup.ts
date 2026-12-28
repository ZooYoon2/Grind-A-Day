// 백업 파일과 예전 브라우저 기록(localStorage)을 서버로 보낼 모양으로 바꾼다. 순수 함수라 selftest 로 확인한다.
import type { Attempt, Progress, Session, Settings } from './types';
import { uuid } from './uuid';

export const DEFAULT_SETTINGS: Settings = {
  timezone: 'Asia/Seoul',
  day_start_hour: 4,
  daily_new_limit: 12,
  review_cap: 160, // 복습 단어 수 (단어당 1문제)
  backlog_stop: 100,
  no_new_weekday: null,
  leech_threshold: 3,
  leech_daily_cap: 5,
  tts_rate: 0.9,
  auto_advance_correct: false,
};

export interface ImportData { settings: Settings; progress: Progress[]; sessions: Session[]; attempts: Attempt[] }

/**
 * schema_version 1: localStorage 시절. 세션·답안 id 가 1, 2, 3 … 이었다. 2: 서버 저장 이후 (id 가 uuid).
 * 어느 쪽이든 id 를 새로 매긴다. 답안이 가리키는 세션은 새 id 로 이어 준다.
 */
export function parseBackup(data: any): ImportData {
  if (!data || (data.schema_version !== 1 && data.schema_version !== 2)) throw new Error('지원하지 않는 백업 파일이에요');
  const sessionId = new Map<unknown, string>();
  const sessions: Session[] = (data.study_sessions ?? []).map((s: any) => {
    const id = uuid();
    sessionId.set(s.id, id);
    return {
      id, study_date: s.study_date, started_at: s.started_at, ended_at: s.ended_at ?? null,
      new_count: s.new_count ?? 0, review_count: s.review_count ?? 0,
    };
  });
  const progress: Progress[] = (data.user_progress ?? []).map((p: any) => ({
    item_id: p.item_id, policy_id: p.policy_id, status: p.status, due_date: p.due_date ?? null, state: p.state,
  }));
  const attempts: Attempt[] = (data.attempts ?? []).map((a: any) => ({
    id: uuid(), question_id: a.question_id, session_id: sessionId.get(a.session_id) ?? null,
    outcome: a.outcome, score: a.score ?? null, response: a.response ?? {}, grade_detail: a.grade_detail,
    response_ms: Math.max(0, Math.round(a.response_ms ?? 0)), created_at: a.created_at,
  }));
  return { settings: { ...DEFAULT_SETTINGS, ...(data.user_settings ?? {}) }, progress, sessions, attempts };
}

// ---------- 예전 버전이 이 브라우저에 남긴 기록 ----------
const read = (key: string): any => { try { return JSON.parse(localStorage.getItem(key) ?? 'null'); } catch { return null; } };

/** 아직 서버로 옮기지 않은 기록이 있으면 백업 파일(v1)과 같은 모양으로 돌려준다 */
export function readLegacyRecords(): unknown | null {
  if (read('vsrs.moved_to_server')) return null;
  const progress = Object.values(read('vsrs.user_progress') ?? {});
  const attempts = read('vsrs.attempts') ?? [];
  if (!progress.length && !attempts.length) return null;
  const settings = read('vsrs.user_settings') ?? {};
  // 2026-12-20 복습이 단어당 1문제로 바뀌며 상한이 2배가 됐다. 그 뒤로 한 번도 안 연 브라우저면 아직 옛 값이다
  if (typeof settings.review_cap === 'number' && !(read('vsrs.migrations') ?? []).includes('review_one_question')) {
    settings.review_cap = Math.min(1000, settings.review_cap * 2);
  }
  return { schema_version: 1, user_settings: settings, user_progress: progress, attempts, study_sessions: read('vsrs.study_sessions') ?? [] };
}

/** 옮겼거나 옮기지 않기로 했을 때. 원본은 지우지 않고 표시만 남긴다 */
export function markLegacyMoved() {
  localStorage.setItem('vsrs.moved_to_server', JSON.stringify(new Date().toISOString()));
}
