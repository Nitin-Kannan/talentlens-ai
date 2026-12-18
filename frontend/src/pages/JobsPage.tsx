import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { ApiError, createJob, errorMessage, listJobs } from '../api.ts'
import type { Job } from '../api.ts'
import ErrorBanner from '../components/ErrorBanner.tsx'

export default function JobsPage() {
  const navigate = useNavigate()
  const [jobs, setJobs] = useState<Job[]>([])
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)

  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})

  useEffect(() => {
    listJobs()
      .then(setJobs)
      .catch((error: unknown) => setLoadError(errorMessage(error)))
      .finally(() => setLoading(false))
  }, [])

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSaving(true)
    setFormError(null)
    setFieldErrors({})
    try {
      const job = await createJob(title, description)
      navigate(`/jobs/${job.id}`)
    } catch (error) {
      if (error instanceof ApiError) {
        setFieldErrors(error.fieldErrors)
      }
      setFormError(errorMessage(error))
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="grid gap-8 lg:grid-cols-5">
      <section className="lg:col-span-3">
        <h1 className="text-2xl font-bold">Jobs</h1>
        <p className="mt-1 text-sm text-slate-500">Open a job to upload resumes, rank candidates and run AI evaluations.</p>

        <div className="mt-6 space-y-3">
          {loading && <p className="text-sm text-slate-500">Loading jobs…</p>}
          {loadError && <ErrorBanner message={loadError} />}
          {!loading && !loadError && jobs.length === 0 && (
            <p className="rounded-lg border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
              No jobs yet. Create your first one.
            </p>
          )}
          {jobs.map((job) => (
            <Link
              key={job.id}
              to={`/jobs/${job.id}`}
              className="block rounded-xl border border-slate-200 bg-white p-4 shadow-sm transition hover:border-slate-400"
            >
              <h2 className="font-semibold">{job.title}</h2>
              <p className="mt-1 line-clamp-2 text-sm text-slate-600">{job.description}</p>
              <p className="mt-2 text-xs text-slate-400">Created {new Date(job.createdAt).toLocaleDateString()}</p>
            </Link>
          ))}
        </div>
      </section>

      <section className="lg:col-span-2">
        <form onSubmit={handleSubmit} className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="font-semibold">Create a job</h2>

          <label className="mt-4 block text-sm font-medium" htmlFor="title">Title</label>
          <input
            id="title"
            value={title}
            onChange={(event) => setTitle(event.target.value)}
            placeholder="Java Backend Developer"
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-slate-900 focus:outline-none"
          />
          {fieldErrors.title && <p className="mt-1 text-xs text-red-600">{fieldErrors.title}</p>}

          <label className="mt-4 block text-sm font-medium" htmlFor="description">Description</label>
          <textarea
            id="description"
            value={description}
            onChange={(event) => setDescription(event.target.value)}
            rows={8}
            placeholder="Responsibilities, required skills, experience…"
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-slate-900 focus:outline-none"
          />
          {fieldErrors.description && <p className="mt-1 text-xs text-red-600">{fieldErrors.description}</p>}
          <p className="mt-1 text-xs text-slate-400">A detailed description gives better AI explanations.</p>

          {formError && Object.keys(fieldErrors).length === 0 && (
            <div className="mt-4">
              <ErrorBanner message={formError} />
            </div>
          )}

          <button
            type="submit"
            disabled={saving}
            className="mt-5 w-full rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-700 disabled:opacity-60"
          >
            {saving ? 'Creating…' : 'Create job'}
          </button>
        </form>
      </section>
    </div>
  )
}
