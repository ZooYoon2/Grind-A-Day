// 출제 순서: 카드(단어)별 문제들을 한 줄로 섞되, 같은 단어가 연달아 나오지 않게 한다.

function shuffle<T>(a: T[]): T[] {
  const r = [...a];
  for (let i = r.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [r[i], r[j]] = [r[j], r[i]];
  }
  return r;
}

/** 인식형 문제: 뜻 보고 단어 찾기 / 단어 보고 뜻 찾기 / 듣고 단어 찾기 */
const RECOGNITION = ['mc_en_ko', 'mc_ko_en', 'listen_pick'] as const;

/**
 * 단계의 시험이 인식형으로만 이루어져 있으면(당일·+1일 단계),
 * 정책에 고정된 조합 대신 인식형 3종 중 같은 개수(2개)를 단어마다 무작위로 고른다.
 * 그 밖의 단계(철자·빈칸·말하기)는 정책 그대로.
 * @param exists 해당 단어에 그 유형의 문제가 있는지
 */
export function pickFormats<F extends string>(tests: F[], exists: (f: F) => boolean): F[] {
  const pool = RECOGNITION as readonly string[];
  if (!tests.length || !tests.every((f) => pool.includes(f))) return tests;
  const avail = (pool as F[]).filter(exists);
  if (avail.length < tests.length) return tests;
  return shuffle(avail).slice(0, tests.length);
}

/**
 * 복습 단어는 단계와 상관없이 한 문제만 낸다 (같은 단어를 여러 방식으로 반복하지 않고 더 많은 단어를 보기 위해).
 * 후보: 단어 보고 뜻 고르기 / 뜻 보고 단어 고르기 / 철자 쓰기 중 하나를 무작위로.
 * 철자는 +14일(stage 4) 이상이면 힌트 없이, 그 전에는 첫 글자 힌트. 그 유형이 없으면 다른 철자 유형으로.
 * 후보가 하나도 없으면 정책의 첫 시험 하나.
 */
export function pickReviewFormat<F extends string>(stage: number, tests: F[], exists: (f: F) => boolean): F[] {
  const spell = (stage >= 4 ? ['spell_nohint', 'spell_hint'] : ['spell_hint', 'spell_nohint']) as F[];
  const cands = [...(['mc_en_ko', 'mc_ko_en'] as F[]).filter(exists), ...spell.filter(exists).slice(0, 1)];
  if (cands.length) return [cands[Math.floor(Math.random() * cands.length)]];
  return tests.slice(0, 1);
}

/**
 * 같은 itemId가 인접하지 않도록 무작위 배치 (가능한 한).
 * - 남은 문제가 가장 많은 단어가 "지금 안 뽑으면 인접을 피할 수 없는" 상황이면 그 단어를 먼저 뽑는다.
 * - 그 외에는 남은 개수에 비례한 확률로 무작위 선택.
 * @param lastItemId 바로 앞에 이미 출제된 문제의 단어 (이어 붙일 때)
 */
export function interleave<T extends { itemId: number }>(qs: T[], lastItemId?: number): T[] {
  const groups = new Map<number, T[]>();
  for (const q of shuffle(qs)) {
    const g = groups.get(q.itemId);
    if (g) g.push(q); else groups.set(q.itemId, [q]);
  }
  const out: T[] = [];
  let last = lastItemId;
  let rest = qs.length;
  while (rest > 0) {
    const entries = [...groups.entries()].filter(([, g]) => g.length > 0);
    const cands = entries.filter(([id]) => id !== last);
    let pick: number;
    if (!cands.length) {
      pick = entries[0][0]; // 피할 수 없음 (남은 게 한 단어뿐)
    } else {
      const [maxId, maxG] = cands.reduce((a, b) => (b[1].length > a[1].length ? b : a));
      if (maxG.length * 2 > rest) {
        pick = maxId;
      } else {
        let r = Math.random() * cands.reduce((s, [, g]) => s + g.length, 0);
        pick = cands[cands.length - 1][0];
        for (const [id, g] of cands) { r -= g.length; if (r < 0) { pick = id; break; } }
      }
    }
    out.push(groups.get(pick)!.shift()!);
    last = pick;
    rest--;
  }
  return out;
}
