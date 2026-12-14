// The four answer slots: colour and letter. Phones and the big screen use the same mapping.
export const ANSWER_STYLES = [
  { letter: "A", bg: "bg-[#ff4f6d]", shadow: "shadow-[0_6px_0_#b8243f]", ring: "ring-[#ff4f6d]", hex: "#ff4f6d" },
  { letter: "B", bg: "bg-[#7c5cff]", shadow: "shadow-[0_6px_0_#4f33c4]", ring: "ring-[#7c5cff]", hex: "#7c5cff" },
  { letter: "C", bg: "bg-[#14b8a6]", shadow: "shadow-[0_6px_0_#0b7f73]", ring: "ring-[#14b8a6]", hex: "#14b8a6" },
  { letter: "D", bg: "bg-[#f59e0b]", shadow: "shadow-[0_6px_0_#b06f00]", ring: "ring-[#f59e0b]", hex: "#f59e0b" },
] as const;

export const REACTIONS = ["🔥", "😂", "😮", "👏", "❤️", "🎉", "🤯", "👀"] as const;

export function ordinal(n: number) {
  const s = ["th", "st", "nd", "rd"];
  const v = n % 100;
  return n + (s[(v - 20) % 10] || s[v] || s[0]);
}
