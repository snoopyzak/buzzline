import { useEffect, useState } from "react";

let offset = 0;

/** Every snapshot carries the server time; deadlines are compared on the server's clock. */
export function syncClock(serverNow: number) {
  offset = serverNow - Date.now();
}

export function serverNow() {
  return Date.now() + offset;
}

/** Milliseconds left until `endsAt` (server time), updated every animation frame. */
export function useRemaining(endsAt: number | undefined) {
  const [left, setLeft] = useState(() => (endsAt ? Math.max(0, endsAt - serverNow()) : 0));
  useEffect(() => {
    if (!endsAt) return;
    let frame = 0;
    const tick = () => {
      const l = Math.max(0, endsAt - serverNow());
      setLeft(l);
      if (l > 0) frame = requestAnimationFrame(tick);
    };
    tick();
    return () => cancelAnimationFrame(frame);
  }, [endsAt]);
  return left;
}
