import { QueryClient } from '@tanstack/react-query'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import type { User } from '@/lib/types'
import { clearQueriesOnUserChange, useAuthStore } from './auth'
import { useSessionStore } from './session'

const userA = { id: 'u-a', fullName: 'A', role: 'STUDENT', status: 'ACTIVE' } as User
const userB = { id: 'u-b', fullName: 'B', role: 'STUDENT', status: 'ACTIVE' } as User

describe('clearQueriesOnUserChange', () => {
  let client: QueryClient
  let unsubscribe: () => void
  const cached = () => client.getQueryData(['myCourses'])

  beforeEach(() => {
    useAuthStore.setState({ token: 'token-a', user: userA })
    client = new QueryClient()
    unsubscribe = clearQueriesOnUserChange(client)
    client.setQueryData(['myCourses'], ['course of A'])
    useSessionStore.getState().markStartedWallClock('ex-ft', Date.now() - 5000)
  })

  afterEach(() => unsubscribe())

  it('clears the cache on logout (button or 401 interceptor)', () => {
    useAuthStore.getState().logout()
    expect(cached()).toBeUndefined()
    expect(useSessionStore.getState().sessions).toEqual({})
  })

  it('clears the cache when another user logs in', () => {
    useAuthStore.getState().setAuth('token-b', userB)
    expect(cached()).toBeUndefined()
    expect(useSessionStore.getState().sessions).toEqual({})
  })

  it('keeps the cache when the same user gets a new token (password change)', () => {
    useAuthStore.getState().setAuth('token-a2', userA)
    expect(cached()).toEqual(['course of A'])
  })

  it('keeps the cache when the profile of the same user is updated', () => {
    useAuthStore.getState().setUser({ ...userA, fullName: 'A renamed' })
    expect(cached()).toEqual(['course of A'])
  })
})
