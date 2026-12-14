import { useRemaining } from "../lib/clock";

/** A ring that drains as time runs out, turning red in the last five seconds. */
export function CountdownRing({ endsAt, total, size = 96 }: { endsAt: number; total: number; size?: number }) {
  const left = useRemaining(endsAt);
  const seconds = Math.ceil(left / 1000);
  const fraction = Math.min(1, left / (total * 1000));
  const r = size / 2 - 7;
  const c = 2 * Math.PI * r;
  const urgent = seconds <= 5;
  return (
    <div className="relative grid place-items-center" style={{ width: size, height: size }} role="timer" aria-label={`${seconds} seconds left`}>
      <svg width={size} height={size} className="-rotate-90">
        <circle cx={size / 2} cy={size / 2} r={r} stroke="rgba(255,255,255,0.15)" strokeWidth="8" fill="none" />
        <circle cx={size / 2} cy={size / 2} r={r} stroke={urgent ? "#ff4f6d" : "#ffcc33"} strokeWidth="8" fill="none"
          strokeLinecap="round" strokeDasharray={c} strokeDashoffset={c * (1 - fraction)} />
      </svg>
      <span className={`absolute font-display font-bold tabular-nums ${urgent ? "text-[#ff8da1]" : "text-sun"}`}
        style={{ fontSize: size * 0.36 }}>
        {seconds}
      </span>
    </div>
  );
}

export function CountdownBar({ endsAt, total }: { endsAt: number; total: number }) {
  const left = useRemaining(endsAt);
  const fraction = Math.min(1, left / (total * 1000));
  return (
    <div className="h-2 w-full overflow-hidden rounded-full bg-white/15">
      <div className={`h-full rounded-full ${fraction < 0.25 ? "bg-[#ff4f6d]" : "bg-sun"}`} style={{ width: `${fraction * 100}%` }} />
    </div>
  );
}
