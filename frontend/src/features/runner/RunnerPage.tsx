import { useEffect, useState } from 'react'
import { useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { AlertTriangle, Clock } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent } from '@/components/ui/dialog'
import { ErrorState, PageLoader } from '@/components/ui/states'
import { api, errorMessage } from '@/lib/api'
import { useExercise, useSubmit } from '@/lib/queries'
import type { Exercise, ExerciseType } from '@/lib/types'
import { cn, EXERCISE_TYPE_LABEL, formatClock } from '@/lib/utils'
import { isAnswered, isInProgress, startedAtFromRemaining, useSessionStore } from '@/stores/session'
import { ExitConfirmDialog } from './ExitConfirmDialog'
import { QuizRunner } from './quiz/QuizRunner'
import { SpeakingRunner } from './speaking/SpeakingRunner'
import { SplitPaneRunner } from './test/SplitPaneRunner'
import { useRunnerTimer } from './test/useRunnerTimer'
import { TestIntroScreen } from './TestIntroScreen'
import { WritingRunner } from './writing/WritingRunner'

const questionCount = (ex: Exercise) =>
  ex.questionGroups.reduce((n, g) => n + g.questions.length, 0)

export function sectionTabForType(type: ExerciseType) {
  if (type === 'FINAL_TEST') return 'final-test'
  if (type === 'MOCK_TEST') return 'mock-tests'
  return 'exercises'
}

function useExitTo(exercise: Exercise, sectionIdOverride?: string | null) {
  const navigate = useNavigate()
  const tab = sectionTabForType(exercise.exerciseType)
  const targetSectionId = sectionIdOverride ?? exercise.sectionId
  return () =>
    exercise.courseId && targetSectionId
      ? navigate(`/learn/${exercise.courseId}/${targetSectionId}/${tab}`)
      : navigate('/')
}

function useFinish(exercise: Exercise, sectionIdOverride?: string | null) {
  const navigate = useNavigate()
  const submit = useSubmit()
  const clear = useSessionStore((s) => s.clear)
  const targetSectionId = sectionIdOverride ?? exercise.sectionId
  const finish = () => {
    const session = useSessionStore.getState().sessions[exercise.id]
    submit.mutate(
      {
        exerciseId: exercise.id,
        answers: session?.answers ?? {},
        timeSpent: session?.elapsed ?? 0,
      },
      {
        onSuccess: (submission) => {
          clear(exercise.id)
          if (exercise.exerciseType === 'FINAL_TEST' && exercise.courseId && targetSectionId) {
            navigate(`/learn/${exercise.courseId}/${targetSectionId}/final-test`, {
              replace: true,
            })
          } else {
            navigate(`/submissions/${submission.id}`, { replace: true })
          }
        },
      },
    )
  }
  return { finish, submit }
}

/** Shown when a submission fails outside the confirm dialog (auto-submit, quiz), e.g. 409 max attempts. */
function SubmitError({ error }: { error: unknown }) {
  if (!error) return null
  return (
    <div
      role="alert"
      className="fixed inset-x-4 top-20 z-50 mx-auto w-fit max-w-md rounded-xl bg-danger-soft px-4 py-3 text-sm text-danger shadow-lg"
    >
      {errorMessage(error)}
    </div>
  )
}

