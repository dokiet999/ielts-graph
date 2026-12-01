import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import type { User } from '@/lib/types'

interface AuthState {
  token: string | null
  user: User | null
  setAuth: (token: string, user: User) => void
  setUser: (user: User) => void
  logout: () => void
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      token: null,
      user: null,
      setAuth: (token, user) => set({ token, user }),
      setUser: (user) => set({ user }),
      logout: () => set({ token: null, user: null }),
    }),
    {
      name: 'ielts-auth',
      // v1: Bearer JWT. Older sessions stored "Basic base64(user:password)" or the "demo" marker:
      // they are dropped so no password stays in localStorage.
      version: 1,
      migrate: () => ({ token: null, user: null }),
    },
  ),
)
