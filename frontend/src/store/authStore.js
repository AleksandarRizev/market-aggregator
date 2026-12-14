import { create } from 'zustand'

export const useAuthStore = create((set) => ({
  user: null,
  accessToken: null,
  status: 'unknown',

  setSession: ({ accessToken, user }) => set({ accessToken, user, status: 'authenticated' }),

  clearSession: () => set({ accessToken: null, user: null, status: 'anonymous' }),
}))

export const selectIsAdmin = (state) => state.user?.role === 'ADMIN'