function TestRunner({
  exercise,
  sectionIdOverride,
  onExit,
}: {
  exercise: Exercise
  sectionIdOverride?: string | null
  onExit: () => void
}) {
  const session = useSessionStore((s) => s.sessions[exercise.id])
  const { setAnswer, toggleFlag, setHighlights } = useSessionStore()
  const [confirmOpen, setConfirmOpen] = useState(false)
  const { finish, submit } = useFinish(exercise, sectionIdOverride)
  const { elapsed, remaining } = useRunnerTimer(exercise.id, exercise.timeLimit, {
    running: !submit.isPending && !submit.isSuccess,
    onExpire: finish,
  })

  const answers = session?.answers ?? {}
  const flags = session?.flags ?? []
  const total = questionCount(exercise)
  const answered = exercise.questionGroups
    .flatMap((g) => g.questions)
    .filter((q) => isAnswered(answers[q.id])).length
  const lowTime = remaining !== null && remaining <= 60

  return (
    <>
      <SplitPaneRunner
        exercise={exercise}
        mode="answer"
        answers={answers}
        onAnswer={(qid, v) => setAnswer(exercise.id, qid, v)}
        flags={flags}
        onToggleFlag={(qid) => toggleFlag(exercise.id, qid)}
        highlights={session?.highlights ?? []}
        onHighlightsChange={(next) => setHighlights(exercise.id, next)}
        status={
          <div className="flex items-center gap-3">
            <span className="hidden font-semibold sm:inline">Làm bài</span>
            <span
              className={cn(
                'flex items-center gap-1.5 font-semibold tabular-nums text-info',
                lowTime && 'text-danger',
              )}
              aria-live={lowTime ? 'polite' : 'off'}
              title={remaining !== null ? 'Thời gian còn lại' : 'Thời gian đã làm'}
            >
              <Clock className="size-4" />
              {formatClock(remaining ?? elapsed)}
            </span>
          </div>
        }
        footerLabel={EXERCISE_TYPE_LABEL[exercise.exerciseType]}
        finalAction={
          <Button onClick={() => setConfirmOpen(true)} loading={submit.isPending}>
            Nộp bài
          </Button>
        }
        onExit={onExit}
      />

      <Dialog open={confirmOpen} onOpenChange={setConfirmOpen}>
        <DialogContent title="Nộp bài?" description={`Bạn đã trả lời ${answered}/${total} câu.`}>
          <div className="space-y-2 text-sm">
            {answered < total && (
              <p className="flex items-center gap-2 rounded-xl bg-warning-soft px-3 py-2 text-warning">
                <AlertTriangle className="size-4" /> Còn {total - answered} câu chưa trả lời.
              </p>
            )}
            {flags.length > 0 && (
              <p className="text-muted-foreground">
                Bạn đang đánh dấu {flags.length} câu để xem lại.
              </p>
            )}
            {submit.error && <p className="text-danger">{errorMessage(submit.error)}</p>}
          </div>
          <div className="mt-6 flex justify-end gap-2">
            <Button variant="outline" onClick={() => setConfirmOpen(false)}>
              Làm tiếp
            </Button>
            <Button onClick={finish} loading={submit.isPending}>
              Nộp bài
            </Button>
          </div>
        </DialogContent>
      </Dialog>

      {!confirmOpen && <SubmitError error={submit.error} />}
      {submit.isPending && !confirmOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/30">
          <div className="rounded-2xl bg-surface px-6 py-4 font-medium shadow-xl">
            Đang nộp bài...
          </div>
        </div>
      )}
    </>
  )
}

function Quiz({ exercise, onExit }: { exercise: Exercise; onExit: () => void }) {
  const { finish, submit } = useFinish(exercise)
  return (
    <>
      <QuizRunner
        exercise={exercise}
        onExit={onExit}
        onFinish={finish}
        finishing={submit.isPending}
      />
      <SubmitError error={submit.error} />
    </>
  )
}

