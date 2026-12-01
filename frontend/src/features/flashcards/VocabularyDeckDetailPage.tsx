import { useEffect, useMemo, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import {
  ArrowLeft,
  ArrowRight,
  ArrowUp,
  BookmarkCheck,
  BookmarkPlus,
  BookOpen,
  Brain,
  CheckCircle2,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  Clock,
  Eye,
  EyeOff,
  HelpCircle,
  Layers,
  Maximize2,
  Minimize2,
  MoreHorizontal,
  RotateCcw,
  Sparkles,
  Star,
  ThumbsUp,
  Users,
  Volume2,
  X,
} from 'lucide-react'
import { LogoMark } from '@/components/Logo'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent } from '@/components/ui/dialog'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from '@/components/ui/menu'
import { ProgressBar } from '@/components/ui/progress'
import { Select } from '@/components/ui/select'
import { EmptyState, ErrorState, PageLoader } from '@/components/ui/states'
import { errorMessage } from '@/lib/api'
import {
  useFlashcardStudy,
  useQuickSaveFlashcard,
} from '@/lib/queries'
import type { FlashcardItem, FlashcardStudyMode } from '@/lib/types'
import { cn, percent } from '@/lib/utils'
import { FlipFlashcard } from './FlipFlashcard'

type StatusFilter = 'ALL' | 'LEARNED' | 'NEW' | 'DUE' | 'WRONG'
type SortOrder = 'DEFAULT' | 'AZ' | 'DUE_FIRST' | 'STARRED'

const STAR_STORAGE_KEY = 'ielts-vocab-stars'

function loadStars(): Set<string> {
  try {
    const raw = localStorage.getItem(STAR_STORAGE_KEY)
    return raw ? new Set(JSON.parse(raw) as string[]) : new Set()
  } catch {
    return new Set()
  }
}

function saveStars(stars: Set<string>) {
  try {
    localStorage.setItem(STAR_STORAGE_KEY, JSON.stringify([...stars]))
  } catch {
    // ignore storage quota errors
  }
}

function speakText(text: string, audioUrl?: string | null) {
  if (audioUrl) {
    new Audio(audioUrl).play().catch(() => {})
    return
  }
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.cancel()
    const utter = new SpeechSynthesisUtterance(text)
    utter.lang = 'en-GB'
    utter.rate = 0.92
    window.speechSynthesis.speak(utter)
  }
}

function isCardDue(card: FlashcardItem, nowMs: number) {
  return !card.nextReviewAt || new Date(card.nextReviewAt).getTime() <= nowMs
}

function isCardWrong(card: FlashcardItem) {
  return card.lapses > 0 || card.masteryStatus === 'LEARNING'
}

const MASTERY_BADGE: Record<
  FlashcardItem['masteryStatus'],
  { label: string; bg: string; icon: typeof Sparkles }
> = {
  NEW: { label: 'Từ mới', bg: 'bg-muted text-muted-foreground', icon: Sparkles },
  LEARNING: { label: 'Cần ôn lại', bg: 'bg-warning-soft text-warning', icon: Clock },
  REVIEWING: { label: 'Đã nhớ', bg: 'bg-info-soft text-info', icon: BookOpen },
  MASTERED: { label: 'Thành thạo', bg: 'bg-success-soft text-success', icon: CheckCircle2 },
}

