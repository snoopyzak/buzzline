import { Check, Flame, Loader2, WifiOff, X } from "lucide-react";
import { motion } from "motion/react";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { useSearchParams } from "react-router";
import { CountdownBar } from "../components/Countdown";
import { Button, ErrorNote, Logo, Spinner } from "../components/ui";
import { ANSWER_STYLES, REACTIONS, ordinal } from "../lib/answers";
import { api, store } from "../lib/api";
import { syncClock } from "../lib/clock";
import { celebrate } from "../lib/confetti";
import { useGameSocket } from "../lib/socket";
import type { PlayerView, ServerMessage } from "../lib/types";

type Stage =
  | { kind: "pin" }
  | { kind: "name"; pin: string; title: string }
  | { kind: "playing"; pin: string; name?: string }
  | { kind: "gone"; message: string };

/** The phone: enter a PIN and a nickname, then answer, see results and climb the leaderboard. */
export default function Play() {
  const [params, setParams] = useSearchParams();
  const initialPin = params.get("pin") ?? "";
  const [stage, setStage] = useState<Stage>(() =>
    initialPin && store.player(initialPin) ? { kind: "playing", pin: initialPin } : { kind: "pin" });
  const [pinInput, setPinInput] = useState(initialPin);
  const [nameInput, setNameInput] = useState("");
  const [view, setView] = useState<PlayerView | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [checking, setChecking] = useState(false);
  const celebrated = useRef<string>("");

  const checkPin = async (pin: string) => {
    setChecking(true);
    setError(null);
    try {
      const info = await api<{ title: string; joinable: boolean }>(`/api/games/${pin}`);
      if (!info.joinable) throw new Error("That game has already finished");
      setParams({ pin }, { replace: true });
      setStage({ kind: "name", pin, title: info.title });
    } catch (e) {
      setError((e as Error).message === "No game with that PIN" ? "No game with that PIN. Check the big screen." : (e as Error).message);
    } finally {
      setChecking(false);
    }
  };

  useEffect(() => {
    if (stage.kind === "pin" && initialPin.length === 6) checkPin(initialPin);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const playing = stage.kind === "playing" ? stage : null;

  const { status, send, stop } = useGameSocket(
    !!playing,
    (s) => {
      if (!playing) return;
      const saved = store.player(playing.pin);
      if (saved) s({ type: "rejoin", pin: playing.pin, ...saved });
      else s({ type: "join", pin: playing.pin, name: playing.name });
    },
    (msg: ServerMessage) => {
      if (!playing) return;
      switch (msg.type) {
        case "welcome":
          store.setPlayer(msg.pin, { playerId: msg.playerId, secret: msg.secret });
          setError(null);
          break;
        case "player":
          syncClock(msg.now);
          setView(msg);
          break;
        case "error":
          if (!view) {
            // Never made it into the game: a taken name goes back to the form, anything else ends here.
            stop();
            if (store.player(playing.pin)) {
              store.forgetPlayer(playing.pin);
              setStage({ kind: "gone", message: msg.message });
            } else {
              setStage({ kind: "name", pin: playing.pin, title: "" });
              setError(msg.message);
            }
          } else if (msg.message.includes("no longer in this game")) {
            store.forgetPlayer(playing.pin);
            stop();
            setStage({ kind: "gone", message: "You've left this game." });
          } else {
            setError(msg.message);
          }
          break;
        case "kicked":
          store.forgetPlayer(playing.pin);
          stop();
          setStage({ kind: "gone", message: msg.message });
          break;
      }
    },
  );

  // Errors such as "Time's up!" belong to one question; clear them when the screen moves on.
  useEffect(() => setError(null), [view?.phase, view?.question?.index]);

  // Confetti for correct answers and for making the podium.
  useEffect(() => {
    if (!view) return;
    const key = `${view.phase}:${view.question?.index}`;
    if (celebrated.current === key) return;
    if (view.phase === "REVEAL" && view.result?.correct) {
      celebrated.current = key;
      celebrate();
    } else if (view.phase === "FINISHED" && view.me.rank <= 3) {
      celebrated.current = key;
      celebrate(true);
    }
  }, [view]);

  const submitName = (e: FormEvent) => {
    e.preventDefault();
    if (stage.kind !== "name") return;
    setError(null);
    setView(null);
    setStage({ kind: "playing", pin: stage.pin, name: nameInput.trim() });
  };

  // -------------------------------------------------------------- screens

  if (stage.kind === "gone") {
    return (
      <Shell>
        <div className="space-y-5 text-center">
          <p className="text-6xl">👋</p>
          <p className="font-display text-2xl font-semibold">{stage.message}</p>
          <Button onClick={() => { setStage({ kind: "pin" }); setPinInput(""); }}>Join another game</Button>
        </div>
      </Shell>
    );
  }

  if (stage.kind === "pin") {
    return (
      <Shell>
        <form onSubmit={(e) => { e.preventDefault(); checkPin(pinInput); }} className="w-full max-w-sm space-y-4 text-center">
          <h1 className="font-display text-3xl font-bold">Enter the game PIN</h1>
          <input autoFocus inputMode="numeric" aria-label="Game PIN" placeholder="123456" value={pinInput}
            onChange={(e) => setPinInput(e.target.value.replace(/\D/g, "").slice(0, 6))}
            className="h-20 w-full rounded-3xl bg-white text-center font-display text-4xl font-bold tracking-[0.35em] text-night outline-none placeholder:text-night/25" />
          <ErrorNote message={error} />
          <Button type="submit" size="lg" variant="pink" className="w-full" disabled={pinInput.length !== 6 || checking}>
            {checking ? <Loader2 className="size-5 animate-spin" /> : "Next"}
          </Button>
        </form>
      </Shell>
    );
  }

  if (stage.kind === "name") {
    return (
      <Shell>
        <form onSubmit={submitName} className="w-full max-w-sm space-y-4 text-center">
          {stage.title && <p className="text-white/60">Joining <span className="font-semibold text-white">{stage.title}</span></p>}
          <h1 className="font-display text-3xl font-bold">Pick a nickname</h1>
          <input autoFocus maxLength={16} aria-label="Nickname" placeholder="Your name" value={nameInput}
            onChange={(e) => setNameInput(e.target.value)}
            className="h-16 w-full rounded-3xl bg-white text-center font-display text-2xl font-semibold text-night outline-none placeholder:text-night/30" />
          <ErrorNote message={error} />
          <Button type="submit" size="lg" variant="pink" className="w-full" disabled={!nameInput.trim()}>
            Let's go!
          </Button>
        </form>
      </Shell>
    );
  }

  if (!view) {
    return <Shell><Spinner label={status === "reconnecting" ? "Reconnecting…" : "Joining…"} /></Shell>;
  }

  return (
    <div className="stage flex min-h-dvh flex-col">
      <header className="relative z-10 flex items-center justify-between gap-3 px-4 pt-4">
        <div className="flex items-center gap-2 rounded-full bg-white/10 py-1 pl-1 pr-3">
          <span className="grid size-9 place-items-center rounded-full bg-white/15 text-xl">{view.me.avatar}</span>
          <span className="max-w-[9rem] truncate font-semibold">{view.me.name}</span>
        </div>
        {status !== "open" && <WifiOff className="size-5 text-[#ff8da1]" aria-label="Reconnecting" />}
        <div className="rounded-full bg-white/10 px-3 py-1.5 font-display font-semibold tabular-nums">
          {view.me.score.toLocaleString()} pts
        </div>
      </header>
      <main className="relative z-10 flex flex-1 flex-col px-4 pb-6 pt-4">
        {error && <div className="mb-3"><ErrorNote message={error} /></div>}
        <PhoneScreen view={view} send={send} />
      </main>
    </div>
  );
}

function Shell({ children }: { children: React.ReactNode }) {
  return (
    <div className="stage">
      <div className="relative flex min-h-dvh flex-col items-center justify-center gap-10 px-5 py-10">
        <Logo />
        {children}
      </div>
    </div>
  );
}

function PhoneScreen({ view, send }: { view: PlayerView; send: (m: object) => void }) {
  const { phase, question, me } = view;

  if (phase === "LOBBY") {
    return (
      <div className="flex flex-1 flex-col items-center justify-center gap-6 text-center">
        <motion.div initial={{ scale: 0.4, rotate: -20 }} animate={{ scale: 1, rotate: 0 }} className="text-8xl wiggle">
          {me.avatar}
        </motion.div>
        <div>
          <h1 className="font-display text-4xl font-bold">You're in!</h1>
          <p className="mt-2 text-white/70">See your name on the big screen? The game starts soon.</p>
          <p className="mt-1 text-sm text-white/50">{view.playerCount} {view.playerCount === 1 ? "player" : "players"} in the lobby</p>
        </div>
        <div className="glass w-full max-w-sm rounded-3xl p-4">
          <p className="mb-3 text-sm text-white/60">Hype up the room</p>
          <div className="grid grid-cols-4 gap-2">
            {REACTIONS.map((emoji) => (
              <button key={emoji} onClick={() => send({ type: "react", emoji })}
                className="h-14 rounded-2xl bg-white/10 text-3xl transition active:scale-90 hover:bg-white/20 cursor-pointer">
                {emoji}
              </button>
            ))}
          </div>
        </div>
      </div>
    );
  }

  if (phase === "QUESTION" && question) {
    const locked = view.myChoice;
    return (
      <div className="flex flex-1 flex-col gap-4">
        <div className="space-y-3">
          <p className="text-sm text-white/60">Question {question.index + 1} of {question.total}</p>
          <p className="font-display text-xl font-semibold leading-snug">{question.text}</p>
          <CountdownBar endsAt={question.endsAt} total={question.timeLimit} />
        </div>
        {locked == null ? (
          <div className={`grid flex-1 gap-3 ${question.choices.length > 2 ? "grid-cols-2" : "grid-cols-1"}`}>
            {question.choices.map((choice, i) => (
              <motion.button key={i} initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }}
                transition={{ delay: i * 0.05 }}
                onClick={() => send({ type: "answer", question: question.index, choice: i })}
                className={`flex min-h-28 flex-col items-start justify-between rounded-3xl p-4 text-left font-display text-lg font-semibold active:translate-y-1 active:shadow-none cursor-pointer ${ANSWER_STYLES[i].bg} ${ANSWER_STYLES[i].shadow}`}>
                <span className="grid size-9 place-items-center rounded-full bg-white/25">{ANSWER_STYLES[i].letter}</span>
                <span className="leading-tight">{choice}</span>
              </motion.button>
            ))}
          </div>
        ) : (
          <div className="flex flex-1 flex-col items-center justify-center gap-5 text-center">
            <div className={`pop-in flex items-center gap-3 rounded-3xl px-6 py-5 font-display text-2xl font-semibold ${ANSWER_STYLES[locked].bg} ${ANSWER_STYLES[locked].shadow}`}>
              <span className="grid size-10 place-items-center rounded-full bg-white/25">{ANSWER_STYLES[locked].letter}</span>
              {question.choices[locked]}
            </div>
            <p className="font-display text-2xl font-semibold">Answer locked in!</p>
            <p className="text-white/60">Waiting for everyone else…</p>
          </div>
        )}
      </div>
    );
  }

  if ((phase === "REVEAL" || phase === "LEADERBOARD") && view.result) {
    const r = view.result;
    return (
      <div className="flex flex-1 flex-col items-center justify-center gap-5 text-center">
        <motion.div initial={{ scale: 0 }} animate={{ scale: 1 }} transition={{ type: "spring", bounce: 0.5 }}
          className={`grid size-28 place-items-center rounded-full ${r.correct ? "bg-[#14b8a6]" : "bg-[#ff4f6d]"} shadow-2xl`}>
          {r.correct ? <Check className="size-16" strokeWidth={3} /> : <X className="size-16" strokeWidth={3} />}
        </motion.div>
        <div>
          <h1 className="font-display text-4xl font-bold">
            {r.correct ? "Correct!" : r.answered ? "Not quite" : "Too slow!"}
          </h1>
          {r.correct ? (
            <p className="mt-2 font-display text-3xl font-semibold text-sun">+{r.points}</p>
          ) : (
            <p className="mt-2 text-white/70">The answer was <span className="font-semibold text-white">{r.correctText}</span></p>
          )}
        </div>
        {me.streak >= 2 && (
          <p className="inline-flex items-center gap-2 rounded-full bg-[#ff4f6d]/20 px-4 py-2 font-semibold text-[#ffb3c0]">
            <Flame className="size-5" /> {me.streak} in a row!
          </p>
        )}
        <p className="glass rounded-2xl px-5 py-3 text-lg">
          You're in <span className="font-display font-bold">{ordinal(me.rank)}</span> place
        </p>
      </div>
    );
  }

  if (phase === "FINISHED") {
    const medal = ["🥇", "🥈", "🥉"][me.rank - 1];
    return (
      <div className="flex flex-1 flex-col items-center justify-center gap-5 text-center">
        <motion.p initial={{ scale: 0, rotate: -30 }} animate={{ scale: 1, rotate: 0 }} transition={{ type: "spring" }}
          className="text-8xl">{medal ?? me.avatar}</motion.p>
        <h1 className="font-display text-4xl font-bold">
          {me.rank === 1 ? "You won!" : `${ordinal(me.rank)} place`}
        </h1>
        <p className="text-white/70">
          {me.score.toLocaleString()} points · {me.correctCount} correct {me.correctCount === 1 ? "answer" : "answers"}
        </p>
        <div className="glass w-full max-w-sm space-y-2 rounded-3xl p-4 text-left">
          {view.podium.map((s) => (
            <div key={s.id} className="flex items-center gap-3">
              <span className="w-6 text-center">{["🥇", "🥈", "🥉"][s.rank - 1]}</span>
              <span className="text-xl">{s.avatar}</span>
              <span className="flex-1 truncate font-semibold">{s.name}</span>
              <span className="font-display tabular-nums">{s.score.toLocaleString()}</span>
            </div>
          ))}
        </div>
      </div>
    );
  }

  return <div className="flex flex-1 items-center justify-center"><Spinner /></div>;
}
