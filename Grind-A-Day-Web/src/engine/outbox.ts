// 보낼 편지함: 저장 요청을 순서대로 하나씩 서버에 보낸다.
//
// 답을 누를 때마다 응답을 기다리면 화면이 멈칫하므로, 화면은 먼저 넘어가고 저장은 뒤에서 한다.
// 연결이 끊기면 다시 보낸다. 그 사이 창을 닫아도 잃지 않도록 localStorage 에 적어 두고, 다음에 열 때 이어서 보낸다.
// 같은 요청이 두 번 가도 서버가 한 번만 저장하므로(API 명세 "멱등") 다시 보내도 안전하다.
import { api, ApiError } from './data';
import { uuid } from './uuid';

interface Entry { key: string; method: string; path: string; body: unknown; stored: boolean }
export interface OutboxStatus {
  pending: number;   // 아직 못 보낸 요청 수
  failing: boolean;  // 마지막 시도가 실패해서 다시 시도하는 중
  rejected: number;  // 서버가 거절해서 저장하지 못한 요청 수
}

const PREFIX = 'gad.outbox.';
/** 내용이 잘못돼서 다시 보내도 결과가 같은 응답. 403 이나 5xx 는 서버 설정이나 상태 문제라 고쳐질 때까지 다시 보낸다 */
const REFUSED = new Set([400, 404, 409, 413]);
const queue: Entry[] = [];
let failing = false;
let rejected = 0;
let running: Promise<void> | null = null;
let retry: ReturnType<typeof setTimeout> | undefined;
let delay = 2000;
let status: OutboxStatus = { pending: 0, failing: false, rejected: 0 };
const listeners = new Set<() => void>();

function changed() {
  status = { pending: queue.length, failing, rejected };
  listeners.forEach((f) => f());
}

// React 의 useSyncExternalStore 용
export const subscribeOutbox = (f: () => void) => { listeners.add(f); return () => { listeners.delete(f); }; };
export const outboxStatus = () => status;

/** 지난번에 못 보낸 것을 불러온다. 키가 시각으로 시작해서 정렬하면 보낸 순서가 된다 */
export function restoreOutbox() {
  const keys = Object.keys(localStorage).filter((k) => k.startsWith(PREFIX) && !queue.some((e) => e.key === k)).sort();
  for (const key of keys) {
    try { queue.push({ ...JSON.parse(localStorage.getItem(key)!), key, stored: true }); } catch { localStorage.removeItem(key); }
  }
  changed();
}

let seq = 0;
export function send(method: string, path: string, body: unknown) {
  const key = `${PREFIX}${Date.now()}.${String(seq++).padStart(6, '0')}.${uuid().slice(0, 8)}`;
  let stored = true;
  try { localStorage.setItem(key, JSON.stringify({ method, path, body })); } catch { stored = false; } // 저장 공간이 없어도 보내기는 한다
  queue.push({ key, method, path, body: JSON.parse(JSON.stringify(body)), stored });
  changed();
  void flush();
}

/** 쌓인 요청을 모두 보낸다. 실패하면 멈추고 잠시 뒤 다시 시도한다 */
export function flush(): Promise<void> {
  running ??= run().finally(() => { running = null; });
  return running;
}

async function run() {
  clearTimeout(retry);
  while (queue.length) {
    const e = queue[0];
    // 같은 편지함을 보는 다른 탭이 이미 보냈으면 건너뛴다
    if (!e.stored || localStorage.getItem(e.key) !== null) {
      try {
        await api(e.path, e.method, e.body);
      } catch (err) {
        const refused = err instanceof ApiError && REFUSED.has(err.status);
        if (!refused) {
          failing = true;
          retry = setTimeout(flush, delay);
          delay = Math.min(30000, delay * 2);
          changed();
          return;
        }
        // 값이 잘못돼 거절된 요청은 다시 보내도 같다. 붙잡고 있으면 뒤의 것까지 막히므로 버리고 화면에 알린다
        console.error('서버가 저장을 거절함', e.method, e.path, e.body, err);
        rejected++;
      }
    }
    localStorage.removeItem(e.key);
    queue.shift();
    failing = false;
    delay = 2000;
    changed();
  }
}
