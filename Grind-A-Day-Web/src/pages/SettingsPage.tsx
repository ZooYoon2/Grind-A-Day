import { useState } from 'react';
import { DEFAULT_SETTINGS, parseBackup } from '../engine/backup';
import { store } from '../engine/storage';
import { CONFIRM_REPLACE, ImportLegacy } from '../components/ImportLegacy';
import type { Dataset, Settings } from '../engine/types';

const WEEK = ['일', '월', '화', '수', '목', '금', '토'];

export function SettingsPage({ settings, onChange, meta }: {
  settings: Settings; onChange: (s: Settings) => void; meta: Dataset['meta'];
}) {
  const [s, setS] = useState(settings);
  const [msg, setMsg] = useState('');
  const num = (k: keyof Settings, min: number, max: number) => (
    <input type="number" min={min} max={max} value={s[k] as number}
      onChange={(e) => setS({ ...s, [k]: Math.max(min, Math.min(max, Number(e.target.value) || 0)) })} />
  );

  const save = () => { store.saveSettings(s); onChange(s); setMsg('저장했어요'); };

  const exportData = () => {
    const blob = new Blob([JSON.stringify(store.exportAll(), null, 1)], { type: 'application/json' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `vocab-backup-${new Date().toISOString().slice(0, 10)}.json`;
    a.click();
    URL.revokeObjectURL(a.href);
  };
  const importData = async (f: File) => {
    try {
      const d = parseBackup(JSON.parse(await f.text()));
      const replace = store.hasRecords();
      if (replace && !confirm(CONFIRM_REPLACE)) return;
      setMsg('불러오는 중…');
      await store.importRecords(d, replace);
      setMsg('불러왔어요. 새로고침합니다.');
      setTimeout(() => location.reload(), 600);
    } catch (e: any) { setMsg(`불러오지 못했어요. 파일은 그대로 있으니 다시 시도해 주세요. (${e.message})`); }
  };
  const reset = async () => {
    if (!confirm('학습 기록을 모두 지울까요? 되돌릴 수 없어요.')) return;
    try { await store.resetProgress(); location.reload(); } catch (e: any) { setMsg(`지우지 못했어요. (${e.message})`); }
  };

  return (
    <div className="page">
      <h3>학습량</h3>
      <div className="form">
        <label>하루 새 단어 {num('daily_new_limit', 0, 50)}</label>
        <label>하루 복습 단어 상한 (단어당 1문제) {num('review_cap', 10, 1000)}</label>
        <label>밀린 복습이 이 이상이면 새 단어 중단 {num('backlog_stop', 10, 1000)}</label>
        <label>새 단어 쉬는 요일
          <select value={s.no_new_weekday ?? ''} onChange={(e) => setS({ ...s, no_new_weekday: e.target.value === '' ? null : Number(e.target.value) })}>
            <option value="">없음</option>
            {WEEK.map((w, i) => <option key={i} value={i}>{w}요일</option>)}
          </select>
        </label>
        <label>난적 판정 오답 횟수 {num('leech_threshold', 1, 20)}</label>
        <label>난적 하루 최대 출제 {num('leech_daily_cap', 0, 50)}</label>
        <label>하루 시작 시각 (이 시각 전은 전날) {num('day_start_hour', 0, 23)}</label>
        <label>정답이면 자동으로 다음 문제
          <input type="checkbox" className="toggle" checked={s.auto_advance_correct}
            onChange={(e) => setS({ ...s, auto_advance_correct: e.target.checked })} />
        </label>
        <label>발음 속도
          <input type="range" min={0.6} max={1.2} step={0.05} value={s.tts_rate} onChange={(e) => setS({ ...s, tts_rate: Number(e.target.value) })} />
        </label>
      </div>
      <div className="row-btns">
        <button className="primary" onClick={save}>저장</button>
        <button className="ghost" onClick={() => setS(DEFAULT_SETTINGS)}>기본값</button>
      </div>

      <h3>내 학습 기록</h3>
      <p className="muted sm">기록은 서버에 저장돼서 어느 기기에서 열어도 같아요. 백업 파일을 받아 두면 나중에 다시 불러올 수 있어요.</p>
      <ImportLegacy />
      <div className="row-btns">
        <button className="ghost" onClick={exportData}>백업 내보내기</button>
        <label className="ghost file-btn">백업 불러오기
          <input type="file" accept="application/json" onChange={(e) => e.target.files?.[0] && importData(e.target.files[0])} />
        </label>
        <button className="danger" onClick={reset}>기록 초기화</button>
      </div>
      {msg && <div className="notice">{msg}</div>}

      <p className="muted sm footer-meta">데이터: 단어 {meta.counts.items}개 · 문제 {meta.counts.questions}개</p>
    </div>
  );
}
