import { clearSession, getSession } from './session.ts'
import type { Session } from './session.ts'

export type Job = {
  id: number
  title: string
  description: string
  createdAt: string
}

export type Resume = {
  id: number
  jobId: number
  originalFilename: string
  contentType: string
  textPreview: string
  uploadedAt: string
}

export type RankedResume = {
  resumeId: number
  originalFilename: string
  similarity: number
  textPreview: string
}

export type MatchStatus = 'DONE' | 'FAILED'

export type Evaluation = {
  matchResultId: number
  resumeId: number
  originalFilename: string
  status: MatchStatus
  similarityScore: number
  llmScore: number | null
  finalScore: number | null
  strengths: string[]
  gaps: string[]
  reasoning: string
}

type ProblemDetail = {
  title?: string
  detail?: string
  status?: number
  errors?: Record<string, string>
}

export class ApiError extends Error {
  status: number
  fieldErrors: Record<string, string>

  constructor(message: string, status: number, fieldErrors: Record<string, string> = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const token = getSession()?.token
  const headers = new Headers(init?.headers)
  if (token) {
    headers.set('Authorization', `Bearer ${token}`)
  }

  const response = await fetch(path, { ...init, headers })
  if (!response.ok) {
    if (response.status === 401 && token && getSession()?.token === token) {
      clearSession()
    }
    const problem: ProblemDetail | null = await response.json().catch(() => null)
    throw new ApiError(
      problem?.detail ?? problem?.title ?? `Request failed with status ${response.status}`,
      response.status,
      problem?.errors ?? {},
    )
  }
  return (await response.json()) as T
}

export function register(fullName: string, email: string, password: string): Promise<Session> {
  return request<Session>('/api/auth/register', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ fullName, email, password }),
  })
}

export function login(email: string, password: string): Promise<Session> {
  return request<Session>('/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password }),
  })
}

export function listJobs(): Promise<Job[]> {
  return request<Job[]>('/api/jobs')
}

export function getJob(id: number): Promise<Job> {
  return request<Job>(`/api/jobs/${id}`)
}

export function createJob(title: string, description: string): Promise<Job> {
  return request<Job>('/api/jobs', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ title, description }),
  })
}

export function listResumes(jobId: number): Promise<Resume[]> {
  return request<Resume[]>(`/api/jobs/${jobId}/resumes`)
}

export function uploadResume(jobId: number, file: File): Promise<Resume> {
  const form = new FormData()
  form.append('file', file)
  return request<Resume>(`/api/jobs/${jobId}/resumes`, { method: 'POST', body: form })
}

export function getMatches(jobId: number, limit = 10): Promise<RankedResume[]> {
  return request<RankedResume[]>(`/api/jobs/${jobId}/matches?limit=${limit}`)
}

export function getEvaluations(jobId: number): Promise<Evaluation[]> {
  return request<Evaluation[]>(`/api/jobs/${jobId}/evaluations`)
}

export function runEvaluations(jobId: number, top = 5): Promise<Evaluation[]> {
  return request<Evaluation[]>(`/api/jobs/${jobId}/evaluations?top=${top}`, { method: 'POST' })
}

export function errorMessage(error: unknown): string {
  return error instanceof Error ? error.message : 'Something went wrong'
}
