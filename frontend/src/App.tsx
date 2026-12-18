import { Link, Route, Routes } from 'react-router'
import JobsPage from './pages/JobsPage.tsx'
import JobWorkspacePage from './pages/JobWorkspacePage.tsx'

export default function App() {
  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto max-w-5xl px-6 py-4">
          <Link to="/" className="text-lg font-semibold tracking-tight text-slate-900">
            TalentLens AI
          </Link>
        </div>
      </header>

      <main className="mx-auto max-w-5xl px-6 py-8">
        <Routes>
          <Route path="/" element={<JobsPage />} />
          <Route path="/jobs/:jobId" element={<JobWorkspacePage />} />
          <Route path="*" element={<p className="text-slate-600">Page not found.</p>} />
        </Routes>
      </main>
    </div>
  )
}
