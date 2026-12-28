import { useSyncExternalStore } from 'react';
import { flush, outboxStatus, subscribeOutbox } from '../engine/outbox';

/** 저장이 밀리거나 거절됐을 때만 화면 위에 보인다 */
export function SaveStatus() {
  const s = useSyncExternalStore(subscribeOutbox, outboxStatus);
  if (!s.failing && !s.rejected) return null;
  return (
    <div className="save-status">
      {s.failing
        ? <>서버에 연결하지 못해 {s.pending}건을 아직 저장하지 못했어요. 연결되면 자동으로 저장해요. <button className="sm" onClick={() => void flush()}>지금 다시 시도</button></>
        : <>서버가 {s.rejected}건의 저장을 거절했어요. 새로고침하면 서버에 저장된 기록이 보여요.</>}
    </div>
  );
}
