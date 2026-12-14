import { ArrowDown, ArrowRight, ArrowUp, Check, Maximize, Minus, SkipForward, Square, Users } from "lucide-react";
import { AnimatePresence, motion } from "motion/react";
import QRCode from "qrcode";
import { useEffect, useMemo, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { CountdownRing } from "../components/Countdown";
import { Button, Logo, Spinner } from "../components/ui";
import { ANSWER_STYLES } from "../lib/answers";
import { hostGame, store } from "../lib/api";
import { syncClock } from "../lib/clock";
import { celebrate } from "../lib/confetti";
import { useGameSocket } from "../lib/socket";
import type { HostView, Reaction, ServerMessage, Standing } from "../lib/types";

interface Floating extends Reaction { id: number; x: number }

/** The big screen: lobby with PIN and QR code, questions with a countdown, reveals, leaderboards and the podium. */
export default function HostGame() {
  const { pin = "" } = useParams();
  const hostKey = store.hostKey(pin);
  const [view, setView] = useState<HostView | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [floating, setFloating] = useState<Floating[]>([]);
  const nextId = useRef(0);

  const { status, send } = useGameSocket(
    !!hostKey,
    (s) => s({ type: "host", pin, hostKey }),
    (msg: ServerMessage) => {
      if (msg.type === "host") {
        syncClock(msg.now);
        setView(msg);
        setError(null);
      } else if (msg.type === "error") {
        setError(msg.message);
      } else if (msg.type === "reaction") {
        const id = nextId.current++;
        setFloating((f) => [...f.slice(-40), { ...msg, id, x: 5 + Math.random() * 90 }]);
        setTimeout(() => setFloating((f) => f.filter((r) => r.id !== id)), 3300);
      }
    },
  );

  if (!hostKey) {
    return (
      <div className="stage grid place-items-center px-6 text-center">
        <div className="space-y-4">
          <p className="font-display text-2xl font-semibold">This tab isn't the host screen for game {pin}.</p>
          <p className="text-white/60">Open games from your dashboard, in the tab that will be on the big screen.</p>
          <Link to="/host"><Button>Back to your quizzes</Button></Link>
        </div>
      </div>
    );
  }
  if (!view) return <div className="stage grid place-items-center"><Spinner label={error ?? "Opening the lobby…"} /></div>;

  const last = view.question && view.question.index === view.question.total - 1;

  return (
    <div className="stage flex min-h-dvh flex-col">
      <header className="relative z-20 flex flex-wrap items-center gap-4 px-6 py-4">
        <Logo />
        <span className="hidden truncate text-lg text-white/70 sm:block">{view.title}</span>
        <div className="ml-auto flex items-center gap-2">
          {status !== "open" && <span className="rounded-full bg-[#ff4f6d]/20 px-3 py-1 text-sm text-[#ffb3c0]">Reconnecting…</span>}
          {view.phase !== "LOBBY" && view.phase !== "FINISHED" && view.question && (
            <span className="rounded-full bg-white/10 px-3 py-1.5 font-display font-semibold">
              {view.question.index + 1} / {view.question.total}
            </span>
          )}
          <span className="inline-flex items-center gap-1.5 rounded-full bg-white/10 px-3 py-1.5 font-display font-semibold">
            <Users className="size-4" /> {view.players.length}
          </span>
          <Button variant="ghost" size="sm" aria-label="Full screen"
            onClick={() => document.fullscreenElement ? document.exitFullscreen() : document.documentElement.requestFullscreen()}>
            <Maximize className="size-4" />
          </Button>
          {view.phase !== "FINISHED" && view.phase !== "LOBBY" && (
            <Button variant="ghost" size="sm" onClick={() => confirm("End the game now and show the podium?") && send({ type: "end" })}>
              <Square className="size-4" /> End
            </Button>
          )}
        </div>
      </header>

      {error && <p className="relative z-20 mx-6 rounded-2xl bg-[#ff4f6d]/15 px-4 py-2 text-[#ffb3c0]">{error}</p>}

      <main className="relative z-10 flex flex-1 flex-col px-6 pb-6">
        {view.phase === "LOBBY" && <Lobby view={view} onStart={() => send({ type: "start" })} onKick={(id) => send({ type: "kick", playerId: id })} />}
        {view.phase === "QUESTION" && <QuestionScreen view={view} onSkip={() => send({ type: "skip" })} />}
        {view.phase === "REVEAL" && <QuestionScreen view={view} onNext={() => send({ type: "next" })} last={!!last} />}
        {view.phase === "LEADERBOARD" && <Leaderboard view={view} onNext={() => send({ type: "next" })} />}
        {view.phase === "FINISHED" && <Podium view={view} pin={pin} />}
      </main>

      <div className="pointer-events-none fixed inset-x-0 bottom-0 z-30 h-0">
        {floating.map((r) => (
          <div key={r.id} className="float-up absolute bottom-4 flex flex-col items-center" style={{ left: `${r.x}%` }}>
            <span className="text-5xl drop-shadow-lg">{r.emoji}</span>
            <span className="mt-1 rounded-full bg-black/40 px-2 text-xs">{r.avatar} {r.name}</span>
          </div>
        ))}
      </div>
    </div>
  );
}

function Lobby({ view, onStart, onKick }: { view: HostView; onStart: () => void; onKick: (id: string) => void }) {
  const [qr, setQr] = useState("");
  const joinUrl = `${location.origin}/play?pin=${view.pin}`;
  useEffect(() => {
    QRCode.toDataURL(joinUrl, { margin: 1, width: 320, color: { dark: "#140b33", light: "#ffffff" } }).then(setQr);
  }, [joinUrl]);

  return (
    <div className="grid flex-1 gap-6 lg:grid-cols-[minmax(0,420px)_1fr]">
      <section className="glass flex flex-col items-center gap-5 rounded-[2rem] p-8 text-center">
        <p className="text-lg text-white/70">Join on your phone at</p>
        <p className="font-display text-2xl font-semibold">{location.host}<span className="text-white/60">/play</span></p>
        <div>
          <p className="text-sm uppercase tracking-[0.3em] text-white/60">Game PIN</p>
          <p className="font-display text-7xl font-bold tracking-wider text-sun drop-shadow-[0_0_30px_rgba(255,204,51,0.35)]">
            {view.pin.slice(0, 3)} {view.pin.slice(3)}
          </p>
        </div>
        {qr && <img src={qr} alt={`QR code to join game ${view.pin}`} className="size-52 rounded-3xl bg-white p-3 shadow-2xl" />}
        <p className="text-sm text-white/50">or scan to jump straight in</p>
      </section>

      <section className="flex flex-col gap-5">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div>
            <h1 className="font-display text-4xl font-bold">{view.title}</h1>
            <p className="text-white/65">{view.questionCount} questions · {view.players.length} {view.players.length === 1 ? "player" : "players"} ready</p>
          </div>
          <Button size="lg" variant="pink" onClick={onStart} disabled={view.players.length === 0}>
            Start the game <ArrowRight className="size-5" />
          </Button>
        </div>
        <div className="glass flex-1 rounded-[2rem] p-6">
          {view.players.length === 0 ? (
            <div className="flex h-full min-h-64 flex-col items-center justify-center gap-3 text-white/60">
              <div className="flex gap-2">
                {[0, 1, 2].map((i) => (
                  <span key={i} className="size-3 animate-bounce rounded-full bg-white/60" style={{ animationDelay: `${i * 0.15}s` }} />
                ))}
              </div>
              <p className="font-display text-xl">Waiting for players to join…</p>
            </div>
          ) : (
            <div className="flex flex-wrap gap-3">
              <AnimatePresence>
                {view.players.map((p) => (
                  <motion.button key={p.id} layout initial={{ scale: 0, opacity: 0 }} animate={{ scale: 1, opacity: p.connected ? 1 : 0.45 }}
                    exit={{ scale: 0, opacity: 0 }} transition={{ type: "spring", bounce: 0.5 }}
                    onClick={() => confirm(`Remove ${p.name} from the game?`) && onKick(p.id)}
                    title="Click to remove"
                    className="flex items-center gap-2 rounded-full bg-white py-1.5 pl-1.5 pr-4 font-display text-lg font-semibold text-night shadow-lg cursor-pointer hover:bg-[#ffd6de]">
                    <span className="grid size-9 place-items-center rounded-full bg-night/10 text-2xl">{p.avatar}</span>
                    {p.name}
                  </motion.button>
                ))}
              </AnimatePresence>
            </div>
          )}
        </div>
      </section>
    </div>
  );
}

function QuestionScreen({ view, onSkip, onNext, last }: { view: HostView; onSkip?: () => void; onNext?: () => void; last?: boolean }) {
  const q = view.question!;
  const reveal = view.reveal;
  const max = reveal ? Math.max(1, ...reveal.counts) : 1;
  return (
    <div className="flex flex-1 flex-col gap-6">
      <div className="flex items-start gap-6">
        <motion.h1 key={q.index} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }}
          className="flex-1 font-display text-4xl font-bold leading-tight sm:text-5xl">
          {q.text}
        </motion.h1>
        {!reveal && <CountdownRing endsAt={q.endsAt} total={q.timeLimit} size={120} />}
      </div>

      <div className="flex flex-1 items-end justify-center gap-6">
        {reveal ? (
          <div className="flex h-56 items-end gap-6">
            {q.choices.map((_, i) => (
              <div key={i} className="flex w-24 flex-col items-center gap-2">
                <span className="font-display text-2xl font-bold">{reveal.counts[i]}</span>
                <motion.div initial={{ height: 0 }} animate={{ height: `${(reveal.counts[i] / max) * 160 + 8}px` }}
                  transition={{ duration: 0.8, delay: i * 0.08, ease: "easeOut" }}
                  className={`w-full rounded-t-2xl ${ANSWER_STYLES[i].bg} ${i === reveal.correctIndex ? "" : "opacity-40"}`} />
                <span className="font-display font-semibold">{ANSWER_STYLES[i].letter}</span>
              </div>
            ))}
          </div>
        ) : (
          <div className="text-center">
            <p className="font-display text-7xl font-bold tabular-nums">{view.answered}</p>
            <p className="text-white/60">of {view.players.length} answered</p>
          </div>
        )}
      </div>

      <div className={`grid gap-4 ${q.choices.length > 2 ? "sm:grid-cols-2" : ""}`}>
        {q.choices.map((choice, i) => {
          const correct = reveal && i === reveal.correctIndex;
          return (
            <motion.div key={i} initial={{ opacity: 0, x: i % 2 ? 30 : -30 }} animate={{ opacity: reveal && !correct ? 0.35 : 1, x: 0, scale: correct ? 1.02 : 1 }}
              transition={{ delay: reveal ? 0 : 0.1 + i * 0.06 }}
              className={`flex min-h-24 items-center gap-4 rounded-3xl px-6 py-4 font-display text-2xl font-semibold ${ANSWER_STYLES[i].bg} ${ANSWER_STYLES[i].shadow} ${correct ? "ring-4 ring-white" : ""}`}>
              <span className="grid size-12 shrink-0 place-items-center rounded-full bg-white/25 text-xl">{ANSWER_STYLES[i].letter}</span>
              <span className="flex-1">{choice}</span>
              {correct && <Check className="size-9" strokeWidth={3} />}
            </motion.div>
          );
        })}
      </div>

      <div className="flex justify-end">
        {onSkip && <Button variant="ghost" onClick={onSkip}><SkipForward className="size-4" /> Reveal now</Button>}
        {onNext && (
          <Button size="lg" onClick={onNext}>
            {last ? "Final results" : "Leaderboard"} <ArrowRight className="size-5" />
          </Button>
        )}
      </div>
    </div>
  );
}

