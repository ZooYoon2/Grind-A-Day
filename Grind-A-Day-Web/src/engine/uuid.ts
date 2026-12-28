/**
 * 임의의 UUID(v4). crypto.randomUUID() 는 https 나 localhost 에서만 있어서, 집 안 주소(http://192.168…)로 열면 없다.
 * getRandomValues 는 http 에서도 된다.
 */
export function uuid(): string {
  const b = crypto.getRandomValues(new Uint8Array(16));
  b[6] = (b[6] & 0x0f) | 0x40;
  b[8] = (b[8] & 0x3f) | 0x80;
  const h = Array.from(b, (x) => x.toString(16).padStart(2, '0')).join('');
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
}
