import type { QueryClient } from '@tanstack/react-query'
import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import type { User } from '@/lib/types'
import { useSessionStore } from './session'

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

/**
 * Cached queries belong to one account and their keys do not include the user, so the cache is dropped
 * whenever the signed-in user changes: the logout button, a 401 that ends the session (expired or revoked
 * token, locked account) or a login as someone else. A new token for the same user (password change)
 * keeps the cache. Returns the unsubscribe function.
 */
export function clearQueriesOnUserChange(queryClient: QueryClient): () => void {
  return useAuthStore.subscribe((state, previous) => {
    if (state.user?.id !== previous.user?.id) {
      queryClient.clear()
      useSessionStore.getState().clearAll()
    }
  })
}
