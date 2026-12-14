import confetti from "canvas-confetti";

let fire: confetti.CreateTypes | null = null;

/** Confetti on our own canvas, without the worker (a blob: worker would need a looser CSP). */
function cannon() {
  if (!fire) {
    const canvas = document.createElement("canvas");
    canvas.style.cssText = "position:fixed;inset:0;width:100%;height:100%;pointer-events:none;z-index:60";
    document.body.appendChild(canvas);
    fire = confetti.create(canvas, { resize: true, useWorker: false });
  }
  return fire;
}

const COLORS = ["#ff4f8b", "#7c5cff", "#14c8a8", "#ffb020", "#ffffff"];

export function celebrate(big = false) {
  if (matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  const shoot = cannon();
  const base = { colors: COLORS, ticks: 260, gravity: 0.9, scalar: big ? 1.2 : 1 };
  shoot({ ...base, particleCount: big ? 160 : 80, spread: 80, origin: { x: 0.5, y: 0.6 } });
  if (big) {
    setTimeout(() => shoot({ ...base, particleCount: 90, angle: 60, spread: 70, origin: { x: 0, y: 0.75 } }), 250);
    setTimeout(() => shoot({ ...base, particleCount: 90, angle: 120, spread: 70, origin: { x: 1, y: 0.75 } }), 400);
  }
}
