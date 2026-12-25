import { useSyncExternalStore } from 'react'

export type User = {
  id: number
  email: string
  fullName: string
  role: string
}

export type Session = {
  token: string
  expiresAt: string
  user: User
}

const STORAGE_KEY = 'talentlens.session'

const listeners = new Set<() => void>()
let current: Session | null = readStoredSession()

function readStoredSession(): Session | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) return null
    const session = JSON.parse(raw) as Session
    return new Date(session.expiresAt).getTime() > Date.now() ? session : null
  } catch {
    return null
  }
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export function getSession(): Session | null {
  return current
}

export function saveSession(session: Session): void {
  current = session
  localStorage.setItem(STORAGE_KEY, JSON.stringify(session))
  listeners.forEach((listener) => listener())
}

export function clearSession(): void {
  current = null
  localStorage.removeItem(STORAGE_KEY)
  listeners.forEach((listener) => listener())
}

export function useSession(): Session | null {
  return useSyncExternalStore(subscribe, getSession)
}
