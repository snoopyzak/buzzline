import type { ButtonHTMLAttributes, InputHTMLAttributes, ReactNode } from "react";
import { Link } from "react-router";

const VARIANTS = {
  primary: "bg-white text-night shadow-[0_5px_0_#b9b2d9] hover:brightness-95",
  pink: "bg-pink text-white shadow-[0_5px_0_#b5245a] hover:brightness-105",
  violet: "bg-violet text-white shadow-[0_5px_0_#4f33c4] hover:brightness-105",
  ghost: "bg-white/10 text-white hover:bg-white/15 shadow-[0_4px_0_rgba(0,0,0,0.25)]",
  danger: "bg-[#ff4f6d]/15 text-[#ff8da1] hover:bg-[#ff4f6d]/25",
} as const;

export function Button({
  variant = "primary", size = "md", className = "", ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: keyof typeof VARIANTS; size?: "sm" | "md" | "lg" }) {
  const sizes = { sm: "h-9 px-3 text-sm rounded-xl", md: "h-11 px-5 rounded-2xl", lg: "h-14 px-7 text-lg rounded-2xl" };
  return (
    <button
      {...props}
      className={`inline-flex items-center justify-center gap-2 font-display font-semibold transition active:translate-y-[3px] active:shadow-none disabled:opacity-50 disabled:pointer-events-none cursor-pointer ${VARIANTS[variant]} ${sizes[size]} ${className}`}
    />
  );
}

export function Input({ label, className = "", ...props }: InputHTMLAttributes<HTMLInputElement> & { label?: string }) {
  const input = (
    <input
      {...props}
      className={`h-12 w-full rounded-2xl border border-white/15 bg-white/10 px-4 text-white placeholder:text-white/40 outline-none focus:border-white/50 focus:bg-white/15 ${className}`}
    />
  );
  if (!label) return input;
  return (
    <label className="block space-y-1.5">
      <span className="text-sm font-medium text-white/70">{label}</span>
      {input}
    </label>
  );
}

export function Logo({ size = "md" }: { size?: "md" | "lg" }) {
  return (
    <Link to="/" className="inline-flex items-center gap-2.5 font-display font-bold tracking-tight text-white">
      <span className={`grid place-items-center rounded-2xl bg-gradient-to-br from-pink to-violet shadow-lg shadow-pink/20 ${size === "lg" ? "size-14" : "size-10"}`}>
        <svg viewBox="0 0 64 64" className={size === "lg" ? "size-9" : "size-6"}>
          <path d="M36 8 18 36h12l-4 20 20-30H34z" fill="#fff" />
        </svg>
      </span>
      <span className={size === "lg" ? "text-4xl" : "text-2xl"}>Buzzline</span>
    </Link>
  );
}

export function Card({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <div className={`glass rounded-3xl p-6 ${className}`}>{children}</div>;
}

export function Spinner({ label }: { label?: string }) {
  return (
    <div className="flex flex-col items-center gap-3 text-white/70">
      <div className="size-10 animate-spin rounded-full border-4 border-white/20 border-t-white" />
      {label && <p>{label}</p>}
    </div>
  );
}

export function ErrorNote({ message }: { message: string | null }) {
  if (!message) return null;
  return <p role="alert" className="rounded-2xl bg-[#ff4f6d]/15 px-4 py-3 text-sm text-[#ffb3c0]">{message}</p>;
}