function Leaderboard({ view, onNext }: { view: HostView; onNext: () => void }) {
  // Start in the old order, then let the rows slide into the new one.
  const [settled, setSettled] = useState(false);
  useEffect(() => {
    const t = setTimeout(() => setSettled(true), 700);
    return () => clearTimeout(t);
  }, []);
  const rows = useMemo(
    () => [...view.leaderboard].sort((a, b) => settled ? a.rank - b.rank : a.previousRank - b.previousRank),
    [view.leaderboard, settled],
  );
  return (
    <div className="mx-auto flex w-full max-w-3xl flex-1 flex-col gap-6">
      <h1 className="text-center font-display text-5xl font-bold">Leaderboard</h1>
      <div className="space-y-3">
        {rows.map((s, i) => <Row key={s.id} s={s} position={settled ? s.rank : i + 1} showMove={settled} />)}
      </div>
      <div className="mt-auto flex justify-end">
        <Button size="lg" onClick={onNext}>Next question <ArrowRight className="size-5" /></Button>
      </div>
    </div>
  );
}

function Row({ s, position, showMove }: { s: Standing; position: number; showMove: boolean }) {
  const moved = s.previousRank - s.rank;
  return (
    <motion.div layout transition={{ type: "spring", stiffness: 300, damping: 30 }}
      className={`flex items-center gap-4 rounded-3xl px-5 py-3 ${position === 1 ? "bg-white text-night" : "glass"}`}>
      <span className="w-8 text-center font-display text-2xl font-bold">{position}</span>
      <span className="text-3xl">{s.avatar}</span>
      <span className="flex-1 truncate font-display text-2xl font-semibold">{s.name}</span>
      {s.lastPoints > 0 && <span className="rounded-full bg-[#14b8a6]/20 px-3 py-1 font-semibold text-[#14b8a6]">+{s.lastPoints}</span>}
      <span className="w-6">
        {showMove && moved > 0 && <ArrowUp className="size-5 text-[#14b8a6]" />}
        {showMove && moved < 0 && <ArrowDown className="size-5 text-[#ff4f6d]" />}
        {showMove && moved === 0 && <Minus className="size-5 opacity-30" />}
      </span>
      <span className="w-28 text-right font-display text-2xl font-bold tabular-nums">{s.score.toLocaleString()}</span>
    </motion.div>
  );
}

