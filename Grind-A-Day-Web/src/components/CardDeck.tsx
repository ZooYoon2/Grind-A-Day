// 새 단어 카드 덱: 좌우로 넘기며 공부하고, 마지막 장에서 "학습 완료" → 퀴즈
import { useEffect, useRef, useState } from 'react';
import type { Item } from '../engine/types';
import { WordCard } from './WordCard';

export function CardDeck({ items, ttsRate, onDone }: { items: Item[]; ttsRate: number; onDone: () => void }) {
  const [i, setI] = useState(0);
  const [drag, setDrag] = useState(0);
  const startX = useRef<number | null>(null);
  const startY = useRef(0);
  const last = items.length - 1;

  const go = (n: number) => setI(Math.max(0, Math.min(last, n)));

  // 키보드 ← →
  useEffect(() => {
    const h = (e: KeyboardEvent) => {
      if (e.key === 'ArrowRight') go(i + 1);
      if (e.key === 'ArrowLeft') go(i - 1);
    };
    window.addEventListener('keydown', h);
    return () => window.removeEventListener('keydown', h);
  }, [i]);

  // 터치 스와이프
  const onTouchStart = (e: React.TouchEvent) => { startX.current = e.touches[0].clientX; startY.current = e.touches[0].clientY; };
  const onTouchMove = (e: React.TouchEvent) => {
    if (startX.current === null) return;
    const dx = e.touches[0].clientX - startX.current;
    const dy = e.touches[0].clientY - startY.current;
    if (Math.abs(dx) > Math.abs(dy)) setDrag(dx);
  };
  const onTouchEnd = () => {
    if (drag < -50) go(i + 1);
    else if (drag > 50) go(i - 1);
    setDrag(0);
    startX.current = null;
  };

  return (
    <div className="deck">
      <div className="deck-head">
        <span className="muted sm">새 단어 카드를 넘기며 외워 보세요</span>
        <span className="deck-count">{i + 1} / {items.length}</span>
      </div>

      <div className="deck-viewport" onTouchStart={onTouchStart} onTouchMove={onTouchMove} onTouchEnd={onTouchEnd}>
        <div
          className="deck-track"
          style={{ transform: `translateX(calc(${-i * 100}% + ${drag}px))`, transition: drag ? 'none' : 'transform .25s ease' }}
        >
          {items.map((it, k) => (
            <div className="deck-slide" key={it.id} aria-hidden={k !== i}>
              {Math.abs(k - i) <= 1 && <WordCard item={it} ttsRate={ttsRate} />}
            </div>
          ))}
        </div>
      </div>

      <div className="deck-dots">
        {items.map((it, k) => (
          <button key={it.id} className={`dot-btn ${k === i ? 'on' : ''}`} onClick={() => go(k)} aria-label={`${k + 1}번째 카드`} />
        ))}
      </div>

      <div className="deck-nav">
        <button className="ghost" onClick={() => go(i - 1)} disabled={i === 0}>← 이전</button>
        {i < last
          ? <button className="primary" onClick={() => go(i + 1)}>다음 →</button>
          : <button className="primary" onClick={onDone}>학습 완료, 퀴즈 풀기</button>}
      </div>
      {i < last && (
        <button className="link-btn" onClick={onDone}>바로 퀴즈로 넘어가기</button>
      )}
    </div>
  );
}
