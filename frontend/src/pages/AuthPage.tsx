import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, Navigate } from 'react-router'
import { ApiError, errorMessage, login, register } from '../api.ts'
import ErrorBanner from '../components/ErrorBanner.tsx'
import { saveSession, useSession } from '../session.ts'

type AuthPageProps = {
  mode: 'login' | 'register'
}

const INPUT_CLASS =
  'mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-slate-900 focus:outline-none'

export default function AuthPage({ mode }: AuthPageProps) {
  const session = useSession()
  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})

  const registering = mode === 'register'

  if (session) {
    return <Navigate to="/" replace />
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmitting(true)
    setFormError(null)
    setFieldErrors({})
    try {
      saveSession(registering ? await register(fullName, email, password) : await login(email, password))
    } catch (error) {
      if (error instanceof ApiError) {
        setFieldErrors(error.fieldErrors)
      }
      setFormError(errorMessage(error))
      setSubmitting(false)
    }
  }

  return (
    <div className="mx-auto max-w-sm">
      <form onSubmit={handleSubmit} noValidate className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <h1 className="text-xl font-bold">{registering ? 'Create your account' : 'Log in'}</h1>

        {registering && (
          <>
            <label className="mt-4 block text-sm font-medium" htmlFor="fullName">Full name</label>
            <input
              id="fullName"
              autoComplete="name"
              value={fullName}
              onChange={(event) => setFullName(event.target.value)}
              className={INPUT_CLASS}
            />
            {fieldErrors.fullName && <p className="mt-1 text-xs text-red-600">{fieldErrors.fullName}</p>}
          </>
        )}

        <label className="mt-4 block text-sm font-medium" htmlFor="email">Email</label>
        <input
          id="email"
          type="email"
          autoComplete="email"
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          className={INPUT_CLASS}
        />
        {fieldErrors.email && <p className="mt-1 text-xs text-red-600">{fieldErrors.email}</p>}

        <label className="mt-4 block text-sm font-medium" htmlFor="password">Password</label>
        <input
          id="password"
          type="password"
          autoComplete={registering ? 'new-password' : 'current-password'}
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          className={INPUT_CLASS}
        />
        {fieldErrors.password && <p className="mt-1 text-xs text-red-600">{fieldErrors.password}</p>}

        {formError && Object.keys(fieldErrors).length === 0 && (
          <div className="mt-4">
            <ErrorBanner message={formError} />
          </div>
        )}

        <button
          type="submit"
          disabled={submitting}
          className="mt-5 w-full rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-700 disabled:opacity-60"
        >
          {submitting ? 'Please wait…' : registering ? 'Create account' : 'Log in'}
        </button>
      </form>

      <p className="mt-4 text-center text-sm text-slate-500">
        {registering ? 'Already have an account? ' : 'New here? '}
        <Link to={registering ? '/login' : '/register'} className="font-medium text-slate-900 underline">
          {registering ? 'Log in' : 'Create an account'}
        </Link>
      </p>
    </div>
  )
}
