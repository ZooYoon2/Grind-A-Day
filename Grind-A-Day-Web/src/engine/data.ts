import type { Dataset, Format, Question } from './types';

// 백엔드는 별도 서버(다른 포트/도메인)이므로 절대 주소로 부른다. 값은 빌드 시 환경 변수 VITE_API_BASE_URL.
// 비어 있으면(개발) 지금 페이지를 연 호스트의 8080 포트를 쓴다.
//  → localhost:5173 으로 열면 localhost:8080, Tailscale IP:5173 으로 열면 같은 IP:8080 으로 부른다.
const API_BASE = (import.meta.env.VITE_API_BASE_URL || `${location.protocol}//${location.hostname}:8080`).replace(/\/+$/, '');

/** 서버가 요청을 받고 거절함 (4xx, 5xx). 연결 자체가 안 된 경우는 fetch 가 던지는 TypeError 등으로 구분된다 */
export class ApiError extends Error {
  constructor(public status: number, message: string, public code?: string) { super(message); }
}

/** body 를 주면 JSON 으로 보낸다. 응답 본문이 없는 204 는 undefined */
export async function api<T = void>(path: string, method = 'GET', body?: unknown): Promise<T> {
  const res = await fetch(`${API_BASE}/api/${path}`, {
    method,
    headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  if (!res.ok) {
    const e = await res.json().catch(() => null);
    throw new ApiError(res.status, e?.message ?? `${path} 요청 실패 (${res.status})`, e?.code);
  }
  return res.status === 204 ? (undefined as T) : res.json();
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
  partOf = new Map<number, number>();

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
    for (const ci of ds.collectionItems) this.partOf.set(ci.item_id, ci.collection_id);
  }

  q(itemId: number, format: Format): Question | undefined {
    return this.byItemFormat.get(`${itemId}:${format}`);
  }
}
