import { Copy, LogOut, Pencil, Play, Plus, Trash2 } from "lucide-react";
import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router";
import { useAuth } from "../auth";
import { Button, ErrorNote, Logo, Spinner } from "../components/ui";
import { api, hostGame } from "../lib/api";
import type { GameSummary, Quiz, QuizSummary } from "../lib/types";

export default function Dashboard() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [mine, setMine] = useState<QuizSummary[] | null>(null);
  const [library, setLibrary] = useState<QuizSummary[]>([]);
  const [history, setHistory] = useState<GameSummary[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);

  const load = () => {
    api<QuizSummary[]>("/api/quizzes").then(setMine, (e) => setError(e.message));
    api<QuizSummary[]>("/api/library").then(setLibrary, () => {});
    api<GameSummary[]>("/api/history").then(setHistory, () => {});
  };
  useEffect(load, []);

  const host = async (quizId: string) => {
    setBusy(quizId);
    setError(null);
    try {
      navigate(`/host/game/${await hostGame(quizId)}`);
    } catch (e) {
      setError((e as Error).message);
      setBusy(null);
    }
  };

  const copy = async (quizId: string) => {
    const quiz = await api<Quiz>(`/api/quizzes/${quizId}/copy`, { method: "POST" });
    navigate(`/host/quiz/${quiz.id}`);
  };

  const remove = async (q: QuizSummary) => {
    if (!confirm(`Delete "${q.title}"? This can't be undone.`)) return;
    await api(`/api/quizzes/${q.id}`, { method: "DELETE" });
    load();
  };

  return (
    <div className="stage">
      <div className="relative mx-auto max-w-6xl px-5 py-6">
        <header className="flex flex-wrap items-center gap-4">
          <Logo />
          <div className="ml-auto flex items-center gap-3">
            <span className="text-white/70">Hi, <span className="font-semibold text-white">{user?.name}</span></span>
            <Button variant="ghost" size="sm" onClick={logout}><LogOut className="size-4" /> Sign out</Button>
          </div>
        </header>

        <div className="mt-6"><ErrorNote message={error} /></div>

        <Section title="Your quizzes" action={<Link to="/host/quiz/new"><Button variant="pink" size="sm"><Plus className="size-4" /> New quiz</Button></Link>}>
          {mine === null ? <Spinner /> : mine.length === 0 ? (
            <Link to="/host/quiz/new" className="glass flex min-h-40 flex-col items-center justify-center gap-2 rounded-3xl border-2 border-dashed border-white/20 text-white/70 hover:text-white">
              <Plus className="size-8" />
              <span className="font-display text-xl font-semibold">Write your first quiz</span>
              <span className="text-sm">or start from one in the library below</span>
            </Link>
          ) : (
            <Grid>
              {mine.map((q) => (
                <QuizCard key={q.id} quiz={q}>
                  <Button size="sm" variant="pink" onClick={() => host(q.id)} disabled={busy === q.id}><Play className="size-4" /> Host</Button>
                  <Link to={`/host/quiz/${q.id}`}><Button size="sm" variant="ghost"><Pencil className="size-4" /> Edit</Button></Link>
                  <Button size="sm" variant="danger" onClick={() => remove(q)} aria-label={`Delete ${q.title}`}><Trash2 className="size-4" /></Button>
                </QuizCard>
              ))}
            </Grid>
          )}
        </Section>

        <Section title="Library" subtitle="Ready-made quizzes. Host them as they are, or copy one to make it yours.">
          <Grid>
            {library.map((q) => (
              <QuizCard key={q.id} quiz={q}>
                <Button size="sm" variant="pink" onClick={() => host(q.id)} disabled={busy === q.id}><Play className="size-4" /> Host</Button>
                <Button size="sm" variant="ghost" onClick={() => copy(q.id)}><Copy className="size-4" /> Copy & edit</Button>
              </QuizCard>
            ))}
          </Grid>
        </Section>

        {history.length > 0 && (
          <Section title="Recent games">
            <div className="space-y-3">
              {history.map((g) => (
                <div key={g.id} className="glass flex flex-wrap items-center gap-x-6 gap-y-3 rounded-3xl px-5 py-4">
                  <div className="min-w-48 flex-1">
                    <p className="font-display text-lg font-semibold">{g.quizTitle}</p>
                    <p className="text-sm text-white/60">
                      {new Date(g.finishedAt).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" })} · {g.playerCount} players
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    {g.podium.map((p) => (
                      <span key={p.rank} className="inline-flex items-center gap-1 rounded-full bg-white/10 px-2.5 py-1 text-sm" title={`${p.score} points`}>
                        {["🥇", "🥈", "🥉"][p.rank - 1]} {p.avatar} {p.name}
                      </span>
                    ))}
                  </div>
                  <div className="w-40">
                    <p className="text-xs text-white/60">Average accuracy {Math.round(g.averageAccuracy * 100)}%</p>
                    <div className="mt-1 h-2 rounded-full bg-white/10">
                      <div className="h-full rounded-full bg-[#14b8a6]" style={{ width: `${g.averageAccuracy * 100}%` }} />
                    </div>
                  </div>
                  {g.hardest && (
                    <p className="basis-full text-sm text-white/60">
                      Hardest: <span className="text-white/85">“{g.hardest.text}”</span> ({Math.round(g.hardest.accuracy * 100)}% got it)
                    </p>
                  )}
                </div>
              ))}
            </div>
          </Section>
        )}
      </div>
    </div>
  );
}

function Section({ title, subtitle, action, children }: { title: string; subtitle?: string; action?: React.ReactNode; children: React.ReactNode }) {
  return (
    <section className="mt-10">
      <div className="mb-4 flex items-end justify-between gap-4">
        <div>
          <h2 className="font-display text-3xl font-bold">{title}</h2>
          {subtitle && <p className="text-white/60">{subtitle}</p>}
        </div>
        {action}
      </div>
      {children}
    </section>
  );
}

function Grid({ children }: { children: React.ReactNode }) {
  return <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{children}</div>;
}

function QuizCard({ quiz, children }: { quiz: QuizSummary; children: React.ReactNode }) {
  return (
    <div className="glass flex flex-col gap-4 rounded-3xl p-5 transition hover:-translate-y-0.5 hover:bg-white/10">
      <div className="flex items-start gap-3">
        <span className="grid size-14 shrink-0 place-items-center rounded-2xl bg-white/10 text-3xl">{quiz.emoji}</span>
        <div className="min-w-0">
          <h3 className="truncate font-display text-xl font-semibold">{quiz.title}</h3>
          <p className="text-sm text-white/60">{quiz.questionCount} questions</p>
        </div>
      </div>
      {quiz.description && <p className="line-clamp-2 text-sm text-white/70">{quiz.description}</p>}
      <div className="mt-auto flex flex-wrap gap-2">{children}</div>
    </div>
  );
}
