import { useEffect, useMemo, useRef, useState } from 'react';
import type { Index } from '../engine/data';
import { grade, worst, type GradeResult } from '../engine/grader';
import { newProgress, planToday, transition, USER_ID, type CardTask } from '../engine/scheduler';
import { store } from '../engine/storage';
import type { Attempt, Format, Outcome, Session, Settings } from '../engine/types';
import { interleave, pickFormats, pickReviewFormat } from '../engine/order';
import { QuestionView, type AnswerPayload } from '../components/QuestionView';
import { highlight } from '../components/WordCard';
import { CardDeck } from '../components/CardDeck';
import { speak } from '../engine/speech';

/** 카드 = 한 단어의 한 회차 (retry마다 새 카드) */
interface Card extends CardTask { key: string; retry: number }
/** 출제 단위 = 카드의 문제 하나. 큐에서는 단어끼리 섞여 나온다 */
interface QItem { itemId: number; format: Format; card: Card }
interface Feedback { res: GradeResult; explanation: string }

const LABEL: Record<Outcome, string> = {
  correct: '정답', slow_correct: '정답 (8초 초과 → 단계 유지)', near_miss: '아깝다! 한 글자 차이', wrong: '오답', ungraded: '완료',
};

export function Study({ index, settings, today, mode, onExit }: {
  index: Index; settings: Settings; today: string; mode: 'all' | 'review'; onExit: () => void;
}) {
  const policy = index.ds.policies[0];
  // 카드별 진행 상태: 받은 결과들, 아직 안 푼 문제 수
  const cardState = useRef(new Map<string, { outcomes: Outcome[]; left: number }>());
  const cardQuestions = (c: Card): QItem[] => {
    cardState.current.set(c.key, { outcomes: [], left: c.formats.length });
    return c.formats.map((format) => ({ itemId: c.itemId, format, card: c }));
  };
  const initial = useMemo(() => {
    const plan = planToday(index.ds, store.progress(), settings, today);
    // 새 단어(먼저 카드 덱으로 공부) + 복습을 문제 단위로 섞는다. 같은 단어는 연달아 나오지 않게.
    // 새 단어는 단계 시험을 모두(2문제), 복습 단어는 한 문제만.
    const exists = (id: number) => (f: Format) => !!index.q(id, f);
    const cards: Card[] = [...(mode === 'all' ? plan.news : []), ...plan.reviews]
      .map((t) => ({
        ...t, key: `${t.itemId}#0`, retry: 0,
        formats: t.isNew ? pickFormats(t.formats, exists(t.itemId)) : pickReviewFormat(t.stage, t.formats, exists(t.itemId)),
      }));
    return { cards, questions: interleave(cards.flatMap(cardQuestions)) };
  }, []);

  const [queue, setQueue] = useState<QItem[]>(initial.questions);
  const [pos, setPos] = useState(0);
  const newItems = useMemo(() => initial.cards.filter((t) => t.isNew).map((t) => index.item.get(t.itemId)!), []);
  const [phase, setPhase] = useState<'cards' | 'quiz'>(newItems.length ? 'cards' : 'quiz');
  const [feedback, setFeedback] = useState<Feedback | null>(null);
  const [chosen, setChosen] = useState<string | undefined>();
  const stats = useRef({ correct: 0, wrong: 0, newDone: 0, reviewDone: 0 });
  const session = useRef<Session | null>(null);
  const nextAttemptId = useRef((store.attempts().at(-1)?.id ?? 0) + 1);

  const advanceRef = useRef<() => void>(() => {});
  const feedbackSeq = useRef(0);
  const cur = queue[pos];
  const task = cur?.card;
  const done = pos >= queue.length;

  // Enter로 다음
  useEffect(() => {
    if (!feedback) return;
    const h = (e: KeyboardEvent) => { if (e.key === 'Enter') { e.preventDefault(); advanceRef.current(); } };
    const t = setTimeout(() => window.addEventListener('keydown', h), 150);
    return () => { clearTimeout(t); window.removeEventListener('keydown', h); };
  }, [feedback]);

  // 세션 행 생성 / 종료
  useEffect(() => {
    const sessions = store.sessions();
    const s: Session = {
      id: (sessions.at(-1)?.id ?? 0) + 1, user_id: USER_ID, study_date: today,
      started_at: new Date().toISOString(), ended_at: null, new_count: 0, review_count: 0,
    };
    session.current = s;
    store.saveSessions([...sessions, s]);
    return () => closeSession();
  }, []);

  function closeSession() {
    const s = session.current; if (!s) return;
    s.ended_at = new Date().toISOString();
    s.new_count = stats.current.newDone; s.review_count = stats.current.reviewDone;
    store.saveSessions(store.sessions().map((x) => (x.id === s.id ? s : x)));
  }

  if (!initial.questions.length) {
    return (
      <div className="page center">
        <h2>오늘 할 학습이 없어요 🎉</h2>
        <p className="muted">내일 다시 만나요. 단어장에서 미리 훑어봐도 좋아요.</p>
        <button className="primary" onClick={onExit}>홈으로</button>
      </div>
    );
  }

  if (done) {
    const s = stats.current;
    return (
      <div className="page center">
        <h2>오늘 학습 완료!</h2>
        <div className="summary">
          <div><b>{s.newDone}</b><span>새 단어</span></div>
          <div><b>{s.reviewDone}</b><span>복습</span></div>
          <div><b>{s.correct}</b><span>정답</span></div>
          <div><b>{s.wrong}</b><span>오답</span></div>
        </div>
        <button className="primary" onClick={() => { closeSession(); onExit(); }}>홈으로</button>
      </div>
    );
  }

  /** 카드 덱 "학습 완료": 새 단어를 학습 시작 상태(stage 0)로 등록하고 퀴즈로 */
  function finishCards() {
    const all = store.progress();
    for (const it of newItems) if (!all[it.id]) all[it.id] = newProgress(it.id, policy, today);
    store.saveProgress(all);
    setPhase('quiz');
  }

  if (phase === 'cards') {
    return (
      <div className="page study">
        <div className="study-top">
          <button className="ghost sm" onClick={() => { closeSession(); onExit(); }}>✕ 그만하기</button>
          <span className="badge new">새 단어 {newItems.length}개</span>
          {initial.cards.length > newItems.length && <span className="muted sm">복습 {initial.cards.length - newItems.length}개도 퀴즈에 섞여 나와요</span>}
        </div>
        <CardDeck items={newItems} ttsRate={settings.tts_rate} onDone={finishCards} />
      </div>
    );
  }

  const item = index.item.get(task.itemId)!;
  const format = cur.format;
  const q = index.q(task.itemId, format);

  function answer(a: AnswerPayload) {
    if (!q || feedback) return;
    setChosen(a.choice);
    const res = grade(q, { choice: a.choice, text: a.text, responseMs: a.responseMs });
    const stageBefore = store.progress()[task.itemId]?.state.stage ?? 0;
    const target = item.title.toLowerCase();
    const row: Attempt = {
      id: nextAttemptId.current++, user_id: USER_ID, question_id: q.id, session_id: session.current!.id,
      grade_status: 'graded', outcome: res.outcome, score: res.score,
      response: a.transcript !== undefined ? { transcript: a.transcript } : a.choice ? { choice: a.choice } : { text: a.text },
      grade_detail: {
        stage_before: stageBefore, stage_after: null, is_retry: task.retry > 0, study_date: today,
        ...(a.transcript !== undefined ? { target_word_hit: a.transcript.toLowerCase().includes(target.split(' ')[0]) } : {}),
      },
      response_ms: a.responseMs, created_at: new Date().toISOString(),
    };
    if (res.outcome === 'correct' || res.outcome === 'slow_correct') stats.current.correct++;
    else if (res.outcome !== 'ungraded') stats.current.wrong++;

    row.grade_detail.stage_after = completeQuestion(res.outcome);
    store.appendAttempts([row]);

    if (res.outcome === 'ungraded') { advance(); return; }
    const exp = index.explanation.get(q.id)?.map((e) => e.body).join(' ') ?? '';
    setFeedback({ res, explanation: exp });
    // 정답 자동 넘김 (설정 옵션, 기본 꺼짐)
    const seq = ++feedbackSeq.current;
    if (settings.auto_advance_correct && res.outcome === 'correct') {
      setTimeout(() => { if (feedbackSeq.current === seq) advanceRef.current(); }, 900);
    }
  }

  /**
   * 현재 문제를 카드에 반영. 카드의 마지막 문제였다면 단계 판정 + (틀렸으면) 재출제 예약.
   * 반환: 단계가 바뀐 경우 stage_after, 아니면 null
   */
  function completeQuestion(outcome: Outcome | null): number | null {
    const st = cardState.current.get(task.key)!;
    if (outcome) st.outcomes.push(outcome);
    st.left--;
    if (st.left > 0) return null;
    const w = worst(st.outcomes);
    // 틀린 카드는 남은 문제들 사이에 다시 섞어 재출제 (단계 변동 없음, 최대 2회)
    if ((w === 'wrong' || w === 'near_miss') && task.retry < 2) {
      const graded = task.formats.filter((f) => index.q(task.itemId, f)?.answer_type !== 'ungraded');
      const again: Card = {
        ...task, isNew: false, formats: graded.length ? graded : task.formats,
        retry: task.retry + 1, key: `${task.itemId}#${task.retry + 1}`,
      };
      const at = pos;
      setQueue((qq) => [...qq.slice(0, at + 1), ...interleave([...qq.slice(at + 1), ...cardQuestions(again)], task.itemId)]);
    }
    return task.retry === 0 ? finalizeCard(w) : null;
  }

  /** 단계 판정 (카드의 마지막 문제 직후 1회). 반환: stage_after */
  function finalizeCard(result: Outcome): number {
    const all = store.progress();
    const p = all[task.itemId] ?? newProgress(task.itemId, policy, today);
    const next = transition(p, result, policy, settings, today, new Date());
    all[task.itemId] = next;
    store.saveProgress(all);
    if (task.isNew) stats.current.newDone++; else stats.current.reviewDone++;
    return next.state.stage;
  }

  function advance() {
    feedbackSeq.current++;
    setFeedback(null);
    setChosen(undefined);
    setPos((x) => x + 1);
  }
  advanceRef.current = advance;

  const primary = item.note.examples.find((e) => e.role === 'primary')!;
  const ok = feedback && (feedback.res.outcome === 'correct' || feedback.res.outcome === 'slow_correct');

  return (
    <div className="page study">
      <div className="study-top">
        <button className="ghost sm" onClick={() => { closeSession(); onExit(); }}>✕ 그만하기</button>
        <div className="progress-bar"><div style={{ width: `${(pos / queue.length) * 100}%` }} /></div>
        <span className="muted sm">{pos + 1} / {queue.length}</span>
      </div>
      <div className="badges">
        {task.isNew && task.retry === 0 && <span className="badge new">새 단어</span>}
        {!task.isNew && task.retry === 0 && <span className="badge">복습 · {policy.params.stages[task.stage].label}</span>}
        {task.retry > 0 && <span className="badge warn">다시 풀기</span>}
        {store.progress()[task.itemId]?.state.is_leech && <span className="badge danger">난적</span>}
      </div>

      {q ? (
        <>
          <QuestionView q={q} ttsRate={settings.tts_rate} onAnswer={answer} disabled={!!feedback} chosen={chosen} />
          {feedback && (
            <div className={`feedback ${ok ? 'ok' : feedback.res.outcome === 'near_miss' ? 'near' : 'bad'}`}>
              <div className="fb-title">{LABEL[feedback.res.outcome]}</div>
              {!ok && <div className="fb-answer">정답: <b>{feedback.res.expected}</b></div>}
              <div className="fb-exp">{feedback.explanation}</div>
              <div className="fb-ex">
                <button className="icon-btn sm" onClick={() => speak(primary.en, settings.tts_rate)} aria-label="예문 듣기">🔊</button>
                <span>{highlight(primary.en, primary.blank)}</span>
              </div>
              <button className="primary block" onClick={() => advanceRef.current()}>다음 (Enter)</button>
            </div>
          )}
        </>
      ) : (
        <div className="page center"><p>문제를 찾을 수 없어요 ({format})</p><button onClick={() => { completeQuestion(null); advance(); }}>건너뛰기</button></div>
      )}
    </div>
  );
}
