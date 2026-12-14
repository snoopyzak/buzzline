import { ArrowRight, MonitorPlay, Smartphone, Trophy } from "lucide-react";
import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router";
import { useAuth } from "../auth";
import { Button, Logo } from "../components/ui";
import { ANSWER_STYLES } from "../lib/answers";

const DEMO_CHOICES = ["Mercury", "Venus", "Mars", "Jupiter"];

export default function Landing() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [pin, setPin] = useState("");

  const join = (e: FormEvent) => {
    e.preventDefault();
    if (pin.length === 6) navigate(`/play?pin=${pin}`);
  };

  return (
    <div className="stage">
      <div className="relative mx-auto flex min-h-dvh max-w-6xl flex-col px-5 py-6">
        <header className="flex items-center justify-between">
          <Logo />
          <Link to={user ? "/host" : "/login"}>
            <Button variant="ghost" size="sm">{user ? "Your quizzes" : "Host sign in"}</Button>
          </Link>
        </header>

        <main className="grid flex-1 items-center gap-12 py-10 lg:grid-cols-[1.1fr_1fr]">
          <section>
            <p className="mb-4 inline-flex items-center gap-2 rounded-full bg-white/10 px-3 py-1 text-sm text-white/80">
              <span className="size-2 rounded-full bg-[#14b8a6] shadow-[0_0_10px_#14b8a6]" /> Live, real-time, free
            </p>
            <h1 className="font-display text-5xl font-bold leading-[1.02] tracking-tight sm:text-7xl">
              Turn any room into a <span className="shimmer-text">game show.</span>
            </h1>
            <p className="mt-5 max-w-xl text-lg text-white/75">
              Put a quiz on the big screen. Everyone joins from their phone with a six-digit PIN. Fast right answers
              score big, and the leaderboard reshuffles after every question.
            </p>

            <form onSubmit={join} className="glass mt-8 flex max-w-md items-center gap-2 rounded-3xl p-2">
              <input
                inputMode="numeric"
                autoComplete="off"
                aria-label="Game PIN"
                placeholder="Game PIN"
                value={pin}
                onChange={(e) => setPin(e.target.value.replace(/\D/g, "").slice(0, 6))}
                className="h-14 min-w-0 flex-1 rounded-2xl bg-transparent px-4 font-display text-2xl font-semibold tracking-[0.3em] text-white placeholder:tracking-normal placeholder:text-white/40 outline-none"
              />
              <Button type="submit" size="lg" variant="pink" disabled={pin.length !== 6}>
                Join <ArrowRight className="size-5" />
              </Button>
            </form>
            <p className="mt-3 text-sm text-white/55">
              Hosting?{" "}
              <Link className="font-semibold text-white underline-offset-4 hover:underline" to={user ? "/host" : "/login"}>
                Pick a quiz and open a lobby
              </Link>{" "}
              in under a minute, with no account needed to try it.
            </p>
          </section>

          <section aria-hidden className="relative">
            <div className="glass rotate-[-2deg] rounded-[2rem] p-5 shadow-2xl shadow-black/40">
              <div className="mb-4 flex items-center justify-between text-sm text-white/70">
                <span>Question 3 of 8</span>
                <span className="grid size-12 place-items-center rounded-full border-4 border-sun font-display text-xl font-bold text-sun">
                  12
                </span>
              </div>
              <p className="mb-5 font-display text-2xl font-semibold">Which is the hottest planet in the Solar System?</p>
              <div className="grid grid-cols-2 gap-3">
                {DEMO_CHOICES.map((c, i) => (
                  <div
                    key={c}
                    className={`flex h-20 items-center gap-3 rounded-2xl px-4 font-display text-lg font-semibold ${ANSWER_STYLES[i].bg} ${ANSWER_STYLES[i].shadow} ${i === 1 ? "ring-4 ring-white" : "opacity-90"}`}
                  >
                    <span className="grid size-8 place-items-center rounded-full bg-white/25 text-sm">{ANSWER_STYLES[i].letter}</span>
                    {c}
                  </div>
                ))}
              </div>
            </div>
            <div className="glass absolute -bottom-24 -right-2 w-56 rotate-[4deg] rounded-3xl p-4 shadow-xl sm:right-4">
              <p className="text-xs uppercase tracking-widest text-white/60">Leaderboard</p>
              {[["🦊", "Maya", 4210], ["🐼", "Leo", 3980], ["🐙", "Sam", 3105]].map(([a, n, s], i) => (
                <div key={n} className="mt-2 flex items-center gap-2 text-sm">
                  <span className="w-4 text-white/50">{i + 1}</span>
                  <span className="text-lg">{a}</span>
                  <span className="flex-1 font-semibold">{n}</span>
                  <span className="font-display tabular-nums">{s}</span>
                </div>
              ))}
            </div>
          </section>
        </main>

        <section className="grid gap-4 pb-6 sm:grid-cols-3">
          {[
            [MonitorPlay, "Host on the big screen", "Pick a ready-made quiz or write your own, then open a lobby with a PIN and QR code."],
            [Smartphone, "Everyone plays on their phone", "No app or account. Type the PIN, choose a nickname, and the answers appear."],
            [Trophy, "Speed wins", "Right answers earn up to 1000 points, with streak bonuses on top. Podium and confetti at the end."],
          ].map(([Icon, title, text]) => {
            const I = Icon as typeof Trophy;
            return (
              <div key={title as string} className="glass rounded-3xl p-5">
                <I className="mb-3 size-7 text-sun" />
                <h2 className="font-display text-xl font-semibold">{title as string}</h2>
                <p className="mt-1 text-white/65">{text as string}</p>
              </div>
            );
          })}
        </section>
      </div>
    </div>
  );
}
