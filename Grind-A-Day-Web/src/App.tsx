import { useCallback, useEffect, useState } from 'react';
import { Index, loadDataset } from './engine/data';
import { studyDate } from './engine/dates';
import { store } from './engine/storage';
import type { Settings } from './engine/types';
import { Home } from './pages/Home';
import { Study } from './pages/Study';
import { WordList } from './pages/WordList';
import { Stats } from './pages/Stats';
import { SettingsPage } from './pages/SettingsPage';
import { SaveStatus } from './components/SaveStatus';

type Tab = 'home' | 'words' | 'stats' | 'settings';
const TABS: [Tab, string][] = [['home', '홈'], ['words', '단어장'], ['stats', '기록'], ['settings', '설정']];

export default function App() {
  const [index, setIndex] = useState<Index | null>(null);
  const [error, setError] = useState('');
  const [tab, setTab] = useState<Tab>('home');
  const [study, setStudy] = useState<null | 'all' | 'review'>(null);
  const [settings, setSettings] = useState<Settings>(store.settings());
  const [tick, setTick] = useState(0);

  // 콘텐츠(단어, 문제)와 내 학습 기록을 함께 받는다. 둘 다 있어야 오늘 할 일을 계산할 수 있다
  const load = useCallback(() => {
    setError('');
    Promise.all([loadDataset(), store.load()])
      .then(([ds]) => { setSettings(store.settings()); setIndex(new Index(ds)); })
      .catch((e) => setError(String(e.message ?? e)));
  }, []);
  useEffect(load, [load]);

  // 다른 기기에서 공부하고 돌아왔을 때: 이 탭이 다시 보이면 기록을 새로 받는다.
  // 학습 중이거나 설정을 고치는 중에는 하던 것이 초기화되므로 하지 않는다
  const canRefresh = !!index && !study && (tab === 'home' || tab === 'stats');
  useEffect(() => {
    if (!canRefresh) return;
    const onVisible = () => {
      if (document.visibilityState !== 'visible') return;
      store.refresh().then((ok) => { if (ok) { setSettings(store.settings()); setTick((t) => t + 1); } }).catch(() => {});
    };
    document.addEventListener('visibilitychange', onVisible);
    return () => document.removeEventListener('visibilitychange', onVisible);
  }, [canRefresh]);

  if (error) return <div className="page center"><h2>데이터를 불러오지 못했어요</h2><p className="muted">{error}</p><button className="primary" onClick={load}>다시 시도</button></div>;
  if (!index) return <div className="page center muted">불러오는 중…</div>;

  const today = studyDate(new Date(), settings.timezone, settings.day_start_hour);

  if (study) {
    return <><SaveStatus /><Study key={tick} index={index} settings={settings} today={today} mode={study}
      onExit={() => { setStudy(null); setTick((t) => t + 1); }} /></>;
  }

  return (
    <div className="app">
      <SaveStatus />
      <header className="top"><span className="logo">영단어 SRS</span><span className="muted sm">1단계 기초 · {index.ds.collections.length} Parts</span></header>
      <main key={tick}>
        {tab === 'home' && <Home index={index} settings={settings} today={today} onStart={setStudy} />}
        {tab === 'words' && <WordList index={index} settings={settings} />}
        {tab === 'stats' && <Stats index={index} today={today} />}
        {tab === 'settings' && <SettingsPage settings={settings} onChange={setSettings} meta={index.ds.meta} />}
      </main>
      <nav className="tabs">
        {TABS.map(([t, label]) => (
          <button key={t} className={tab === t ? 'on' : ''} onClick={() => setTab(t)}>{label}</button>
        ))}
      </nav>
    </div>
  );
}