export function VocabularyDeckDetailPage() {
  const { deckId } = useParams()
  const navigate = useNavigate()
  const { data, isLoading, error, refetch } = useFlashcardStudy(deckId, 'ALL')
  const quickSave = useQuickSaveFlashcard()

  const [viewTab, setViewTab] = useState<'LIST' | 'FLASHCARD'>('LIST')
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL')
  const [sortOrder, setSortOrder] = useState<SortOrder>('DEFAULT')
  const [hideDefinitions, setHideDefinitions] = useState(false)
  const [compactMode, setCompactMode] = useState(false)
  const [expandedIds, setExpandedIds] = useState<Record<string, boolean>>({})
  const [peekIds, setPeekIds] = useState<Record<string, boolean>>({})
  const [stars, setStars] = useState<Set<string>>(() => loadStars())
  const [savedIds, setSavedIds] = useState<Set<string>>(() => new Set())
  const [guideOpen, setGuideOpen] = useState(false)

  // Large-flashcard modal & inline viewer state
  const [largeModalOpen, setLargeModalOpen] = useState(false)
  const [cardIdx, setCardIdx] = useState(0)
  const [flipped, setFlipped] = useState(false)

  const cards = data?.cards ?? []
  const nowMs = Date.now()

  const filteredAndSorted = useMemo(() => {
    const filtered = cards.filter((c) => {
      if (statusFilter === 'LEARNED') return c.repetitions >= 1
      if (statusFilter === 'NEW') return c.repetitions === 0 && c.masteryStatus === 'NEW'
      if (statusFilter === 'DUE') return isCardDue(c, nowMs)
      if (statusFilter === 'WRONG') return isCardWrong(c)
      return true
    })

    const list = [...filtered]
    if (sortOrder === 'AZ') {
      list.sort((a, b) => a.term.localeCompare(b.term))
    } else if (sortOrder === 'DUE_FIRST') {
      list.sort((a, b) => {
        const aDue = isCardDue(a, nowMs) ? 0 : 1
        const bDue = isCardDue(b, nowMs) ? 0 : 1
        return aDue - bDue || a.ordering - b.ordering
      })
    } else if (sortOrder === 'STARRED') {
      list.sort((a, b) => {
        const aStar = stars.has(a.id) ? 0 : 1
        const bStar = stars.has(b.id) ? 0 : 1
        return aStar - bStar || a.ordering - b.ordering
      })
    }
    return list
  }, [cards, statusFilter, sortOrder, stars, nowMs])

  const filteredAndSortedCount = filteredAndSorted.length

  useEffect(() => {
    if (!largeModalOpen) return
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault()
        setLargeModalOpen(false)
        return
      }
      if (filteredAndSortedCount <= 1) return
      if (e.key === 'ArrowLeft') {
        e.preventDefault()
        setFlipped(false)
        setCardIdx((i) => (i > 0 ? i - 1 : filteredAndSortedCount - 1))
      } else if (e.key === 'ArrowRight') {
        e.preventDefault()
        setFlipped(false)
        setCardIdx((i) => (i + 1 < filteredAndSortedCount ? i + 1 : 0))
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [largeModalOpen, filteredAndSortedCount])

  if (isLoading) return <PageLoader />
  if (error || !data || !data.deck) {
    return <ErrorState message={errorMessage(error)} onRetry={() => refetch()} />
  }

  const deck = data.deck
  const learnedCount = deck.learnedCards
  const newCount = deck.newCards ?? cards.filter((c) => c.repetitions === 0 && c.masteryStatus === 'NEW').length
  const dueCount = deck.dueCards
  const wrongCount = deck.wrongCards ?? cards.filter(isCardWrong).length
  const learnerCount = deck.completedLearnerCount ?? 0

  const backTarget =
    deck.courseId && deck.sectionId
      ? `/learn/${deck.courseId}/${deck.sectionId}/vocabulary`
      : '/vocabulary'

  const startStudy = (mode: FlashcardStudyMode) => {
    navigate(`/flashcards/study/${deck.id}?mode=${mode}`)
  }

  const toggleFilter = (f: StatusFilter) => {
    setStatusFilter((prev) => (prev === f ? 'ALL' : f))
  }

  const toggleStar = (cardId: string) => {
    setStars((prev) => {
      const next = new Set(prev)
      if (next.has(cardId)) next.delete(cardId)
      else next.add(cardId)
      saveStars(next)
      return next
    })
  }

  const handleBookmark = (card: FlashcardItem) => {
    if (savedIds.has(card.id) || quickSave.isPending) return
    quickSave.mutate(
      {
        term: card.term,
        phonetic: card.phonetic ?? undefined,
        partOfSpeech: card.partOfSpeech ?? undefined,
        definitionVi: card.definitionVi,
        definitionEn: card.definitionEn ?? undefined,
        exampleSentence: card.exampleSentence ?? undefined,
        audioUrl: card.audioUrl ?? undefined,
      },
      {
        onSuccess: () => {
          setSavedIds((prev) => new Set(prev).add(card.id))
        },
      },
    )
  }

  const toggleExpand = (cardId: string) => {
    setExpandedIds((prev) => ({ ...prev, [cardId]: !prev[cardId] }))
  }

  const safeIdx = filteredAndSorted.length > 0 ? Math.min(cardIdx, filteredAndSorted.length - 1) : 0
  const activeCard = filteredAndSorted[safeIdx] ?? null

  return (
    <div className="min-h-screen bg-surface pb-28">
      {/* Minimal Top Bar */}
      <header className="sticky top-0 z-30 flex h-16 items-center gap-3 border-b bg-surface/95 px-4 backdrop-blur lg:px-8">
        <button
          type="button"
          aria-label="Đóng"
          onClick={() => navigate(backTarget)}
          className="flex size-9 items-center justify-center rounded-full border text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
        >
          <X className="size-4" />
        </button>
        <button
          type="button"
          onClick={() => navigate('/vocabulary')}
          className="flex items-center gap-2"
        >
          <LogoMark />
          <span className="text-sm font-semibold text-muted-foreground">Vocabulary</span>
        </button>
      </header>

      <div className="mx-auto max-w-4xl px-4 pt-8">
        {/* Title & Metadata */}
        <div>
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">{deck.title}</h1>
          <div className="mt-3 flex flex-wrap items-center gap-3 text-sm text-muted-foreground">
            <span className="inline-flex items-center gap-1 rounded-full bg-warning-soft px-2.5 py-0.5 text-xs font-semibold text-warning">
              ★★★
            </span>
            <span className="inline-flex items-center gap-1.5">
              <Layers className="size-4" /> {deck.cardCount} từ vựng
            </span>
            <span className="inline-flex items-center gap-1.5">
              <Users className="size-4" /> {learnerCount} HV đã học xong
            </span>
            {deck.topicTag && <Badge tone="info">{deck.topicTag}</Badge>}
          </div>
        </div>

        {/* Full-width Split "Học ngay" Button */}
        <div className="mt-6 flex w-full overflow-hidden rounded-2xl border border-primary/20 bg-primary-soft text-primary shadow-sm">
          <button
            type="button"
            disabled={deck.cardCount === 0}
            onClick={() => startStudy(dueCount > 0 ? 'DUE' : 'ALL')}
            className="flex flex-1 items-center justify-center gap-2.5 py-3.5 text-base font-semibold transition-colors hover:bg-primary/10 disabled:opacity-50"
          >
            <Brain className="size-5" />
            <span>Học ngay</span>
          </button>
          <DropdownMenu>
            <DropdownMenuTrigger asChild>
              <button
                type="button"
                aria-label="Chọn chế độ học"
                disabled={deck.cardCount === 0}
                className="flex items-center justify-center border-l border-primary/20 px-4 py-3.5 transition-colors hover:bg-primary/10 disabled:opacity-50"
              >
                <ChevronDown className="size-4" />
              </button>
            </DropdownMenuTrigger>
            <DropdownMenuContent align="end">
              <DropdownMenuItem onSelect={() => startStudy('DUE')}>
                Ôn thẻ cần ôn ({dueCount})
              </DropdownMenuItem>
              <DropdownMenuItem onSelect={() => startStudy('UNLEARNED')}>
                Học từ mới ({newCount})
              </DropdownMenuItem>
              <DropdownMenuItem onSelect={() => startStudy('WRONG')}>
                Ôn từ hay sai ({wrongCount})
              </DropdownMenuItem>
              <DropdownMenuItem onSelect={() => startStudy('ALL')}>
                Học tất cả ({deck.cardCount})
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>
        </div>

        {/* 4 Status Filter Pills */}
        <div className="mt-4 grid grid-cols-2 gap-2.5 sm:grid-cols-4">
          <button
            type="button"
            onClick={() => toggleFilter('LEARNED')}
            className={cn(
              'flex items-center justify-between gap-2 rounded-xl border px-3.5 py-2.5 text-xs font-semibold transition-all',
              learnedCount > 0
                ? 'border-success/30 bg-success-soft text-success'
                : 'border-border bg-muted/60 text-muted-foreground',
              statusFilter === 'LEARNED' && 'ring-2 ring-success',
            )}
          >
            <span>{learnedCount} từ đã học</span>
            <CheckCircle2 className="size-4 shrink-0" />
          </button>

          <button
            type="button"
            onClick={() => toggleFilter('NEW')}
            className={cn(
              'flex items-center justify-between gap-2 rounded-xl border px-3.5 py-2.5 text-xs font-semibold transition-all',
              newCount > 0
                ? 'border-info/30 bg-info-soft text-info'
                : 'border-border bg-muted/60 text-muted-foreground',
              statusFilter === 'NEW' && 'ring-2 ring-info',
            )}
          >
            <span>{newCount > 0 ? `${newCount} từ mới` : 'Không còn từ mới'}</span>
            {newCount > 0 ? <Sparkles className="size-4 shrink-0" /> : <ThumbsUp className="size-4 shrink-0" />}
          </button>

          <button
            type="button"
            onClick={() => toggleFilter('DUE')}
            className={cn(
              'flex items-center justify-between gap-2 rounded-xl border px-3.5 py-2.5 text-xs font-semibold transition-all',
              dueCount > 0
                ? 'border-warning/30 bg-warning-soft text-warning'
                : 'border-border bg-muted/60 text-muted-foreground',
              statusFilter === 'DUE' && 'ring-2 ring-warning',
            )}
          >
            <span>{dueCount > 0 ? `${dueCount} từ cần ôn` : 'Không có từ cần ôn'}</span>
            {dueCount > 0 ? <Clock className="size-4 shrink-0" /> : <ThumbsUp className="size-4 shrink-0" />}
          </button>

          <button
            type="button"
            onClick={() => toggleFilter('WRONG')}
            className={cn(
              'flex items-center justify-between gap-2 rounded-xl border px-3.5 py-2.5 text-xs font-semibold transition-all',
              wrongCount > 0
                ? 'border-danger/30 bg-danger-soft text-danger'
                : 'border-border bg-muted/60 text-muted-foreground',
              statusFilter === 'WRONG' && 'ring-2 ring-danger',
            )}
          >
            <span>{wrongCount > 0 ? `${wrongCount} từ hay sai` : 'Không có từ sai'}</span>
            {wrongCount > 0 ? <RotateCcw className="size-4 shrink-0" /> : <ThumbsUp className="size-4 shrink-0" />}
          </button>
        </div>

        {/* Segmented Tabs + Guide */}
        <div className="mt-7 flex flex-wrap items-center justify-between gap-3">
          <div className="inline-flex rounded-xl bg-muted p-1">
            <button
              type="button"
              onClick={() => setViewTab('LIST')}
              className={cn(
                'inline-flex items-center gap-1.5 rounded-lg px-3.5 py-1.5 text-xs font-semibold uppercase tracking-wide transition-colors',
                viewTab === 'LIST'
                  ? 'bg-surface text-foreground shadow-sm'
                  : 'text-muted-foreground hover:text-foreground',
              )}
            >
              <BookOpen className="size-3.5" /> Tổng quan & Từ vựng
            </button>
            <button
              type="button"
              onClick={() => {
                setCardIdx(0)
                setFlipped(false)
                setViewTab('FLASHCARD')
              }}
              className={cn(
                'inline-flex items-center gap-1.5 rounded-lg px-3.5 py-1.5 text-xs font-semibold uppercase tracking-wide transition-colors',
                viewTab === 'FLASHCARD'
                  ? 'bg-surface text-foreground shadow-sm'
                  : 'text-muted-foreground hover:text-foreground',
              )}
            >
              <Layers className="size-3.5" /> Flashcard
            </button>
          </div>

          <button
            type="button"
            onClick={() => setGuideOpen(true)}
            className="inline-flex items-center gap-1.5 text-sm font-medium text-muted-foreground hover:text-foreground"
          >
            <span>Hướng dẫn học vocab</span>
            <HelpCircle className="size-4" />
          </button>
        </div>

        {viewTab === 'LIST' ? (
          <div className="mt-6 space-y-8">
            {/* Topic Overview Card */}
            <div className="rounded-2xl border bg-muted/25 p-5 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <p className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">
                    {deck.courseTitle
                      ? `${deck.courseTitle}${deck.lessonTitle ? ` · ${deck.lessonTitle}` : ''}`
                      : 'Bộ thẻ từ vựng cá nhân'}
                  </p>
                  <h2 className="mt-0.5 text-lg font-bold">
                    {deck.topicTag ? `Topic: ${deck.topicTag}` : deck.title}
                  </h2>
                </div>
                {deck.completed ? (
                  <Badge tone="success">
                    <CheckCircle2 /> Đã hoàn thành (≥ 80%)
                  </Badge>
                ) : (
                  <Badge tone="info">
                    Tiến độ: {percent(learnedCount, deck.cardCount)}% (Cần ≥ 80%)
                  </Badge>
                )}
              </div>
              {deck.description && (
                <p className="text-sm text-muted-foreground">{deck.description}</p>
              )}
              <ProgressBar
                value={percent(learnedCount, deck.cardCount)}
                tone={deck.completed ? 'success' : 'primary'}
              />
            </div>

            {/* Word List Header */}
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-2">
                <h2 className="text-xl font-bold">
                  Danh sách từ ({filteredAndSorted.length})
                </h2>
                {statusFilter !== 'ALL' && (
                  <Button size="sm" variant="ghost" onClick={() => setStatusFilter('ALL')}>
                    Xóa lọc
                  </Button>
                )}
              </div>

              <div className="flex flex-wrap items-center gap-2">
                <Button
                  size="sm"
                  variant="outline"
                  disabled={filteredAndSorted.length === 0}
                  onClick={() => {
                    setCardIdx(0)
                    setFlipped(false)
                    setLargeModalOpen(true)
                  }}
                >
                  <Layers /> Xem thẻ lớn
                </Button>
                <Select
                  aria-label="Sắp xếp danh sách từ"
                  value={sortOrder}
                  onChange={(e) => setSortOrder(e.target.value as SortOrder)}
                  className="h-9 w-48"
                >
                  <option value="DEFAULT">Thứ tự mặc định</option>
                  <option value="AZ">A → Z</option>
                  <option value="DUE_FIRST">Cần ôn trước</option>
                  <option value="STARRED">Đã đánh dấu sao</option>
                </Select>
              </div>
            </div>

            {/* Word Cards */}
            {filteredAndSorted.length === 0 ? (
              <EmptyState
                icon={Layers}
                title="Không có từ vựng nào khớp bộ lọc"
                action={
                  statusFilter !== 'ALL' && (
                    <Button variant="outline" onClick={() => setStatusFilter('ALL')}>
                      Hiển thị tất cả ({cards.length} từ)
                    </Button>
                  )
                }
              />
            ) : (
              <div className="space-y-3">
                {filteredAndSorted.map((card) => {
                  const expanded = !!expandedIds[card.id]
                  const mastery = MASTERY_BADGE[card.masteryStatus]
                  const MasteryIcon = mastery.icon
                  const starred = stars.has(card.id)
                  const saved = savedIds.has(card.id)
                  const defVisible = !hideDefinitions || !!peekIds[card.id]

                  return (
                    <div
                      key={card.id}
                      className="card flex flex-col gap-4 p-5 transition-shadow hover:shadow-sm sm:flex-row sm:items-stretch"
                    >
                      {/* Left Column: Word, Speaker, IPA, POS, Mastery */}
                      <div className="flex flex-col justify-between gap-3 sm:w-64 sm:shrink-0 sm:border-r sm:pr-5">
                        <div>
                          <div className="flex items-start justify-between gap-2">
                            <h3 className="text-base font-bold leading-snug">{card.term}</h3>
                            <button
                              type="button"
                              aria-label={`Phát âm ${card.term}`}
                              onClick={() => speakText(card.term, card.audioUrl)}
                              className="shrink-0 rounded-lg p-1 text-muted-foreground hover:bg-muted hover:text-info"
                            >
                              <Volume2 className="size-4" />
                            </button>
                          </div>
                          {card.phonetic && (
                            <p className="mt-1 text-xs text-muted-foreground">{card.phonetic}</p>
                          )}
                        </div>

                        <div className="flex items-center justify-between gap-2">
                          <div className="flex flex-wrap items-center gap-1.5">
                            {card.partOfSpeech && (
                              <span className="rounded-lg bg-muted px-2.5 py-0.5 text-xs font-medium text-foreground/80">
                                {card.partOfSpeech}
                              </span>
                            )}
                          </div>
                          <span
                            title={mastery.label}
                            aria-label={mastery.label}
                            className={cn(
                              'inline-flex size-7 items-center justify-center rounded-full',
                              mastery.bg,
                            )}
                          >
                            <MasteryIcon className="size-3.5" />
                          </span>
                        </div>
                      </div>

                      {/* Right Column: Definition + Expandable Context */}
                      <div className="min-w-0 flex-1 space-y-2.5">
                        {!defVisible ? (
                          <div className="flex items-center justify-between gap-2 rounded-xl bg-muted/40 px-3.5 py-3 text-xs text-muted-foreground">
                            <span>Định nghĩa đang ẩn</span>
                            <button
                              type="button"
                              onClick={() =>
                                setPeekIds((prev) => ({ ...prev, [card.id]: true }))
                              }
                              className="font-semibold text-primary hover:underline"
                            >
                              Hiện từ này
                            </button>
                          </div>
                        ) : compactMode && !expanded ? (
                          <div className="flex items-center justify-between gap-2 text-sm">
                            <p className="truncate font-medium">{card.definitionVi}</p>
                            <button
                              type="button"
                              onClick={() => toggleExpand(card.id)}
                              className="inline-flex shrink-0 items-center gap-1 text-xs font-medium text-muted-foreground hover:text-foreground"
                            >
                              Xem thêm <ChevronDown className="size-3.5" />
                            </button>
                          </div>
                        ) : (
                          <>
                            {expanded && (
                              <p className="text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
                                Definition
                              </p>
                            )}
                            <div className="space-y-1.5 text-sm">
                              <div className="flex items-start gap-2">
                                <span className="mt-0.5 inline-flex shrink-0 rounded border px-1.5 py-0.2 text-[10px] font-semibold text-muted-foreground">
                                  VI
                                </span>
                                <span className="font-medium text-foreground">
                                  {card.definitionVi}
                                </span>
                              </div>
                              {card.definitionEn && (
                                <div className="flex items-start gap-2">
                                  <span className="mt-0.5 inline-flex shrink-0 rounded border px-1.5 py-0.2 text-[10px] font-semibold text-muted-foreground">
                                    EN
                                  </span>
                                  <span className="text-muted-foreground">
                                    {card.definitionEn}
                                  </span>
                                </div>
                              )}
                            </div>

                            {expanded && (
                              <div className="space-y-3 pt-2">
                                {card.exampleSentence && (
                                  <div className="space-y-1">
                                    <p className="text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
                                      Word in context
                                    </p>
                                    <div className="flex items-start gap-2 text-sm">
                                      <button
                                        type="button"
                                        aria-label="Phát âm câu ví dụ"
                                        onClick={() => speakText(card.exampleSentence!)}
                                        className="mt-0.5 shrink-0 rounded p-0.5 text-muted-foreground hover:bg-muted hover:text-info"
                                      >
                                        <Volume2 className="size-4" />
                                      </button>
                                      <p className="text-foreground/90">{card.exampleSentence}</p>
                                    </div>
                                  </div>
                                )}

                                {card.collocations.length > 0 && (
                                  <div className="flex flex-wrap items-center gap-1.5 text-xs">
                                    <span className="font-semibold text-muted-foreground">
                                      Collocations:
                                    </span>
                                    {card.collocations.map((col) => (
                                      <Badge key={col} tone="info">
                                        {col}
                                      </Badge>
                                    ))}
                                  </div>
                                )}

                                {card.synonyms.length > 0 && (
                                  <div className="flex flex-wrap items-center gap-1.5 text-xs">
                                    <span className="font-semibold text-muted-foreground">
                                      Synonyms:
                                    </span>
                                    {card.synonyms.map((syn) => (
                                      <Badge key={syn} tone="neutral">
                                        {syn}
                                      </Badge>
                                    ))}
                                  </div>
                                )}
                              </div>
                            )}

                            {(card.exampleSentence ||
                              card.collocations.length > 0 ||
                              card.synonyms.length > 0) && (
                              <button
                                type="button"
                                onClick={() => toggleExpand(card.id)}
                                className="inline-flex items-center gap-1 text-xs font-medium text-muted-foreground hover:text-foreground"
                              >
                                {expanded ? (
                                  <>
                                    Thu gọn <ChevronUp className="size-3.5" />
                                  </>
                                ) : (
                                  <>
                                    Xem thêm <ChevronDown className="size-3.5" />
                                  </>
                                )}
                              </button>
                            )}
                          </>
                        )}
                      </div>

                      {/* Far-right Actions: Star & Save to Personal */}
                      <div className="flex items-center justify-end gap-1.5 sm:flex-col sm:justify-start">
                        <button
                          type="button"
                          aria-label={starred ? 'Bỏ đánh dấu sao' : 'Đánh dấu sao'}
                          onClick={() => toggleStar(card.id)}
                          className={cn(
                            'rounded-lg p-1.5 transition-colors hover:bg-muted',
                            starred ? 'text-warning' : 'text-muted-foreground',
                          )}
                        >
                          <Star className={cn('size-4', starred && 'fill-current')} />
                        </button>
                        {deck.deckType === 'COURSE' && (
                          <button
                            type="button"
                            aria-label="Lưu vào từ vựng cá nhân"
                            onClick={() => handleBookmark(card)}
                            className={cn(
                              'rounded-lg p-1.5 transition-colors hover:bg-muted',
                              saved ? 'text-success' : 'text-muted-foreground',
                            )}
                          >
                            {saved ? (
                              <BookmarkCheck className="size-4" />
                            ) : (
                              <BookmarkPlus className="size-4" />
                            )}
                          </button>
                        )}
                      </div>
                    </div>
                  )
                })}
              </div>
            )}
          </div>
        ) : (
          /* Inline Large Flashcard Viewer Tab */
          <div className="mt-6 space-y-5">
            {!activeCard ? (
              <EmptyState title="Không có thẻ nào để hiển thị." />
            ) : (
              <>
                <div className="flex items-center justify-between text-sm text-muted-foreground">
                  <span>
                    Thẻ {safeIdx + 1} / {filteredAndSorted.length}
                  </span>
                  <div className="flex items-center gap-2">
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => {
                        setFlipped(false)
                        setCardIdx((i) =>
                          i - 1 >= 0 ? i - 1 : Math.max(0, filteredAndSorted.length - 1),
                        )
                      }}
                    >
                      <ChevronLeft /> Trước
                    </Button>
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => {
                        setFlipped(false)
                        setCardIdx((i) => (i + 1 < filteredAndSorted.length ? i + 1 : 0))
                      }}
                    >
                      Sau <ChevronRight />
                    </Button>
                  </div>
                </div>

                <FlipFlashcard
                  flipped={flipped}
                  onToggle={() => setFlipped((f) => !f)}
                  className="min-h-[320px]"
                  front={
                    <>
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2">
                          {activeCard.partOfSpeech && (
                            <Badge tone="neutral">{activeCard.partOfSpeech}</Badge>
                          )}
                        </div>
                        <button
                          type="button"
                          aria-label="Phát âm"
                          onClick={(e) => {
                            e.stopPropagation()
                            speakText(activeCard.term, activeCard.audioUrl)
                          }}
                          className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-sm text-info hover:bg-muted"
                        >
                          <Volume2 className="size-4" /> Phát âm
                        </button>
                      </div>

                      <div className="my-auto py-8 text-center">
                        <p className="text-3xl font-bold">{activeCard.term}</p>
                        {activeCard.phonetic && (
                          <p className="mt-2 text-lg text-muted-foreground">
                            {activeCard.phonetic}
                          </p>
                        )}
                        <p className="mt-6 text-xs text-muted-foreground">Nhấn để lật thẻ</p>
                      </div>

                      <div className="text-center text-xs text-muted-foreground">Mặt trước</div>
                    </>
                  }
                  back={
                    <>
                      <div className="flex items-center justify-between">
                        <div className="flex items-center gap-2">
                          {activeCard.partOfSpeech && (
                            <Badge tone="neutral">{activeCard.partOfSpeech}</Badge>
                          )}
                        </div>
                        <button
                          type="button"
                          aria-label="Phát âm"
                          onClick={(e) => {
                            e.stopPropagation()
                            speakText(activeCard.term, activeCard.audioUrl)
                          }}
                          className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-sm text-info hover:bg-muted"
                        >
                          <Volume2 className="size-4" /> Phát âm
                        </button>
                      </div>

                      <div className="my-auto space-y-3 py-4">
                        <p className="text-2xl font-bold">{activeCard.term}</p>
                        <p className="text-lg font-semibold text-primary">
                          {activeCard.definitionVi}
                        </p>
                        {activeCard.definitionEn && (
                          <p className="text-sm text-muted-foreground">
                            {activeCard.definitionEn}
                          </p>
                        )}
                        {activeCard.exampleSentence && (
                          <p className="rounded-xl bg-muted/50 p-3 text-sm italic">
                            “{activeCard.exampleSentence}”
                          </p>
                        )}
                      </div>

                      <div className="text-center text-xs text-muted-foreground">
                        Nhấn vào thẻ để lật lại mặt trước
                      </div>
                    </>
                  }
                />
              </>
            )}
          </div>
        )}
      </div>

      {/* Floating Bottom Toolbar */}
      <div className="fixed bottom-4 left-1/2 z-30 flex -translate-x-1/2 flex-wrap items-center justify-center gap-2 px-3">
        <button
          type="button"
          onClick={() => {
            setHideDefinitions((v) => !v)
            setPeekIds({})
          }}
          className="inline-flex items-center gap-2 rounded-2xl border bg-surface px-4 py-2.5 text-xs font-semibold shadow-lg transition-colors hover:bg-muted sm:text-sm"
        >
          {hideDefinitions ? <Eye className="size-4" /> : <EyeOff className="size-4" />}
          <span>{hideDefinitions ? 'Hiện định nghĩa' : 'Ẩn định nghĩa'}</span>
        </button>

        <button
          type="button"
          onClick={() => setCompactMode((v) => !v)}
          className="inline-flex items-center gap-2 rounded-2xl border bg-surface px-4 py-2.5 text-xs font-semibold shadow-lg transition-colors hover:bg-muted sm:text-sm"
        >
          {compactMode ? <Maximize2 className="size-4" /> : <Minimize2 className="size-4" />}
          <span>{compactMode ? 'Mở rộng danh sách' : 'Tối giản danh sách'}</span>
        </button>

        <div className="inline-flex overflow-hidden rounded-2xl border border-primary/20 bg-primary-soft text-primary shadow-lg">
          <button
            type="button"
            disabled={deck.cardCount === 0}
            onClick={() => startStudy(dueCount > 0 ? 'DUE' : 'ALL')}
            className="inline-flex items-center gap-2 px-4 py-2.5 text-xs font-semibold hover:bg-primary/10 disabled:opacity-50 sm:text-sm"
          >
            <Brain className="size-4" />
            <span>Học từ vựng</span>
          </button>
          <DropdownMenu>
            <DropdownMenuTrigger asChild>
              <button
                type="button"
                aria-label="Chọn chế độ học từ thanh dưới"
                disabled={deck.cardCount === 0}
                className="border-l border-primary/20 px-2.5 py-2.5 hover:bg-primary/10 disabled:opacity-50"
              >
                <ChevronDown className="size-4" />
              </button>
            </DropdownMenuTrigger>
            <DropdownMenuContent align="end">
              <DropdownMenuItem onSelect={() => startStudy('DUE')}>
                Ôn thẻ cần ôn ({dueCount})
              </DropdownMenuItem>
              <DropdownMenuItem onSelect={() => startStudy('UNLEARNED')}>
                Học từ mới ({newCount})
              </DropdownMenuItem>
              <DropdownMenuItem onSelect={() => startStudy('WRONG')}>
                Ôn từ hay sai ({wrongCount})
              </DropdownMenuItem>
              <DropdownMenuItem onSelect={() => startStudy('ALL')}>
                Học tất cả ({deck.cardCount})
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>
        </div>
      </div>

      {/* Scroll to top */}
      <button
        type="button"
        aria-label="Lên đầu trang"
        onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}
        className="fixed bottom-4 right-4 z-30 hidden size-10 items-center justify-center rounded-full border bg-surface text-muted-foreground shadow-md hover:bg-muted hover:text-foreground sm:flex"
      >
        <ArrowUp className="size-4" />
      </button>

      {/* Guide Dialog */}
      <Dialog open={guideOpen} onOpenChange={setGuideOpen}>
        <DialogContent title="Hướng dẫn học Vocabulary & SM-2">
          <ul className="space-y-2.5 text-sm text-foreground/85">
            <li>
              <strong>1. Xem danh sách theo ngữ cảnh:</strong> Bấm <em>Xem thêm</em> ở từng từ để xem định nghĩa Anh–Việt, câu ví dụ kèm phát âm, collocations và synonyms.
            </li>
            <li>
              <strong>2. Ẩn định nghĩa để tự kiểm tra:</strong> Dùng nút <em>Ẩn định nghĩa</em> ở thanh dưới để tự nhớ nghĩa trước khi lật xem.
            </li>
            <li>
              <strong>3. Ôn tập lặp lại ngắt quãng (SM-2):</strong> Bấm <em>Học ngay</em> và chọn <em>Tiếp theo</em> hoặc <em>Ôn lại sau</em> sau khi tự kiểm tra. Hệ thống tự lên lịch nhắc ôn đúng thời điểm.
            </li>
            <li>
              <strong>4. Hoàn thành bộ từ vựng:</strong> Khi ôn và ghi nhớ từ <strong>80% số từ trở lên</strong>, bộ từ vựng được tính hoàn thành vào tiến độ khóa học.
            </li>
          </ul>
        </DialogContent>
      </Dialog>

      {/* Large 2-Panel Flashcard Modal */}
      {largeModalOpen && activeCard && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Xem thẻ lớn"
          onClick={() => setLargeModalOpen(false)}
          className="fixed inset-0 z-40 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="flex max-h-[90vh] w-full max-w-5xl flex-col overflow-hidden rounded-3xl border bg-surface shadow-2xl md:h-[580px] md:flex-row"
          >
            {/* Left Info Panel */}
            <div className="flex w-full flex-col border-b bg-surface p-6 md:w-[44%] md:border-b-0 md:border-r">
              <div className="flex-1 space-y-4 overflow-y-auto pr-1">
                <div className="flex items-start justify-between gap-3">
                  <h3 className="text-2xl font-bold leading-snug text-foreground">
                    {activeCard.term}
                  </h3>
                  <button
                    type="button"
                    aria-label="Phát âm từ vựng"
                    onClick={() => speakText(activeCard.term, activeCard.audioUrl)}
                    className="flex size-8 shrink-0 items-center justify-center rounded-full text-info transition-colors hover:bg-muted"
                  >
                    <Volume2 className="size-4" />
                  </button>
                </div>

                {activeCard.phonetic && (
                  <p className="-mt-2 text-sm text-muted-foreground">{activeCard.phonetic}</p>
                )}

                {activeCard.partOfSpeech && (
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge tone="neutral">{activeCard.partOfSpeech}</Badge>
                  </div>
                )}

                <div className="space-y-2.5 pt-2">
                  <p className="text-xs font-bold uppercase tracking-wide text-foreground/80">
                    Definition
                  </p>
                  <div className="flex items-start gap-2.5">
                    <span className="mt-0.5 inline-flex shrink-0 items-center rounded border bg-muted/60 px-1.5 py-0.5 text-[10px] font-bold text-muted-foreground">
                      VI
                    </span>
                    <p className="text-sm leading-relaxed text-foreground">
                      {activeCard.definitionVi}
                    </p>
                  </div>
                  {activeCard.definitionEn && (
                    <div className="flex items-start gap-2.5">
                      <span className="mt-0.5 inline-flex shrink-0 items-center rounded border bg-muted/60 px-1.5 py-0.5 text-[10px] font-bold text-muted-foreground">
                        EN
                      </span>
                      <p className="text-sm leading-relaxed text-muted-foreground">
                        {activeCard.definitionEn}
                      </p>
                    </div>
                  )}
                </div>

                {(activeCard.exampleSentence ||
                  activeCard.collocations.length > 0 ||
                  activeCard.synonyms.length > 0) && (
                  <div className="space-y-2.5 pt-2">
                    <p className="text-xs font-bold uppercase tracking-wide text-foreground/80">
                      Word in context
                    </p>
                    {activeCard.exampleSentence && (
                      <div className="flex items-start gap-2 text-sm text-foreground/90">
                        <button
                          type="button"
                          aria-label="Phát âm câu ví dụ"
                          onClick={() => speakText(activeCard.exampleSentence!)}
                          className="mt-0.5 shrink-0 text-info hover:opacity-80"
                        >
                          <Volume2 className="size-4" />
                        </button>
                        <p className="leading-relaxed">{activeCard.exampleSentence}</p>
                      </div>
                    )}
                    {activeCard.collocations.length > 0 && (
                      <div className="flex flex-wrap items-center gap-1.5 pt-1 text-xs">
                        <span className="font-semibold text-muted-foreground">Collocations:</span>
                        {activeCard.collocations.map((col) => (
                          <Badge key={col} tone="info">
                            {col}
                          </Badge>
                        ))}
                      </div>
                    )}
                    {activeCard.synonyms.length > 0 && (
                      <div className="flex flex-wrap items-center gap-1.5 text-xs">
                        <span className="font-semibold text-muted-foreground">Synonyms:</span>
                        {activeCard.synonyms.map((syn) => (
                          <Badge key={syn} tone="neutral">
                            {syn}
                          </Badge>
                        ))}
                      </div>
                    )}
                  </div>
                )}
              </div>

              {/* Pinned Bottom Navigation */}
              <div className="mt-4 flex items-center justify-between border-t pt-4">
                <button
                  type="button"
                  aria-label="Thẻ trước (lớn)"
                  disabled={filteredAndSorted.length <= 1}
                  onClick={() => {
                    setFlipped(false)
                    setCardIdx((i) => (i > 0 ? i - 1 : filteredAndSorted.length - 1))
                  }}
                  className="flex size-9 items-center justify-center rounded-xl border bg-surface text-foreground transition-colors hover:bg-muted disabled:opacity-40"
                >
                  <ArrowLeft className="size-4" />
                </button>

                <div className="flex items-center gap-2.5 text-sm font-semibold text-foreground">
                  <span>
                    {safeIdx + 1} / {filteredAndSorted.length}
                  </span>
                  <button
                    type="button"
                    aria-label="Lật thẻ"
                    onClick={() => setFlipped((f) => !f)}
                    className="flex size-8 items-center justify-center rounded-lg text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
                  >
                    <Layers className="size-4" />
                  </button>
                </div>

                <button
                  type="button"
                  aria-label="Thẻ sau (lớn)"
                  disabled={filteredAndSorted.length <= 1}
                  onClick={() => {
                    setFlipped(false)
                    setCardIdx((i) => (i + 1 < filteredAndSorted.length ? i + 1 : 0))
                  }}
                  className="flex size-9 items-center justify-center rounded-xl border bg-surface text-foreground transition-colors hover:bg-muted disabled:opacity-40"
                >
                  <ArrowRight className="size-4" />
                </button>
              </div>
            </div>

            {/* Right Interactive Flip Card Panel */}
            <div className="flex flex-1 flex-col bg-muted/15 p-5 sm:p-6">
              <div className="mb-3 flex items-center justify-end gap-1.5">
                <DropdownMenu>
                  <DropdownMenuTrigger asChild>
                    <button
                      type="button"
                      aria-label="Tùy chọn thẻ"
                      className="flex size-8 items-center justify-center rounded-lg text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
                    >
                      <MoreHorizontal className="size-4" />
                    </button>
                  </DropdownMenuTrigger>
                  <DropdownMenuContent align="end" className="z-[60]">
                    <DropdownMenuItem onSelect={() => toggleStar(activeCard.id)}>
                      <Star
                        className={cn(
                          stars.has(activeCard.id) && 'fill-warning text-warning',
                        )}
                      />
                      {stars.has(activeCard.id) ? 'Bỏ đánh dấu sao' : 'Đánh dấu sao'}
                    </DropdownMenuItem>
                    {deck.deckType === 'COURSE' && (
                      <DropdownMenuItem
                        disabled={savedIds.has(activeCard.id) || quickSave.isPending}
                        onSelect={() => handleBookmark(activeCard)}
                      >
                        {savedIds.has(activeCard.id) ? <BookmarkCheck /> : <BookmarkPlus />}
                        {savedIds.has(activeCard.id)
                          ? 'Đã lưu vào từ của tôi'
                          : 'Lưu vào bộ từ cá nhân'}
                      </DropdownMenuItem>
                    )}
                  </DropdownMenuContent>
                </DropdownMenu>

                <button
                  type="button"
                  aria-label="Đóng xem thẻ lớn"
                  onClick={() => setLargeModalOpen(false)}
                  className="flex size-8 items-center justify-center rounded-lg text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
                >
                  <X className="size-4" />
                </button>
              </div>

              <div className="flex flex-1 items-center justify-center">
                <FlipFlashcard
                  flipped={flipped}
                  onToggle={() => setFlipped((f) => !f)}
                  className="h-full min-h-[280px] w-full max-w-md"
                  front={
                    <div className="my-auto flex flex-col items-center justify-center gap-3 py-6 text-center">
                      {activeCard.partOfSpeech && (
                        <div className="flex flex-wrap items-center justify-center gap-2">
                          <Badge tone="neutral">{activeCard.partOfSpeech}</Badge>
                        </div>
                      )}
                      <p className="text-3xl font-bold text-foreground">{activeCard.term}</p>
                      {activeCard.phonetic && (
                        <p className="text-base text-muted-foreground">{activeCard.phonetic}</p>
                      )}
                      <p className="pt-2 text-xs text-muted-foreground">Nhấn để lật thẻ</p>
                    </div>
                  }
                  back={
                    <div className="my-auto flex flex-col justify-center space-y-3 py-4 text-center">
                      <p className="text-2xl font-bold text-foreground">{activeCard.term}</p>
                      <p className="text-lg font-semibold text-primary">
                        {activeCard.definitionVi}
                      </p>
                      {activeCard.definitionEn && (
                        <p className="text-sm text-muted-foreground">{activeCard.definitionEn}</p>
                      )}
                      {activeCard.exampleSentence && (
                        <p className="rounded-xl bg-muted/50 p-3 text-sm italic">
                          “{activeCard.exampleSentence}”
                        </p>
                      )}
                      <p className="pt-2 text-xs text-muted-foreground">Nhấn để lật lại</p>
                    </div>
                  }
                />
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
