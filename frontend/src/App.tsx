import { Link, Route, Routes } from 'react-router'
import RequireAuth from './components/RequireAuth.tsx'
import AuthPage from './pages/AuthPage.tsx'
import JobsPage from './pages/JobsPage.tsx'
import JobWorkspacePage from './pages/JobWorkspacePage.tsx'
import { clearSession, useSession } from './session.ts'

export default function App() {
  const session = useSession()

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between gap-4 px-6 py-4">
          <Link to="/" className="text-lg font-semibold tracking-tight text-slate-900">
            TalentLens AI
          </Link>
          {session && (
            <div className="flex items-center gap-4 text-sm">
              <span className="text-slate-600">{session.user.fullName}</span>
              <button
                type="button"
                onClick={clearSession}
                className="rounded-lg border border-slate-300 px-3 py-1.5 font-medium hover:border-slate-500"
              >
                Log out
              </button>
            </div>
          )}
        </div>
      </header>

      <main className="mx-auto max-w-5xl px-6 py-8">
        <Routes>
          <Route path="/login" element={<AuthPage key="login" mode="login" />} />
          <Route path="/register" element={<AuthPage key="register" mode="register" />} />
          <Route element={<RequireAuth />}>
            <Route path="/" element={<JobsPage />} />
            <Route path="/jobs/:jobId" element={<JobWorkspacePage />} />
          </Route>
          <Route path="*" element={<p className="text-slate-600">Page not found.</p>} />
        </Routes>
      </main>
    </div>
  )
}
