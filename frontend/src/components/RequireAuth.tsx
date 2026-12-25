import { Navigate, Outlet } from 'react-router'
import { useSession } from '../session.ts'

export default function RequireAuth() {
  const session = useSession()
  return session ? <Outlet /> : <Navigate to="/login" replace />
}
