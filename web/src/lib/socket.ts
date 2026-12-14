import { useEffect, useRef, useState } from "react";
import type { ServerMessage } from "./types";

export type SocketStatus = "connecting" | "open" | "reconnecting" | "closed";

/**
 * A WebSocket that reconnects with backoff. `hello` runs on every (re)connect, so the server can
 * re-attach this screen to its game; the server answers with a fresh snapshot, so nothing is lost.
 */
export function useGameSocket(
  enabled: boolean,
  hello: (send: (msg: object) => void) => void,
  onMessage: (msg: ServerMessage) => void,
) {
  const [status, setStatus] = useState<SocketStatus>("connecting");
  const ws = useRef<WebSocket | null>(null);
  const handlers = useRef({ hello, onMessage });
  handlers.current = { hello, onMessage };
  const stopped = useRef(false);

  useEffect(() => {
    if (!enabled) return;
    stopped.current = false;
    let attempt = 0;
    let retry: number | undefined;
    let ping: number | undefined;

    const connect = () => {
      const proto = location.protocol === "https:" ? "wss" : "ws";
      const socket = new WebSocket(`${proto}://${location.host}/ws`);
      ws.current = socket;
      socket.onopen = () => {
        attempt = 0;
        setStatus("open");
        handlers.current.hello((m) => socket.send(JSON.stringify(m)));
        ping = window.setInterval(() => socket.send('{"type":"ping"}'), 25_000);
      };
      socket.onmessage = (e) => {
        try {
          handlers.current.onMessage(JSON.parse(e.data));
        } catch {
          /* ignore malformed frames */
        }
      };
      socket.onclose = () => {
        clearInterval(ping);
        if (stopped.current) return setStatus("closed");
        setStatus("reconnecting");
        retry = window.setTimeout(connect, Math.min(5000, 400 * 2 ** attempt++));
      };
    };
    connect();
    return () => {
      stopped.current = true;
      clearTimeout(retry);
      clearInterval(ping);
      ws.current?.close();
    };
  }, [enabled]);

  const send = (msg: object) => {
    if (ws.current?.readyState === WebSocket.OPEN) ws.current.send(JSON.stringify(msg));
  };
  const stop = () => {
    stopped.current = true;
    ws.current?.close();
  };
  return { status, send, stop };
}
