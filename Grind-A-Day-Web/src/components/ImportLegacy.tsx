import { useState } from 'react';
import { markLegacyMoved, parseBackup, readLegacyRecords } from '../engine/backup';
import { store } from '../engine/storage';

export const CONFIRM_REPLACE = '서버에 이미 학습 기록이 있어요. 지우고 이 기록으로 바꿀까요? 되돌릴 수 없어요.';

/** 예전 버전이 이 브라우저에 남긴 기록이 있을 때만 보인다 */
export function ImportLegacy() {
  const [legacy] = useState(readLegacyRecords);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  if (!legacy) return null;
  const d = parseBackup(legacy);

  const move = async () => {
    const replace = store.hasRecords();
    if (replace && !confirm(CONFIRM_REPLACE)) return;
    setBusy(true); setError('');
    try { await store.importRecords(d, replace); markLegacyMoved(); location.reload(); }
    catch (e: any) { setError(`옮기지 못했어요. 이 브라우저의 기록은 그대로 있으니 다시 눌러 주세요. (${e.message})`); setBusy(false); }
  };
  return (
    <div className="notice">
      이 브라우저에 예전 학습 기록이 있어요 (단어 {d.progress.length}개, 답안 {d.attempts.length}개).
      <button className="block" disabled={busy} onClick={move}>{busy ? '옮기는 중…' : '서버로 옮기기'}</button>
      {error && <div>{error}</div>}
    </div>
  );
}
