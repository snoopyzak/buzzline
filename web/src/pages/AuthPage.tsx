import { Sparkles } from "lucide-react";
import { useState, type FormEvent } from "react";
import { Link, Navigate, useNavigate } from "react-router";
import { useAuth } from "../auth";
import { Button, Card, ErrorNote, Input, Logo } from "../components/ui";
import { api } from "../lib/api";
import type { User } from "../lib/types";

export default function AuthPage({ mode }: { mode: "login" | "register" }) {
  const { user, setUser } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ name: "", email: "", password: "" });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  if (user) return <Navigate to="/host" replace />;

  const run = async (request: () => Promise<User>) => {
    setBusy(true);
    setError(null);
    try {
      setUser(await request());
      navigate("/host");
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  };

  const submit = (e: FormEvent) => {
    e.preventDefault();
    run(() =>
      mode === "login"
        ? api<User>("/api/auth/login", { body: { email: form.email, password: form.password } })
        : api<User>("/api/auth/register", { body: form }),
    );
  };

  const set = (key: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) =>
    setForm({ ...form, [key]: e.target.value });

  return (
    <div className="stage">
      <div className="relative mx-auto flex min-h-dvh max-w-md flex-col justify-center gap-6 px-5 py-10">
        <div className="text-center"><Logo size="lg" /></div>
        <Card className="space-y-5">
          <div>
            <h1 className="font-display text-3xl font-bold">{mode === "login" ? "Welcome back, host" : "Become a host"}</h1>
            <p className="mt-1 text-white/65">Players never need an account. Only hosts do, to keep their quizzes.</p>
          </div>

          <Button variant="pink" size="lg" className="w-full" disabled={busy}
            onClick={() => run(() => api<User>("/api/auth/demo", { method: "POST" }))}>
            <Sparkles className="size-5" /> Try it instantly, no sign-up
          </Button>

          <div className="flex items-center gap-3 text-xs uppercase tracking-widest text-white/40">
            <span className="h-px flex-1 bg-white/15" /> or <span className="h-px flex-1 bg-white/15" />
          </div>

          <form onSubmit={submit} className="space-y-4">
            {mode === "register" && <Input label="Your name" value={form.name} onChange={set("name")} required maxLength={40} />}
            <Input label="Email" type="email" value={form.email} onChange={set("email")} required autoComplete="email" />
            <Input label="Password" type="password" value={form.password} onChange={set("password")} required
              minLength={mode === "register" ? 8 : undefined}
              autoComplete={mode === "login" ? "current-password" : "new-password"} />
            <ErrorNote message={error} />
            <Button type="submit" size="lg" className="w-full" disabled={busy}>
              {mode === "login" ? "Sign in" : "Create account"}
            </Button>
          </form>
          <p className="text-center text-sm text-white/60">
            {mode === "login" ? "New here? " : "Already hosting? "}
            <Link className="font-semibold text-white hover:underline" to={mode === "login" ? "/register" : "/login"}>
              {mode === "login" ? "Create an account" : "Sign in"}
            </Link>
          </p>
        </Card>
      </div>
    </div>
  );
}
