// Mirrors the server's Views records (server/.../game/Views.java).
export type Phase = "LOBBY" | "QUESTION" | "REVEAL" | "LEADERBOARD" | "FINISHED";

export interface PlayerChip { id: string; name: string; avatar: string; connected: boolean }

export interface QuestionView {
  index: number; total: number; text: string; choices: string[]; timeLimit: number; endsAt: number;
}

export interface RevealView { correctIndex: number; counts: number[]; correctCount: number; answered: number }

export interface Standing {
  id: string; name: string; avatar: string; score: number; rank: number; previousRank: number;
  lastPoints: number; lastCorrect: boolean; streak: number; correctCount: number;
}

export interface HostView {
  type: "host"; pin: string; title: string; phase: Phase; questionCount: number; players: PlayerChip[];
  question: QuestionView | null; answered: number; reveal: RevealView | null; leaderboard: Standing[]; now: number;
}

export interface Me { id: string; name: string; avatar: string; score: number; rank: number; streak: number; correctCount: number }

export interface Result { answered: boolean; correct: boolean; points: number; correctIndex: number; correctText: string }

export interface PlayerView {
  type: "player"; pin: string; title: string; phase: Phase; questionCount: number; me: Me; playerCount: number;
  question: QuestionView | null; myChoice: number | null; result: Result | null; podium: Standing[]; now: number;
}

export interface Welcome { type: "welcome"; pin: string; playerId: string; secret: string }
export interface Reaction { type: "reaction"; emoji: string; name: string; avatar: string }
export interface ErrorMessage { type: "error"; message: string }
export interface Kicked { type: "kicked"; message: string }

export type ServerMessage = HostView | PlayerView | Welcome | Reaction | ErrorMessage | Kicked;

export interface User { id: string; email: string; name: string }

export interface QuizSummary {
  id: string; title: string; description: string; emoji: string; questionCount: number; library: boolean; updatedAt: string;
}

export interface Question { text: string; choices: string[]; correctIndex: number; timeLimit: number }

export interface Quiz {
  id: string; title: string; description: string; emoji: string; library: boolean; mine: boolean; questions: Question[];
}

export interface GameSummary {
  id: string; quizTitle: string; finishedAt: string; playerCount: number; questionCount: number; averageAccuracy: number;
  hardest: { index: number; text: string; accuracy: number } | null;
  podium: { rank: number; name: string; avatar: string; score: number }[];
}
