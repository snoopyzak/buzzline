export class ApiError extends Error {
  constructor(readonly status: number, message: string) {
    super(message);
  }
}

export async function api<T>(path: string, init: { method?: string; body?: unknown } = {}): Promise<T> {
  const res = await fetch(path, {
    method: init.method ?? (init.body === undefined ? "GET" : "POST"),
    headers: init.body === undefined ? undefined : { "Content-Type": "application/json" },
    body: init.body === undefined ? undefined : JSON.stringify(init.body),
    credentials: "same-origin",
  });
  if (res.status === 204) return undefined as T;
  const data = await res.json().catch(() => null);
  if (!res.ok) throw new ApiError(res.status, data?.error ?? `Request failed (${res.status})`);
  return data as T;
}

/** Host keys and player reconnect secrets live in sessionStorage: per tab, gone when the tab closes. */
export const store = {
  hostKey: (pin: string) => sessionStorage.getItem(`buzz:host:${pin}`),
  setHostKey: (pin: string, key: string, quizId: string) => {
    sessionStorage.setItem(`buzz:host:${pin}`, key);
    sessionStorage.setItem(`buzz:hostquiz:${pin}`, quizId);
  },
  hostQuiz: (pin: string) => sessionStorage.getItem(`buzz:hostquiz:${pin}`),
  player: (pin: string): { playerId: string; secret: string } | null => {
    const raw = sessionStorage.getItem(`buzz:player:${pin}`);
    return raw ? JSON.parse(raw) : null;
  },
  setPlayer: (pin: string, value: { playerId: string; secret: string }) =>
    sessionStorage.setItem(`buzz:player:${pin}`, JSON.stringify(value)),
  forgetPlayer: (pin: string) => sessionStorage.removeItem(`buzz:player:${pin}`),
};

/** Opens a lobby for a quiz and remembers the host key for this tab. Returns the PIN. */
export async function hostGame(quizId: string): Promise<string> {
  const game = await api<{ pin: string; hostKey: string }>("/api/games", { body: { quizId } });
  store.setHostKey(game.pin, game.hostKey, quizId);
  return game.pin;
}
