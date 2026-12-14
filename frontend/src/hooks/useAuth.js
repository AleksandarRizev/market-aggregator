import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect } from 'react'
import * as authApi from '@/api/auth'
import { refreshAccessToken } from '@/api/client'
import { useAuthStore } from '@/store/authStore'

export function useSessionBootstrap() {
  useEffect(() => {
    if (useAuthStore.getState().status !== 'unknown') return
    refreshAccessToken().catch(() => useAuthStore.getState().clearSession())
  }, [])
}

export function useAuth() {
  const queryClient = useQueryClient()
  const user = useAuthStore((s) => s.user)
  const status = useAuthStore((s) => s.status)
  const setSession = useAuthStore((s) => s.setSession)
  const clearSession = useAuthStore((s) => s.clearSession)

  const login = useMutation({
    mutationFn: authApi.login,
    onSuccess: (data) => {
      setSession(data)
      queryClient.invalidateQueries({ queryKey: ['me'] })
    },
  })

  const register = useMutation({
    mutationFn: authApi.register,
    onSuccess: (data) => setSession(data),
  })

  const logout = async () => {
    try {
      await authApi.logout()
    } finally {
      clearSession()
      queryClient.removeQueries({ queryKey: ['me'] })
    }
  }

  return {
    user,
    status,
    isAuthenticated: status === 'authenticated',
    isAdmin: user?.role === 'ADMIN',
    login,
    register,
    logout,
  }
}
