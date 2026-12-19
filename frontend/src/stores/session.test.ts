import { beforeEach, describe, expect, it } from 'vitest'
import { answeredCount, isAnswered, startedAtFromRemaining, useSessionStore } from './session'

describe('session store', () => {
  beforeEach(() => useSessionStore.setState({ sessions: {} }))

  it('creates a session and records answers, flags and time', () => {
    const s = useSessionStore.getState()
    s.ensure('ex1', { title: 'Reading 1', questionCount: 3 })
    s.setAnswer('ex1', 'q1', ['o2'])
    s.setAnswer('ex1', 'q2', 'sponge')
    s.setAnswer('ex1', 'q3', '   ')
    s.toggleFlag('ex1', 'q2')
    s.setElapsed('ex1', 42)

    const session = useSessionStore.getState().sessions.ex1
    expect(session.title).toBe('Reading 1')
    expect(answeredCount(session)).toBe(2)
    expect(session.flags).toEqual(['q2'])
    expect(session.elapsed).toBe(42)

    s.toggleFlag('ex1', 'q2')
    expect(useSessionStore.getState().sessions.ex1.flags).toEqual([])
  })

  it('keeps existing progress when the runner opens the exercise again', () => {
    const s = useSessionStore.getState()
    s.ensure('ex1', { title: 'Old title', questionCount: 3 })
    s.setAnswer('ex1', 'q1', ['o1'])
    s.ensure('ex1', { title: 'New title', questionCount: 3 })
    const session = useSessionStore.getState().sessions.ex1
    expect(session.answers).toEqual({ q1: ['o1'] })
    expect(session.title).toBe('New title')
  })

  it('persists to localStorage so a reload restores the attempt', () => {
    useSessionStore.getState().setAnswer('ex2', 'q1', 'compost')
    const stored = JSON.parse(localStorage.getItem('ielts-sessions')!)
    expect(stored.state.sessions.ex2.answers).toEqual({ q1: 'compost' })
  })

  it('clears a session after submitting', () => {
    useSessionStore.getState().setAnswer('ex3', 'q1', 'x')
    useSessionStore.getState().clear('ex3')
    expect(useSessionStore.getState().sessions.ex3).toBeUndefined()
  })

  it('treats empty strings and empty selections as unanswered', () => {
    expect(isAnswered(undefined)).toBe(false)
    expect(isAnswered([])).toBe(false)
    expect(isAnswered('  ')).toBe(false)
    expect(isAnswered(['o1'])).toBe(true)
  })

  it('overwrites stale wall-clock startedAt and derives startedAt from remainingSeconds', () => {
    const stale = Date.now() - 3600_000
    useSessionStore.getState().markStartedWallClock('ft1', stale)
    expect(useSessionStore.getState().sessions.ft1.startedAt).toBe(stale)

    const fresh = startedAtFromRemaining(180, 180)
    useSessionStore.getState().markStartedWallClock('ft1', fresh)
    const updated = useSessionStore.getState().sessions.ft1
    expect(updated.startedAt).toBe(fresh)
    expect(updated.elapsed).toBeLessThanOrEqual(2)

    const mid = startedAtFromRemaining(120, 180)
    expect(Math.round((Date.now() - mid) / 1000)).toBe(60)
  })
})
