import { Navigate, useLocation } from 'react-router-dom'
import { PageLoader } from '@/components/common/Feedback'
import { useAuthStore } from '@/store/authStore'

export default function RequireAuth({ children, adminOnly = false }) {
  const status = useAuthStore((s) => s.status)
  const user = useAuthStore((s) => s.user)
  const location = useLocation()

  if (status === 'unknown') return <PageLoader />
  if (status !== 'authenticated') {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  }
  if (adminOnly && user?.role !== 'ADMIN') return <Navigate to="/" replace />
  return children
}
