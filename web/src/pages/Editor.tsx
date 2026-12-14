import { ArrowDown, ArrowLeft, ArrowUp, Check, Plus, Save, Trash2 } from "lucide-react";
import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { Button, ErrorNote, Input, Logo, Spinner } from "../components/ui";
import { ANSWER_STYLES } from "../lib/answers";
import { api } from "../lib/api";
import type { Question, Quiz } from "../lib/types";

const EMOJIS = ["🎯", "🧠", "🚀", "🌍", "🐾", "💻", "🎬", "🎵", "⚽", "🍕", "📚", "🧪", "🎨", "🏛️", "🎮", "❤️"];
const TIMES = [5, 10, 15, 20, 30, 45, 60, 90, 120];

const blank = (): Question => ({ text: "", choices: ["", "", "", ""], correctIndex: 0, timeLimit: 20 });

export default function Editor() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [emoji, setEmoji] = useState("🎯");
  const [questions, setQuestions] = useState<Question[]>([blank()]);
  const [loading, setLoading] = useState(!!id);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!id) return;
    api<Quiz>(`/api/quizzes/${id}`).then((q) => {
      if (!q.mine) return navigate("/host", { replace: true });
      setTitle(q.title);
      setDescription(q.description);
      setEmoji(q.emoji);
      setQuestions(q.questions.map((x) => ({ ...x, choices: [...x.choices] })));
      setLoading(false);
    }, (e) => { setError(e.message); setLoading(false); });
  }, [id, navigate]);

  const update = (i: number, patch: Partial<Question>) =>
    setQuestions((qs) => qs.map((q, j) => (j === i ? { ...q, ...patch } : q)));

  const move = (i: number, d: number) =>
    setQuestions((qs) => {
      const next = [...qs];
      [next[i], next[i + d]] = [next[i + d], next[i]];
      return next;
    });

  const save = async () => {
    setError(null);
    const cleaned = questions.map((q) => {
      // Drop empty choices, keeping track of which one is correct.
      const kept = q.choices.map((c, i) => ({ c: c.trim(), i })).filter((x) => x.c);
      const correct = kept.findIndex((x) => x.i === q.correctIndex);
      return { ...q, text: q.text.trim(), choices: kept.map((x) => x.c), correctIndex: correct };
    });
    const problem = !title.trim() ? "Give your quiz a title"
      : cleaned.findIndex((q) => !q.text) >= 0 ? `Question ${cleaned.findIndex((q) => !q.text) + 1} needs some text`
      : cleaned.findIndex((q) => q.choices.length < 2) >= 0 ? `Question ${cleaned.findIndex((q) => q.choices.length < 2) + 1} needs at least two answers`
      : cleaned.findIndex((q) => q.correctIndex < 0) >= 0 ? `Mark the correct answer of question ${cleaned.findIndex((q) => q.correctIndex < 0) + 1}`
      : null;
    if (problem) return setError(problem);
    setSaving(true);
    try {
      const body = { title: title.trim(), description: description.trim(), emoji, questions: cleaned };
      await (id ? api(`/api/quizzes/${id}`, { method: "PUT", body }) : api("/api/quizzes", { body }));
      navigate("/host");
    } catch (e) {
      setError((e as Error).message);
      setSaving(false);
    }
  };

  if (loading) return <div className="stage grid place-items-center"><Spinner /></div>;

  return (
    <div className="stage">
      <div className="relative mx-auto max-w-4xl px-5 py-6">
        <header className="flex flex-wrap items-center gap-3">
          <Logo />
          <div className="ml-auto flex gap-2">
            <Link to="/host"><Button variant="ghost" size="sm"><ArrowLeft className="size-4" /> Back</Button></Link>
            <Button variant="pink" size="sm" onClick={save} disabled={saving}><Save className="size-4" /> Save quiz</Button>
          </div>
        </header>

        <section className="glass mt-8 space-y-4 rounded-3xl p-6">
          <div className="flex flex-wrap gap-4">
            <div className="min-w-64 flex-1 space-y-4">
              <Input label="Title" value={title} onChange={(e) => setTitle(e.target.value)} maxLength={80} placeholder="Friday night trivia" />
              <Input label="Description" value={description} onChange={(e) => setDescription(e.target.value)} maxLength={200} placeholder="What's it about?" />
            </div>
            <div>
              <p className="mb-1.5 text-sm font-medium text-white/70">Icon</p>
              <div className="grid grid-cols-4 gap-1.5">
                {EMOJIS.map((e) => (
                  <button key={e} onClick={() => setEmoji(e)} aria-label={`Icon ${e}`}
                    className={`size-11 rounded-xl text-2xl cursor-pointer ${emoji === e ? "bg-white/25 ring-2 ring-white" : "bg-white/5 hover:bg-white/10"}`}>
                    {e}
                  </button>
                ))}
              </div>
            </div>
          </div>
        </section>

        <div className="mt-6 space-y-4">
          {questions.map((q, i) => (
            <section key={i} className="glass space-y-4 rounded-3xl p-6">
              <div className="flex items-center gap-2">
                <span className="font-display text-lg font-semibold text-white/70">Question {i + 1}</span>
                <select value={q.timeLimit} onChange={(e) => update(i, { timeLimit: Number(e.target.value) })}
                  aria-label="Time limit"
                  className="ml-auto h-9 rounded-xl border border-white/15 bg-night px-2 text-sm">
                  {TIMES.map((t) => <option key={t} value={t}>{t} seconds</option>)}
                </select>
                <Button variant="ghost" size="sm" aria-label="Move up" disabled={i === 0} onClick={() => move(i, -1)}><ArrowUp className="size-4" /></Button>
                <Button variant="ghost" size="sm" aria-label="Move down" disabled={i === questions.length - 1} onClick={() => move(i, 1)}><ArrowDown className="size-4" /></Button>
                <Button variant="danger" size="sm" aria-label="Delete question" disabled={questions.length === 1}
                  onClick={() => setQuestions((qs) => qs.filter((_, j) => j !== i))}><Trash2 className="size-4" /></Button>
              </div>
              <Input value={q.text} onChange={(e) => update(i, { text: e.target.value })} maxLength={200} placeholder="Type your question" className="font-display text-lg" />
              <div className="grid gap-3 sm:grid-cols-2">
                {q.choices.map((c, k) => (
                  <div key={k} className={`flex items-center gap-2 rounded-2xl p-2 ${ANSWER_STYLES[k].bg}`}>
                    <span className="grid size-9 shrink-0 place-items-center rounded-full bg-white/25 font-display font-bold">{ANSWER_STYLES[k].letter}</span>
                    <input value={c} maxLength={80} placeholder={k < 2 ? `Answer ${k + 1}` : `Answer ${k + 1} (optional)`}
                      onChange={(e) => update(i, { choices: q.choices.map((x, j) => (j === k ? e.target.value : x)) })}
                      className="h-10 min-w-0 flex-1 rounded-xl bg-black/15 px-3 font-semibold text-white placeholder:text-white/60 outline-none focus:bg-black/25" />
                    <button onClick={() => update(i, { correctIndex: k })} aria-label={`Mark answer ${ANSWER_STYLES[k].letter} correct`}
                      aria-pressed={q.correctIndex === k}
                      className={`grid size-10 shrink-0 place-items-center rounded-xl cursor-pointer ${q.correctIndex === k ? "bg-white text-night" : "bg-black/15 text-white/50 hover:bg-black/25"}`}>
                      <Check className="size-5" strokeWidth={3} />
                    </button>
                  </div>
                ))}
              </div>
            </section>
          ))}
        </div>

        <div className="mt-6 space-y-4">
          <ErrorNote message={error} />
          <div className="flex flex-wrap justify-between gap-3">
            <Button variant="ghost" onClick={() => setQuestions((qs) => [...qs, blank()])} disabled={questions.length >= 50}>
              <Plus className="size-4" /> Add question
            </Button>
            <Button variant="pink" onClick={save} disabled={saving}><Save className="size-4" /> Save quiz</Button>
          </div>
        </div>
      </div>
    </div>
  );
}