export function RunnerPage() {
  const { exerciseId } = useParams()
  const [searchParams] = useSearchParams()
  const { data: exercise, isLoading, error, refetch } = useExercise(exerciseId)
  const ensure = useSessionStore((s) => s.ensure)
  const markInProgress = useSessionStore((s) => s.markInProgress)
  const markStartedWallClock = useSessionStore((s) => s.markStartedWallClock)
  const clear = useSessionStore((s) => s.clear)
  const session = useSessionStore((s) => (exerciseId ? s.sessions[exerciseId] : undefined))
  const [startedId, setStartedId] = useState<string | null>(null)
  const [starting, setStarting] = useState(false)
  const [startError, setStartError] = useState<string | null>(null)

  const activeSectionId = searchParams.get('sectionId') ?? exercise?.sectionId ?? null
  const isFinalTest = exercise?.exerciseType === 'FINAL_TEST'
  const isLocalFinalValid =
    Boolean(session?.startedAt) &&
    (!exercise?.timeLimit || Date.now() < session!.startedAt! + exercise.timeLimit * 1000)
  const hasProgress = isFinalTest
    ? Boolean(session?.inProgress) && isLocalFinalValid
    : isInProgress(session)

  useEffect(() => {
    if (exercise)
      ensure(exercise.id, { title: exercise.title, questionCount: questionCount(exercise) })
  }, [exercise, ensure])

  // Clear expired local FINAL_TEST sessions so the learner lands on TestIntroScreen instead of 00:00
  useEffect(() => {
    if (
      exercise &&
      isFinalTest &&
      session &&
      (session.inProgress || session.startedAt !== undefined) &&
      !isLocalFinalValid
    ) {
      clear(exercise.id)
    }
  }, [exercise, isFinalTest, session, isLocalFinalValid, clear])

  // Verify and resync with the server whenever resuming a locally saved FINAL_TEST session
  useEffect(() => {
    if (!exercise || !isFinalTest || !hasProgress || startedId === exercise.id || !activeSectionId) {
      return
    }
    let cancelled = false
    api
      .startSectionFinalTest(activeSectionId)
      .then((srv) => {
        if (cancelled) return
        markStartedWallClock(
          exercise.id,
          startedAtFromRemaining(srv.remainingSeconds, exercise.timeLimit),
        )
        setStartedId(exercise.id)
      })
      .catch((err) => {
        if (cancelled) return
        clear(exercise.id)
        setStartedId(null)
        setStartError(errorMessage(err))
      })
    return () => {
      cancelled = true
    }
  }, [exercise, isFinalTest, hasProgress, startedId, activeSectionId, markStartedWallClock, clear])

  if (isLoading) return <PageLoader />
  if (error || !exercise) {
    return (
      <div className="p-6">
        <ErrorState message={errorMessage(error)} onRetry={() => refetch()} />
      </div>
    )
  }

  const handleStart = async () => {
    if (exercise.exerciseType === 'FINAL_TEST') {
      if (!activeSectionId) {
        setStartError('Không xác định được chương của bài thi Final Test.')
        return
      }
      setStarting(true)
      setStartError(null)
      try {
        const srv = await api.startSectionFinalTest(activeSectionId)
        markStartedWallClock(
          exercise.id,
          startedAtFromRemaining(srv.remainingSeconds, exercise.timeLimit),
        )
        setStartedId(exercise.id)
      } catch (err) {
        setStartError(errorMessage(err))
      } finally {
        setStarting(false)
      }
      return
    }
    markInProgress(exercise.id)
    setStartedId(exercise.id)
  }

  const requiresIntro =
    exercise.exerciseType === 'MOCK_TEST' || exercise.exerciseType === 'FINAL_TEST'

  return (
    <RunnerContent
      exercise={exercise}
      sectionIdOverride={activeSectionId}
      started={!requiresIntro || startedId === exercise.id || hasProgress}
      onStart={() => void handleStart()}
      hasProgress={hasProgress}
      starting={starting}
      startError={startError}
    />
  )
}

function RunnerContent({
  exercise,
  sectionIdOverride,
  started,
  hasProgress,
  starting,
  startError,
  onStart,
}: {
  exercise: Exercise
  sectionIdOverride?: string | null
  started: boolean
  hasProgress: boolean
  starting: boolean
  startError: string | null
  onStart: () => void
}) {
  const navigateBack = useExitTo(exercise, sectionIdOverride)
  const markInProgress = useSessionStore((s) => s.markInProgress)
  const [exitOpen, setExitOpen] = useState(false)

  if (!started) {
    return (
      <TestIntroScreen
        exercise={exercise}
        totalQuestions={questionCount(exercise)}
        hasProgress={hasProgress}
        starting={starting}
        startError={startError}
        onStart={onStart}
        onExit={navigateBack}
      />
    )
  }

  const requestExit = () => setExitOpen(true)
  const confirmExit = () => {
    markInProgress(exercise.id)
    setExitOpen(false)
    navigateBack()
  }

  return (
    <>
      {exercise.skillType === 'WRITING' ? (
        <WritingRunner exercise={exercise} onExit={requestExit} />
      ) : exercise.skillType === 'SPEAKING' ? (
        <SpeakingRunner exercise={exercise} onExit={requestExit} />
      ) : exercise.exerciseType === 'LESSON' ? (
        <Quiz exercise={exercise} onExit={requestExit} />
      ) : (
        <TestRunner exercise={exercise} sectionIdOverride={sectionIdOverride} onExit={requestExit} />
      )}

      <ExitConfirmDialog
        open={exitOpen}
        onOpenChange={setExitOpen}
        onConfirmExit={confirmExit}
      />
    </>
  )
}
