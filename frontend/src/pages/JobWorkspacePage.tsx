import { useEffect, useState } from 'react'
import type { ChangeEvent } from 'react'
import { Link, useParams } from 'react-router'
import {
  errorMessage,
  getEvaluations,
  getJob,
  getMatches,
  listResumes,
  runEvaluations,
  uploadResume,
} from '../api.ts'
import type { Evaluation, Job, RankedResume } from '../api.ts'
import ErrorBanner from '../components/ErrorBanner.tsx'
import EvaluationCard from '../components/EvaluationCard.tsx'

const EVALUATE_TOP = 10

type WorkspaceData = {
  job: Job
  resumeCount: number
  matches: RankedResume[]
  evaluations: Evaluation[]
}

async function loadWorkspace(jobId: number): Promise<WorkspaceData> {
  const [job, resumes, matches, evaluations] = await Promise.all([
    getJob(jobId),
    listResumes(jobId),
    getMatches(jobId),
    getEvaluations(jobId),
  ])
  return { job, resumeCount: resumes.length, matches, evaluations }
}

export default function JobWorkspacePage() {
  const { jobId } = useParams()
  const id = Number(jobId)

  const [job, setJob] = useState<Job | null>(null)
  const [resumeCount, setResumeCount] = useState(0)
  const [matches, setMatches] = useState<RankedResume[]>([])
  const [evaluations, setEvaluations] = useState<Evaluation[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const [uploading, setUploading] = useState(false)
  const [uploadMessages, setUploadMessages] = useState<string[]>([])
  const [evaluating, setEvaluating] = useState(false)

  function applyWorkspace(data: WorkspaceData) {
    setJob(data.job)
    setResumeCount(data.resumeCount)
    setMatches(data.matches)
    setEvaluations(data.evaluations)
    setError(null)
  }

  useEffect(() => {
    loadWorkspace(id)
      .then(applyWorkspace)
      .catch((err: unknown) => setError(errorMessage(err)))
      .finally(() => setLoading(false))
  }, [id])

  async function refresh() {
    try {
      applyWorkspace(await loadWorkspace(id))
    } catch (err) {
      setError(errorMessage(err))
    }
  }

  async function handleUpload(event: ChangeEvent<HTMLInputElement>) {
    const files = Array.from(event.target.files ?? [])
    event.target.value = ''
    if (files.length === 0) return

    setUploading(true)
    const messages: string[] = []
    for (const file of files) {
      try {
        await uploadResume(id, file)
        messages.push(`✓ ${file.name} uploaded`)
      } catch (err) {
        messages.push(`✗ ${file.name}: ${errorMessage(err)}`)
      }
      setUploadMessages([...messages])
    }
    setUploading(false)
    await refresh()
  }

  async function handleEvaluate() {
    setEvaluating(true)
    setError(null)
    try {
      setEvaluations(await runEvaluations(id, EVALUATE_TOP))
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setEvaluating(false)
    }
  }

  if (loading) {
    return <p className="text-sm text-slate-500">Loading job…</p>
  }

  if (!job) {
    return (
      <div className="space-y-4">
        <ErrorBanner message={error ?? 'Job not found'} />
        <Link to="/" className="text-sm text-slate-500 hover:text-slate-900">← Back to jobs</Link>
      </div>
    )
  }

  return (
    <div className="space-y-8">
      <div>
        <Link to="/" className="text-sm text-slate-500 hover:text-slate-900">← Back to jobs</Link>
        <h1 className="mt-2 text-2xl font-bold">{job.title}</h1>
        <p className="mt-3 whitespace-pre-line rounded-xl border border-slate-200 bg-white p-4 text-sm text-slate-700">
          {job.description}
        </p>
      </div>

      {error && <ErrorBanner message={error} />}

      <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h2 className="font-semibold">Resumes</h2>
            <p className="text-sm text-slate-500">
              {resumeCount} uploaded to this job.
            </p>
          </div>
          <label className="cursor-pointer rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-800 hover:bg-slate-50">
            {uploading ? 'Uploading…' : 'Upload PDF or DOCX'}
            <input
              type="file"
              accept=".pdf,.docx"
              multiple
              disabled={uploading}
              onChange={handleUpload}
              className="hidden"
            />
          </label>
        </div>
        {uploadMessages.length > 0 && (
          <ul className="mt-3 space-y-1 text-sm text-slate-600">
            {uploadMessages.map((message) => (
              <li key={message}>{message}</li>
            ))}
          </ul>
        )}
      </section>

      <section>
        <h2 className="font-semibold">Ranked by meaning</h2>
        <p className="text-sm text-slate-500">Stage 1: embedding similarity between each resume and the job description.</p>
        {matches.length === 0 ? (
          <p className="mt-3 rounded-lg border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
            Upload resumes to see the ranking.
          </p>
        ) : (
          <div className="mt-3 overflow-hidden rounded-xl border border-slate-200 bg-white">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-4 py-3">#</th>
                  <th className="px-4 py-3">Resume</th>
                  <th className="px-4 py-3">Similarity</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {matches.map((match, index) => (
                  <tr key={match.resumeId}>
                    <td className="px-4 py-3 text-slate-400">{index + 1}</td>
                    <td className="px-4 py-3 font-medium">{match.originalFilename}</td>
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-3">
                        <div className="h-2 w-32 rounded-full bg-slate-100">
                          <div
                            className="h-2 rounded-full bg-slate-700"
                            style={{ width: `${Math.max(0, Math.min(1, match.similarity)) * 100}%` }}
                          />
                        </div>
                        <span className="tabular-nums text-slate-600">{match.similarity.toFixed(3)}</span>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section>
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h2 className="font-semibold">AI evaluation</h2>
            <p className="text-sm text-slate-500">
              Stage 2: the local LLM explains the top {EVALUATE_TOP}. Final score = 40% similarity + 60% LLM score.
            </p>
          </div>
          <button
            type="button"
            onClick={handleEvaluate}
            disabled={evaluating || matches.length === 0}
            className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-700 disabled:opacity-60"
          >
            {evaluating ? 'Evaluating… (this can take a minute)' : `Evaluate top ${EVALUATE_TOP}`}
          </button>
        </div>

        {evaluations.length === 0 ? (
          <p className="mt-3 rounded-lg border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
            No evaluations yet.
          </p>
        ) : (
          <div className="mt-4 space-y-4">
            {evaluations.map((evaluation, index) => (
              <EvaluationCard key={evaluation.matchResultId} evaluation={evaluation} rank={index + 1} />
            ))}
          </div>
        )}
      </section>
    </div>
  )
}
