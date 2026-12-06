import type { Dataset, Format, Question } from './types';

// 백엔드는 별도 서버(다른 포트/도메인)이므로 절대 주소로 부른다. 값은 빌드 시 환경 변수 VITE_API_BASE_URL.
// 비어 있으면(개발) 지금 페이지를 연 호스트의 8080 포트를 쓴다.
//  → localhost:5173 으로 열면 localhost:8080, Tailscale IP:5173 으로 열면 같은 IP:8080 으로 부른다.
const API_BASE = (import.meta.env.VITE_API_BASE_URL || `${location.protocol}//${location.hostname}:8080`).replace(/\/+$/, '');

async function api<T>(path: string): Promise<T> {
  const res = await fetch(`${API_BASE}/api/${path}`);
  if (!res.ok) throw new Error(`${path} 로드 실패 (${res.status})`);
  return res.json();
}

export async function loadDataset(): Promise<Dataset> {
  const [items, questions, questionItems, explanations, policies, collections, collectionItems, meta] = await Promise.all([
    api<Dataset['items']>('items'),
    api<Dataset['questions']>('questions'),
    api<Dataset['questionItems']>('question-items'),
    api<Dataset['explanations']>('explanations'),
    api<Dataset['policies']>('study-policies'),
    api<Dataset['collections']>('collections'),
    api<Dataset['collectionItems']>('collection-items'),
    api<Dataset['meta']>('meta'),
  ]);
  return { items, questions, questionItems, explanations, policies, collections, collectionItems, meta };
}
/** 조회용 인덱스 */
export class Index {
  item = new Map<number, Dataset['items'][number]>();
  question = new Map<number, Question>();
  byItemFormat = new Map<string, Question>();
  explanation = new Map<number, Dataset['explanations'][number][]>();
  dayOf = new Map<number, number>();

  constructor(public ds: Dataset) {
    for (const i of ds.items) this.item.set(i.id, i);
    for (const q of ds.questions) this.question.set(q.id, q);
    for (const qi of ds.questionItems) {
      const q = this.question.get(qi.question_id);
      if (q) this.byItemFormat.set(`${qi.item_id}:${q.format}`, q);
    }
    for (const e of ds.explanations) {
      const arr = this.explanation.get(e.question_id) ?? [];
      arr.push(e); this.explanation.set(e.question_id, arr);
    }
    for (const ci of ds.collectionItems) this.dayOf.set(ci.item_id, ci.collection_id);
  }

  q(itemId: number, format: Format): Question | undefined {
    return this.byItemFormat.get(`${itemId}:${format}`);
  }
}
