import { lazy, StrictMode, Suspense, type ReactNode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter, Navigate, Route, Routes } from "react-router";
import { AuthProvider, useAuth } from "./auth";
import { Spinner } from "./components/ui";
import "./index.css";
import AuthPage from "./pages/AuthPage";
import Landing from "./pages/Landing";

const Play = lazy(() => import("./pages/Play"));
const Dashboard = lazy(() => import("./pages/Dashboard"));
const Editor = lazy(() => import("./pages/Editor"));
const HostGame = lazy(() => import("./pages/HostGame"));

function Loading() {
  return <div className="stage grid place-items-center"><Spinner /></div>;
}

function RequireHost({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  if (user === undefined) return <Loading />;
  return user ? children : <Navigate to="/login" replace />;
}

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <AuthProvider>
      <BrowserRouter>
        <Suspense fallback={<Loading />}>
          <Routes>
            <Route path="/" element={<Landing />} />
            <Route path="/play" element={<Play />} />
            <Route path="/login" element={<AuthPage mode="login" />} />
            <Route path="/register" element={<AuthPage mode="register" />} />
            <Route path="/host" element={<RequireHost><Dashboard /></RequireHost>} />
            <Route path="/host/quiz/new" element={<RequireHost><Editor /></RequireHost>} />
            <Route path="/host/quiz/:id" element={<RequireHost><Editor /></RequireHost>} />
            <Route path="/host/game/:pin" element={<RequireHost><HostGame /></RequireHost>} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </Suspense>
      </BrowserRouter>
    </AuthProvider>
  </StrictMode>,
);
