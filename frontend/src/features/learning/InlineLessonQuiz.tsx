import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useMutation } from '@tanstack/react-query'
import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  Lightbulb,
  RotateCcw,
  XCircle,
} from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { EmptyState, ErrorState, Skeleton } from '@/components/ui/states'
import { ChoiceQuestion } from '@/features/runner/questions/ChoiceQuestion'
import { DropListQuestion } from '@/features/runner/questions/DropListQuestion'
import { BlankInput } from '@/features/runner/questions/FillBlankQuestion'
import { api, errorMessage } from '@/lib/api'
import { splitBlank } from '@/lib/grading'
import { useExercise, useSubmit } from '@/lib/queries'
import type { ReadingContent } from '@/lib/types'
import { cn, SKILL_LABEL } from '@/lib/utils'
import { isAnswered, useSessionStore } from '@/stores/session'

function isReadingPassage(content: unknown): content is ReadingContent {
  return (
    Boolean(content) &&
    typeof content === 'object' &&
    'paragraphs' in (content as Record<string, unknown>) &&
    Array.isArray((content as ReadingContent).paragraphs) &&
    (content as ReadingContent).paragraphs.some((p) => p.text?.trim())
  )
}

export function InlineLessonQuiz({
  exerciseId,
  onBackToLesson,
}: {
  exerciseId: string
  onBackToLesson: () => void
}) {
  const { data: exercise, isLoading, error, refetch } = useExercise(exerciseId)
  const submit = useSubmit()
  const session = useSessionStore((s) => s.sessions[exerciseId])
  const { ensure, setAnswer, setQuizIndex, markChecked, clear } = useSessionStore()
  const [submittedResult, setSubmittedResult] = useState<{
    submissionId: string
    correctCount: number
    totalCount: number
  } | null>(null)

  useEffect(() => {
    if (!exercise) return
    const count = exercise.questionGroups.reduce((n, g) => n + g.questions.length, 0)
    ensure(exercise.id, { title: exercise.title, questionCount: count })
  }, [exercise, ensure])

  const checkMutation = useMutation({
    mutationFn: ({ questionId, answer }: { questionId: string; answer: string | string[] }) =>
      api.checkAnswer(exerciseId, questionId, answer),
    onSuccess: (res, { questionId }) => {
      markChecked(exerciseId, questionId, res)
    },
  })

  if (isLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-14" />
        <Skeleton className="h-80" />
      </div>
    )
  }

  if (error || !exercise) {
    return <ErrorState message={errorMessage(error)} onRetry={() => refetch()} />
  }

  if (exercise.skillType === 'WRITING' || exercise.skillType === 'SPEAKING') {
    return (
      <div className="space-y-4">
        <Button variant="ghost" size="sm" onClick={onBackToLesson} className="-ml-3">
          <ArrowLeft /> Quay lại bài giảng
        </Button>
        <div className="card space-y-4 p-6">
          <div className="flex flex-wrap items-center gap-2">
            <Badge tone="info">{SKILL_LABEL[exercise.skillType]}</Badge>
            <Badge tone="neutral">Bài thực hành</Badge>
          </div>
          <h2 className="text-2xl font-bold tracking-tight">{exercise.title}</h2>
          {exercise.instruction && (
            <p className="whitespace-pre-line text-sm text-muted-foreground">
              {exercise.instruction}
            </p>
          )}
          <div className="pt-2">
            <Button asChild>
              <Link to={`/run/${exercise.id}`}>
                Mở phòng luyện {SKILL_LABEL[exercise.skillType]} <ArrowRight />
              </Link>
            </Button>
          </div>
        </div>
      </div>
    )
  }

  const items = exercise.questionGroups.flatMap((group) =>
    group.questions.map((question) => ({ group, question })),
  )

  if (items.length === 0) {
    return (
      <div className="space-y-4">
        <Button variant="ghost" size="sm" onClick={onBackToLesson} className="-ml-3">
          <ArrowLeft /> Quay lại bài giảng
        </Button>
        <EmptyState title="Bài quiz này chưa có câu hỏi." />
      </div>
    )
  }

  if (submittedResult) {
    return (
      <div className="space-y-4">
        <Button variant="ghost" size="sm" onClick={onBackToLesson} className="-ml-3">
          <ArrowLeft /> Quay lại bài giảng
        </Button>
        <div className="card space-y-5 p-6 sm:p-8">
          <div className="flex items-center gap-3">
            <CheckCircle2 className="size-8 shrink-0 text-success" />
            <div>
              <h2 className="text-xl font-bold">Đã hoàn thành Quiz bài học!</h2>
              <p className="text-sm text-muted-foreground">{exercise.title}</p>
            </div>
          </div>

          <div className="rounded-2xl bg-success-soft/70 p-5">
            <p className="text-sm text-muted-foreground">Kết quả kiểm tra</p>
            <p className="mt-1 text-3xl font-bold text-success">
              {submittedResult.correctCount}/{submittedResult.totalCount} câu đúng
            </p>
          </div>

          <div className="flex flex-wrap gap-3">
            <Button
              variant="outline"
              onClick={() => {
                clear(exercise.id)
                setSubmittedResult(null)
              }}
            >
              <RotateCcw /> Làm lại Quiz
            </Button>
            <Button variant="outline" asChild>
              <Link to={`/submissions/${submittedResult.submissionId}`}>
                Xem chi tiết đáp án
              </Link>
            </Button>
            <Button onClick={onBackToLesson}>
              Quay lại bài giảng <ArrowRight />
            </Button>
          </div>
        </div>
      </div>
    )
  }

  const index = Math.min(session?.quizIndex ?? 0, items.length - 1)
  const { group, question } = items[index]
  const value = session?.answers[question.id]
  const check = session?.checked[question.id]
  const checkedEntries = session?.checked ?? {}
  const checkedCount = Object.keys(checkedEntries).length
  const allChecked = checkedCount === items.length
  const isLast = index === items.length - 1
  const blank = question.questionType === 'FILL_BLANK' ? splitBlank(question.questionText) : null

  const goTo = (nextIdx: number) => {
    checkMutation.reset()
    setQuizIndex(exercise.id, nextIdx)
  }

  const handleFinishQuiz = () => {
    const currentSession = useSessionStore.getState().sessions[exercise.id]
    const correctCount = Object.values(currentSession?.checked ?? {}).filter((c) => c.correct).length
    submit.mutate(
      {
        exerciseId: exercise.id,
        answers: currentSession?.answers ?? {},
        timeSpent: currentSession?.elapsed ?? 0,
      },
      {
        onSuccess: (res) => {
          clear(exercise.id)
          setSubmittedResult({
            submissionId: res.id,
            correctCount,
            totalCount: items.length,
          })
        },
      },
    )
  }

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <Button variant="ghost" size="sm" onClick={onBackToLesson} className="-ml-3">
          <ArrowLeft /> Quay lại bài giảng
        </Button>
        <Badge tone="primary">
          <Lightbulb className="size-3.5" /> Quiz bài học · Câu {index + 1}/{items.length}
        </Badge>
      </div>

      <div className="card overflow-hidden">
        {/* Quiz header & progress */}
        <div className="space-y-4 border-b bg-muted/30 p-5 sm:p-6">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h1 className="text-xl font-bold tracking-tight sm:text-2xl">{exercise.title}</h1>
            <span className="text-xs font-medium text-muted-foreground">
              Đã kiểm tra {checkedCount}/{items.length} câu
            </span>
          </div>

          <div
            className="h-2.5 w-full overflow-hidden rounded-full bg-muted"
            aria-label={`Đã kiểm tra ${checkedCount}/${items.length} câu`}
          >
            <div
              className="h-full rounded-full bg-success transition-all duration-300"
              style={{ width: `${(checkedCount / items.length) * 100}%` }}
            />
          </div>

          {items.length > 1 && (
            <div className="flex flex-wrap gap-1.5">
              {items.map(({ question: q }, i) => {
                const c = checkedEntries[q.id]
                return (
                  <button
                    key={q.id}
                    type="button"
                    onClick={() => goTo(i)}
                    className={cn(
                      'size-8 rounded-lg border text-xs font-semibold transition-colors',
                      i === index && 'ring-2 ring-primary ring-offset-1',
                      c?.correct && 'border-success bg-success-soft text-success',
                      c && !c.correct && 'border-danger bg-danger-soft text-danger',
                      !c && 'bg-surface hover:bg-muted',
                    )}
                  >
                    {q.number}
                  </button>
                )
              })}
            </div>
          )}
        </div>

        {/* Optional Audio or Reading Passage */}
        {(exercise.audioUrl || isReadingPassage(exercise.content)) && (
          <div className="space-y-3 border-b bg-surface px-5 py-4 sm:px-6">
            {exercise.audioUrl && (
              <audio controls src={exercise.audioUrl} className="w-full" />
            )}
            {isReadingPassage(exercise.content) && (
              <details open className="rounded-xl border bg-muted/30 p-4">
                <summary className="cursor-pointer text-sm font-semibold">
                  {exercise.content.passageTitle || 'Ngữ liệu đọc hiểu'}
                </summary>
                <div className="mt-3 max-h-60 space-y-2.5 overflow-y-auto pr-2 text-sm leading-relaxed">
                  {exercise.content.paragraphs.map((p, idx) => (
                    <p key={idx}>
                      {p.label && <strong className="mr-1.5">{p.label}.</strong>}
                      {p.text}
                    </p>
                  ))}
                </div>
              </details>
            )}
          </div>
        )}

        {/* Question prompt & options */}
        <div className="space-y-5 p-5 sm:p-6">
          <div>
            <h2 className="text-lg font-bold tracking-tight">
              {group.groupTitle ?? 'Chọn 1 đáp án đúng'}
            </h2>
            {group.groupInstruction && (
              <p className="mt-1 text-sm text-muted-foreground">{group.groupInstruction}</p>
            )}
          </div>

          {question.questionType === 'FILL_BLANK' ? (
            <div className="rounded-xl bg-muted/60 px-5 py-4 text-base leading-loose">
              {blank ? blank[0] : question.questionText}
              <BlankInput
                question={question}
                value={value}
                onChange={(v) => !check && setAnswer(exercise.id, question.id, v)}
                correct={check?.correct}
              />
              {blank?.[1]}
            </div>
          ) : (
            <div className="space-y-4">
              <div className="whitespace-pre-line rounded-xl bg-muted/60 px-5 py-4 text-base leading-relaxed">
                {question.questionText}
              </div>
              {question.questionType === 'DROPLIST' ? (
                <DropListQuestion
                  question={question}
                  group={group}
                  value={value}
                  onChange={(v) => !check && setAnswer(exercise.id, question.id, v)}
                />
              ) : (
                <ChoiceQuestion
                  size="lg"
                  question={question}
                  group={group}
                  value={value}
                  onChange={(v) => !check && setAnswer(exercise.id, question.id, v)}
                  correctIds={check?.correctOptionIds}
                />
              )}
            </div>
          )}

          {(checkMutation.error || submit.error) && (
            <p className="rounded-xl bg-danger-soft px-4 py-2.5 text-sm text-danger">
              {errorMessage(checkMutation.error ?? submit.error)}
            </p>
          )}

          {check && (
            <div
              className={cn(
                'rounded-2xl border p-4',
                check.correct
                  ? 'border-success/30 bg-success-soft/70'
                  : 'border-danger/30 bg-danger-soft/70',
              )}
            >
              <p
                className={cn(
                  'flex items-center gap-2 font-bold',
                  check.correct ? 'text-success' : 'text-danger',
                )}
              >
                {check.correct ? <CheckCircle2 className="size-5" /> : <XCircle className="size-5" />}
                {check.correct ? 'Chính xác!' : 'Chưa chính xác'}
              </p>
              {!check.correct && check.acceptedAnswers.length > 0 && (
                <p className="mt-1 text-sm">
                  Đáp án đúng: <b>{check.acceptedAnswers.join(' / ')}</b>
                </p>
              )}
              {check.explanation && (
                <p className="mt-2 flex items-start gap-2 text-sm text-foreground/85">
                  <Lightbulb className="mt-0.5 size-4 shrink-0 text-warning" />
                  <span>{check.explanation}</span>
                </p>
              )}
            </div>
          )}
        </div>

        {/* Footer controls */}
        <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/20 px-5 py-4 sm:px-6">
          <Button
            variant="outline"
            onClick={() => goTo(index - 1)}
            disabled={index === 0}
          >
            Câu trước
          </Button>

          {!check ? (
            <Button
              onClick={() => {
                if (!isAnswered(value)) return
                checkMutation.mutate({ questionId: question.id, answer: value! })
              }}
              disabled={!isAnswered(value)}
              loading={checkMutation.isPending}
            >
              Kiểm tra
            </Button>
          ) : allChecked ? (
            <Button
              variant={check.correct ? 'success' : 'primary'}
              onClick={handleFinishQuiz}
              loading={submit.isPending}
            >
              Hoàn thành & Lưu điểm
            </Button>
          ) : isLast ? (
            <Button
              onClick={() =>
                goTo(items.findIndex(({ question: q }) => !checkedEntries[q.id]))
              }
            >
              Câu chưa làm
            </Button>
          ) : (
            <Button
              variant={check.correct ? 'success' : 'primary'}
              onClick={() => goTo(index + 1)}
            >
              Tiếp tục <ArrowRight />
            </Button>
          )}
        </div>
      </div>
    </div>
  )
}
