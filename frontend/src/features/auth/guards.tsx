import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { LandingPage } from '@/features/landing/LandingPage'
import { homePathForRole } from '@/lib/moderation'
import type { Role } from '@/lib/types'
import { useAuthStore } from '@/stores/auth'

export function RequireAuth() {
  const token = useAuthStore((s) => s.token)
  const location = useLocation()
  if (!token) {
    // The home address shows the landing page to a visitor; any other page asks them to log in
    if (location.pathname === '/') return <LandingPage />
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  }
  return <Outlet />
}

export function RequireRole({ allow }: { allow: Role[] }) {
  const user = useAuthStore((s) => s.user)
  if (!user || !allow.includes(user.role)) {
    return <Navigate to={homePathForRole(user?.role)} replace />
  }
  return <Outlet />
}

export function GuestOnly() {
  const token = useAuthStore((s) => s.token)
  const role = useAuthStore((s) => s.user?.role)
  return token ? <Navigate to={homePathForRole(role)} replace /> : <Outlet />
}