function Podium({ view, pin }: { view: HostView; pin: string }) {
  const navigate = useNavigate();
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    const t = setTimeout(() => celebrate(true), 1200);
    return () => clearTimeout(t);
  }, []);
  const top = view.leaderboard;
  const order = [top[1], top[0], top[2]];
  const heights = ["h-40", "h-56", "h-28"];
  const delays = [0.6, 1.0, 0.3];
  const quizId = store.hostQuiz(pin);

  const again = async () => {
    if (!quizId) return;
    setBusy(true);
    try {
      navigate(`/host/game/${await hostGame(quizId)}`);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="flex flex-1 flex-col items-center gap-8">
      <h1 className="font-display text-5xl font-bold"><span className="shimmer-text">And the winner is…</span></h1>
      <div className="flex items-end gap-4">
        {order.map((s, i) => s ? (
          <div key={s.id} className="flex w-44 flex-col items-center">
            <motion.div initial={{ opacity: 0, y: 30 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: delays[i] + 0.4 }}
              className="mb-3 flex flex-col items-center text-center">
              <span className="text-6xl">{s.avatar}</span>
              <span className="mt-1 max-w-full truncate font-display text-2xl font-bold">{s.name}</span>
              <span className="font-display text-lg tabular-nums text-white/75">{s.score.toLocaleString()}</span>
            </motion.div>
            <motion.div initial={{ scaleY: 0 }} animate={{ scaleY: 1 }} transition={{ delay: delays[i], type: "spring", bounce: 0.3 }}
              style={{ originY: 1 }}
              className={`${heights[i]} w-full rounded-t-3xl ${i === 1 ? "bg-gradient-to-b from-sun to-[#f59e0b]" : i === 0 ? "bg-gradient-to-b from-[#e5e7eb] to-[#9ca3af]" : "bg-gradient-to-b from-[#f0a868] to-[#b5652c]"} grid place-items-start justify-center pt-3 font-display text-5xl font-bold text-night/70 shadow-2xl`}>
              {i === 1 ? 1 : i === 0 ? 2 : 3}
            </motion.div>
          </div>
        ) : <div key={i} className="w-44" />)}
      </div>
      {top.length > 3 && (
        <div className="w-full max-w-2xl space-y-2">
          {top.slice(3).map((s) => (
            <div key={s.id} className="glass flex items-center gap-3 rounded-2xl px-4 py-2">
              <span className="w-6 text-center font-display font-bold">{s.rank}</span>
              <span className="text-xl">{s.avatar}</span>
              <span className="flex-1 font-semibold">{s.name}</span>
              <span className="font-display tabular-nums">{s.score.toLocaleString()}</span>
            </div>
          ))}
        </div>
      )}
      <div className="mt-auto flex gap-3">
        <Link to="/host"><Button variant="ghost" size="lg">Back to quizzes</Button></Link>
        {quizId && <Button size="lg" variant="pink" onClick={again} disabled={busy}>Play again</Button>}
      </div>
    </div>
  );
}
