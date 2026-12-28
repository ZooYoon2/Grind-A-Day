// 학습 기록 저장소. 원본은 서버 DB 이고, 여기에는 화면이 바로 읽을 수 있는 사본을 메모리에 둔다.
//  읽기: 시작할 때 GET /api/study-records 로 한 번에 받아 온다.
//  쓰기: 사본을 먼저 고치고, 같은 내용을 outbox 로 서버에 보낸다.
import { DEFAULT_SETTINGS, type ImportData } from './backup';
import { api } from './data';
import { flush, outboxStatus, restoreOutbox, send } from './outbox';
import type { Attempt, Progress, Session, Settings, StudyRecords } from './types';

let settings: Settings = DEFAULT_SETTINGS;
let progress: Record<number, Progress> = {};
let attempts: Attempt[] = [];
let sessions: Session[] = [];
let writes = 0; // 쓸 때마다 1 늘어난다. 새로 고치는 동안 쓴 것이 있는지 보려고

const byItem = (rows: Progress[]) => Object.fromEntries(rows.map((p) => [p.item_id, p])) as Record<number, Progress>;

function apply(r: StudyRecords) {
  settings = { ...DEFAULT_SETTINGS, ...(r.user_settings ?? {}) };
  progress = byItem(r.user_progress);
  attempts = r.attempts;
  sessions = r.study_sessions;
}

/** 못 보낸 것부터 보낸다. 먼저 읽으면 방금 푼 단어가 안 푼 것으로 보인다 */
async function settle() {
  await flush();
  if (outboxStatus().pending) throw new Error('아직 저장하지 못한 기록이 있어요. 서버 연결을 확인해 주세요');
}

export const store = {
  /** 앱을 열 때 1회 */
  async load() {
    restoreOutbox();
    await settle();
    apply(await api<StudyRecords>('study-records'));
  },
  /** 다른 기기에서 바뀐 내용 받기. 바뀐 사본을 쓰게 됐으면 true */
  async refresh(): Promise<boolean> {
    if (outboxStatus().pending) return false;
    const before = writes;
    const r = await api<StudyRecords>('study-records');
    if (writes !== before) return false; // 받는 사이 새로 쓴 것이 있으면 받은 것은 이미 옛 내용이다
    apply(r);
    return true;
  },

  settings: () => settings,
  progress: () => progress,
  attempts: () => attempts,
  hasRecords: () => attempts.length > 0 || Object.keys(progress).length > 0,

  saveSettings(s: Settings) {
    writes++;
    settings = s;
    send('PUT', 'settings', s);
  },
  /** 세션 시작과 종료. 같은 id 로 다시 보내면 고쳐진다 */
  saveSession(s: Session) {
    writes++;
    sessions = [...sessions.filter((x) => x.id !== s.id), { ...s }];
    send('PUT', `study-sessions/${s.id}`, s);
  },
  /** 새 단어를 "학습 시작"으로 등록 */
  startWords(rows: Progress[]) {
    if (!rows.length) return;
    writes++;
    progress = { ...progress, ...byItem(rows) };
    send('PUT', 'progress', { user_progress: rows });
  },
  /** 답안 1건과, 그 답으로 단계가 바뀌었다면 진도까지 한 번에 */
  recordAttempt(a: Attempt, changed: Progress | null) {
    writes++;
    attempts = [...attempts, a];
    if (changed) progress = { ...progress, [changed.item_id]: changed };
    send('POST', 'attempts', { attempts: [a], user_progress: changed ? [changed] : [] });
  },

  exportAll: () => ({
    exported_at: new Date().toISOString(),
    schema_version: 2,
    user_settings: settings,
    user_progress: Object.values(progress),
    attempts,
    study_sessions: sessions,
  }),

  /** 백업 파일이나 예전 브라우저 기록을 서버로 옮긴다. replace: 서버에 있는 기록을 지우고 넣는다 */
  async importRecords(d: ImportData, replace: boolean) {
    await settle();
    writes++;
    await api('study-records/import', 'POST', {
      replace, user_settings: d.settings, user_progress: d.progress, study_sessions: d.sessions,
    });
    // 운영 nginx 는 요청 하나를 1MB 까지만 받는다. 답안은 1건이 약 300바이트라 나눠 보낸다
    for (let i = 0; i < d.attempts.length; i += 1000) {
      await api('attempts', 'POST', { attempts: d.attempts.slice(i, i + 1000) });
    }
    apply(await api<StudyRecords>('study-records'));
  },
  async resetProgress() {
    await settle();
    writes++;
    await api('study-records', 'DELETE');
    progress = {}; attempts = []; sessions = [];
  },
};
