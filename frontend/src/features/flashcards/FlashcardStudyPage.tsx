import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  Layers,
  RotateCcw,
  Sparkles,
  Volume2,
} from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ProgressBar } from '@/components/ui/progress'
import { EmptyState, ErrorState, PageLoader } from '@/components/ui/states'
import { errorMessage } from '@/lib/api'
import {
  useDueFlashcardsStudy,
  useFlashcardStudy,
  useReviewFlashcard,
} from '@/lib/queries'
import type { FlashcardItem, FlashcardRating, FlashcardStudyMode } from '@/lib/types'
import { FlipFlashcard } from './FlipFlashcard'

function speakWord(card: FlashcardItem) {
  if (card.audioUrl) {
    new Audio(card.audioUrl).play().catch(() => { })
    return
  }
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.cancel()
    const utter = new SpeechSynthesisUtterance(card.term)
    utter.lang = 'en-GB'
    utter.rate = 0.92
    window.speechSynthesis.speak(utter)
  }
}

export function FlashcardStudyPage({ dueMode = false }: { dueMode?: boolean }) {
  const { deckId } = useParams()
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const modeParam = (searchParams.get('mode')?.toUpperCase() ?? 'DUE') as FlashcardStudyMode
  const mode: FlashcardStudyMode =
    modeParam === 'ALL' || modeParam === 'UNLEARNED' ? modeParam : 'DUE'

  const deckQuery = useFlashcardStudy(dueMode ? undefined : deckId, mode)
  const dueQuery = useDueFlashcardsStudy(dueMode)
  const query = dueMode ? dueQuery : deckQuery

  const reviewMutation = useReviewFlashcard()

  const [queue, setQueue] = useState<FlashcardItem[]>([])
  const [initialized, setInitialized] = useState(false)
  const [flipped, setFlipped] = useState(false)
  const [reviewedCount, setReviewedCount] = useState(0)
  const [justCompletedBanner, setJustCompletedBanner] = useState(false)
  const [latestCoursePct, setLatestCoursePct] = useState<number | null>(null)

  useEffect(() => {
    setInitialized(false)
    setQueue([])
    setFlipped(false)
    setReviewedCount(0)
    setJustCompletedBanner(false)
    setLatestCoursePct(null)
  }, [deckId, mode, dueMode])

  useEffect(() => {
    if (query.data && !initialized) {
      setQueue(query.data.cards)
      setInitialized(true)
    }
  }, [query.data, initialized])

  const current = queue[0] ?? null

  const handleRate = useCallback(
    (rating: FlashcardRating) => {
      if (!current || reviewMutation.isPending) return
      reviewMutation.mutate(
        { cardId: current.id, rating },
        {
          onSuccess: (res) => {
            if (res.deckJustCompleted) {
              setJustCompletedBanner(true)
            }
            if (res.courseProgressPercent !== null && res.courseProgressPercent !== undefined) {
              setLatestCoursePct(res.courseProgressPercent)
            }
            setReviewedCount((c) => c + 1)
            setFlipped(false)
            setQueue((prev) => {
              const [, ...rest] = prev
              // Re-queue AGAIN cards inside the active session so the learner practices them again.
              if (rating === 'AGAIN') {
                return [...rest, res.card]
              }
              return rest
            })
          },
        },
      )
    },
    [current, reviewMutation],
  )

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (!current) return
      if (e.code === 'Space') {
        e.preventDefault()
        setFlipped((f) => !f)
        return
      }
      if (!flipped) return
      if (e.key === 'Enter' || e.key === 'ArrowRight') {
        e.preventDefault()
        handleRate('GOOD')
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [current, flipped, handleRate])

  if (query.isLoading) return <PageLoader />
  if (query.error || !query.data) {
    return <ErrorState message={errorMessage(query.error)} onRetry={() => query.refetch()} />
  }

  const deck = query.data.deck
  const totalInitial = query.data.cards.length
  const remaining = queue.length
  const doneInQueue = Math.max(0, totalInitial - remaining)

  const backHref = deck?.courseId && deck?.sectionId
    ? `/learn/${deck.courseId}/${deck.sectionId}/flashcards`
    : '/flashcards'

  return (
    <div className="min-h-screen bg-muted/30 px-4 py-6 lg:px-8">
      <div className="mx-auto max-w-3xl space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-3">
          <Button variant="outline" size="sm" onClick={() => navigate(backHref)}>
            <ArrowLeft /> Quay lại
          </Button>
          <div className="min-w-0 flex-1 text-center">
            <p className="truncate font-semibold">
              {dueMode ? 'Ôn tập thẻ đến hạn' : deck?.title ?? 'Học Flashcards'}
            </p>
            <p className="text-xs text-muted-foreground">
              {dueMode
                ? `Còn ${remaining} thẻ đến hạn`
                : `Chế độ: ${mode === 'ALL' ? 'Tất cả thẻ' : mode === 'UNLEARNED' ? 'Thẻ chưa nhớ' : 'Đến hạn ôn'} · Còn ${remaining} thẻ`}
            </p>
          </div>
          <Badge tone="info" className="shrink-0">
            Đã ôn: {reviewedCount}
          </Badge>
        </header>

        {totalInitial > 0 && (
          <ProgressBar
            value={doneInQueue}
            max={totalInitial}
            tone={remaining === 0 ? 'success' : 'primary'}
          />
        )}

        {justCompletedBanner && (
          <div className="flex items-center gap-3 rounded-2xl border border-success/40 bg-success-soft px-4 py-3 text-sm text-success">
            <CheckCircle2 className="size-5 shrink-0" />
            <span>
              Chúc mừng! Bạn đã đạt ≥ 80% số thẻ trong bộ này và hoàn thành mục Flashcards
              {latestCoursePct !== null ? ` (Tiến độ khóa học: ${latestCoursePct}%)` : ''}.
            </span>
          </div>
        )}

        {totalInitial === 0 ? (
          <div className="card p-8">
            <EmptyState
              icon={Layers}
              title="Không có thẻ nào cần ôn trong chế độ này"
              description="Bạn đã hoàn thành hết các thẻ đến hạn. Bạn có thể ôn lại toàn bộ thẻ nếu muốn."
              action={
                <div className="flex flex-wrap justify-center gap-2">
                  {!dueMode && deckId && mode !== 'ALL' && (
                    <Button asChild>
                      <Link to={`/flashcards/study/${deckId}?mode=ALL`}>
                        <RotateCcw /> Học toàn bộ bộ thẻ
                      </Link>
                    </Button>
                  )}
                  <Button variant="outline" asChild>
                    <Link to={backHref}>Quay lại danh sách</Link>
                  </Button>
                </div>
              }
            />
          </div>
        ) : !current ? (
          <div className="card space-y-5 p-8 text-center">
            <div className="mx-auto flex size-16 items-center justify-center rounded-2xl bg-success-soft text-success">
              <Sparkles className="size-8" />
            </div>
            <div>
              <h2 className="text-2xl font-bold">Hoàn thành phiên ôn tập!</h2>
              <p className="mt-1 text-muted-foreground">
                Bạn đã ôn xong {reviewedCount} lượt thẻ trong phiên này.
                {latestCoursePct !== null && (
                  <> Tiến độ khóa học hiện tại: <strong className="text-foreground">{latestCoursePct}%</strong>.</>
                )}
              </p>
            </div>
            <div className="flex flex-wrap justify-center gap-3">
              {!dueMode && deckId && (
                <Button
                  variant="outline"
                  onClick={() => {
                    setQueue(query.data?.cards ?? [])
                    setFlipped(false)
                  }}
                >
                  <RotateCcw /> Ôn lại lượt nữa
                </Button>
              )}
              <Button asChild>
                <Link to={backHref}>Hoàn tất</Link>
              </Button>
            </div>
          </div>
        ) : (
          <div className="space-y-5">
            <FlipFlashcard
              flipped={flipped}
              onToggle={() => setFlipped((f) => !f)}
              front={
                <>
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-2">
                      {current.partOfSpeech && <Badge tone="neutral">{current.partOfSpeech}</Badge>}
                      <Badge tone={current.masteryStatus === 'MASTERED' ? 'success' : 'neutral'}>
                        {current.masteryStatus}
                      </Badge>
                    </div>
                    <button
                      type="button"
                      aria-label="Phát âm từ vựng"
                      onClick={(e) => {
                        e.stopPropagation()
                        speakWord(current)
                      }}
                      className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-sm font-medium text-info hover:bg-muted"
                    >
                      <Volume2 className="size-4" /> Phát âm
                    </button>
                  </div>

                  <div className="my-auto py-8 text-center">
                    <h1 className="text-3xl font-bold tracking-tight sm:text-4xl">{current.term}</h1>
                    {current.phonetic && (
                      <p className="mt-2 text-lg text-muted-foreground">{current.phonetic}</p>
                    )}
                    <p className="mt-8 text-xs text-muted-foreground">
                      Nhấn vào thẻ hoặc phím <kbd className="rounded border px-1.5 py-0.5">Space</kbd>{' '}
                      để xem nghĩa
                    </p>
                  </div>

                  <div className="text-center text-xs text-muted-foreground">
                    Mặt trước · Nhấn để lật thẻ
                  </div>
                </>
              }
              back={
                <>
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-2">
                      {current.partOfSpeech && <Badge tone="neutral">{current.partOfSpeech}</Badge>}
                      <Badge tone={current.masteryStatus === 'MASTERED' ? 'success' : 'neutral'}>
                        {current.masteryStatus}
                      </Badge>
                    </div>
                    <button
                      type="button"
                      aria-label="Phát âm từ vựng"
                      onClick={(e) => {
                        e.stopPropagation()
                        speakWord(current)
                      }}
                      className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-sm font-medium text-info hover:bg-muted"
                    >
                      <Volume2 className="size-4" /> Phát âm
                    </button>
                  </div>

                  <div className="my-auto space-y-4 py-4">
                    <div>
                      <div className="flex flex-wrap items-baseline gap-2">
                        <span className="text-2xl font-bold">{current.term}</span>
                        {current.phonetic && (
                          <span className="text-sm text-muted-foreground">{current.phonetic}</span>
                        )}
                      </div>
                      <p className="mt-2 text-lg font-semibold text-primary">
                        {current.definitionVi}
                      </p>
                      {current.definitionEn && (
                        <p className="mt-1 text-sm text-muted-foreground">{current.definitionEn}</p>
                      )}
                    </div>

                    {current.exampleSentence && (
                      <div className="rounded-xl bg-muted/50 p-3.5 text-sm">
                        <span className="font-medium text-foreground">Ví dụ: </span>
                        <span className="italic text-foreground/90">“{current.exampleSentence}”</span>
                      </div>
                    )}

                    {current.collocations.length > 0 && (
                      <div className="flex flex-wrap items-center gap-1.5 text-xs">
                        <span className="font-semibold text-muted-foreground">Collocations:</span>
                        {current.collocations.map((col) => (
                          <Badge key={col} tone="info">
                            {col}
                          </Badge>
                        ))}
                      </div>
                    )}

                    {current.synonyms.length > 0 && (
                      <div className="flex flex-wrap items-center gap-1.5 text-xs">
                        <span className="font-semibold text-muted-foreground">Synonyms:</span>
                        {current.synonyms.map((syn) => (
                          <Badge key={syn} tone="neutral">
                            {syn}
                          </Badge>
                        ))}
                      </div>
                    )}
                  </div>

                  <div className="text-center text-xs text-muted-foreground">
                    Nhấn Space để lật lại, Enter hoặc → để sang thẻ tiếp theo
                  </div>
                </>
              }
            />

            {reviewMutation.error && (
              <p className="rounded-xl bg-danger-soft px-4 py-2 text-sm text-danger">
                {errorMessage(reviewMutation.error)}
              </p>
            )}

            {!flipped ? (
              <Button className="w-full" size="lg" onClick={() => setFlipped(true)}>
                Lật thẻ xem đáp án (Space)
              </Button>
            ) : (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <Button
                  type="button"
                  size="lg"
                  variant="outline"
                  disabled={reviewMutation.isPending}
                  onClick={() => handleRate('AGAIN')}
                >
                  <RotateCcw /> Ôn lại sau
                </Button>
                <Button
                  type="button"
                  size="lg"
                  disabled={reviewMutation.isPending}
                  onClick={() => handleRate('GOOD')}
                >
                  Tiếp theo <ArrowRight />
                </Button>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  )
}

