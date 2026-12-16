import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  BookOpen,
  CheckCircle2,
  Clock,
  Layers,
  Play,
  Plus,
  Search,
  Sparkles,
  Trash2,
} from 'lucide-react'
import { PageTitle } from '@/components/PageHeading'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent } from '@/components/ui/dialog'
import { Field, Input, Textarea } from '@/components/ui/input'
import { EmptyState, ErrorState, Skeleton } from '@/components/ui/states'
import { errorMessage } from '@/lib/api'
import {
  useAddPersonalCard,
  useCreatePersonalDeck,
  useDeletePersonalDeck,
  useFlashcardHub,
} from '@/lib/queries'
import type { FlashcardDeckSummary } from '@/lib/types'
import { cn } from '@/lib/utils'
import { FlashcardDeckCard } from './FlashcardDeckCard'

const OTHER_TOPIC = 'Chủ đề khác'

function groupByTopic(decks: FlashcardDeckSummary[]) {
  const map = new Map<string, FlashcardDeckSummary[]>()
  for (const d of decks) {
    const key = d.topicTag?.trim() || OTHER_TOPIC
    const arr = map.get(key) ?? []
    arr.push(d)
    map.set(key, arr)
  }
  return Array.from(map.entries())
}

export function FlashcardsHubPage() {
  const { data, isLoading, error, refetch } = useFlashcardHub()
  const createDeck = useCreatePersonalDeck()
  const deleteDeck = useDeletePersonalDeck()
  const addCard = useAddPersonalCard()

  const [tab, setTab] = useState<'course' | 'personal'>('course')
  const [search, setSearch] = useState('')
  const [selectedTopic, setSelectedTopic] = useState<string>('ALL')
  const [createOpen, setCreateOpen] = useState(false)
  const [deckTitle, setDeckTitle] = useState('')
  const [deckDesc, setDeckDesc] = useState('')
  const [deckTopic, setDeckTopic] = useState('')

  const [addCardDeckId, setAddCardDeckId] = useState<string | null>(null)
  const [term, setTerm] = useState('')
  const [phonetic, setPhonetic] = useState('')
  const [partOfSpeech, setPartOfSpeech] = useState('')
  const [definitionVi, setDefinitionVi] = useState('')
  const [exampleSentence, setExampleSentence] = useState('')

  const rawDecks = tab === 'course' ? (data?.courseDecks ?? []) : (data?.personalDecks ?? [])

  const topics = useMemo(() => {
    const set = new Set<string>()
    for (const d of rawDecks) {
      set.add(d.topicTag?.trim() || OTHER_TOPIC)
    }
    return Array.from(set)
  }, [rawDecks])

  const filteredDecks = useMemo(() => {
    const q = search.trim().toLowerCase()
    return rawDecks.filter((d) => {
      const topic = d.topicTag?.trim() || OTHER_TOPIC
      if (selectedTopic !== 'ALL' && topic !== selectedTopic) return false
      if (!q) return true
      return (
        d.title.toLowerCase().includes(q) ||
        topic.toLowerCase().includes(q) ||
        (d.courseTitle ?? '').toLowerCase().includes(q) ||
        (d.lessonTitle ?? '').toLowerCase().includes(q)
      )
    })
  }, [rawDecks, search, selectedTopic])

  const groupedDecks = useMemo(() => groupByTopic(filteredDecks), [filteredDecks])

  if (isLoading) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-32" />
        <div className="grid gap-4 sm:grid-cols-4">
          <Skeleton className="h-24" />
          <Skeleton className="h-24" />
          <Skeleton className="h-24" />
          <Skeleton className="h-24" />
        </div>
        <div className="grid gap-4 md:grid-cols-2">
          <Skeleton className="h-40" />
          <Skeleton className="h-40" />
        </div>
      </div>
    )
  }

  if (error || !data) {
    return <ErrorState message={errorMessage(error)} onRetry={() => refetch()} />
  }

  const handleCreateDeck = (e: React.FormEvent) => {
    e.preventDefault()
    if (!deckTitle.trim()) return
    createDeck.mutate(
      {
        title: deckTitle.trim(),
        description: deckDesc.trim() || undefined,
        topicTag: deckTopic.trim() || undefined,
      },
      {
        onSuccess: () => {
          setCreateOpen(false)
          setDeckTitle('')
          setDeckDesc('')
          setDeckTopic('')
          setTab('personal')
          setSelectedTopic('ALL')
        },
      },
    )
  }

  const handleAddCard = (e: React.FormEvent) => {
    e.preventDefault()
    if (!addCardDeckId || !term.trim() || !definitionVi.trim()) return
    addCard.mutate(
      {
        deckId: addCardDeckId,
        body: {
          term: term.trim(),
          phonetic: phonetic.trim() || undefined,
          partOfSpeech: partOfSpeech.trim() || undefined,
          definitionVi: definitionVi.trim(),
          exampleSentence: exampleSentence.trim() || undefined,
        },
      },
      {
        onSuccess: () => {
          setAddCardDeckId(null)
          setTerm('')
          setPhonetic('')
          setPartOfSpeech('')
          setDefinitionVi('')
          setExampleSentence('')
        },
      },
    )
  }

  return (
    <div className="space-y-8">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <PageTitle
          title="Vocabulary theo chủ đề"
          subtitle="Chọn chủ đề từ vựng để xem danh sách từ theo ngữ cảnh, luyện Flashcards SM-2 và đồng bộ tiến độ khóa học."
        />
        <div className="flex flex-wrap gap-2">
          <Button variant="outline" onClick={() => setCreateOpen(true)}>
            <Plus /> Tạo bộ từ cá nhân
          </Button>
          {data.totalDueCards > 0 && (
            <Button asChild>
              <Link to="/flashcards/review-due">
                <Play /> Ôn {data.totalDueCards} từ đến hạn
              </Link>
            </Button>
          )}
        </div>
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="card flex items-center gap-4 p-5">
          <div className="flex size-11 shrink-0 items-center justify-center rounded-xl bg-warning-soft text-warning">
            <Clock className="size-5" />
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Từ cần ôn hôm nay</p>
            <p className="mt-0.5 text-2xl font-bold">{data.totalDueCards}</p>
          </div>
        </div>
        <div className="card flex items-center gap-4 p-5">
          <div className="flex size-11 shrink-0 items-center justify-center rounded-xl bg-info-soft text-info">
            <Layers className="size-5" />
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Từ đã nhớ</p>
            <p className="mt-0.5 text-2xl font-bold">{data.totalLearnedCards}</p>
          </div>
        </div>
        <div className="card flex items-center gap-4 p-5">
          <div className="flex size-11 shrink-0 items-center justify-center rounded-xl bg-success-soft text-success">
            <CheckCircle2 className="size-5" />
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Đã thành thạo</p>
            <p className="mt-0.5 text-2xl font-bold">{data.totalMasteredCards}</p>
          </div>
        </div>
        <div className="card flex items-center gap-4 p-5">
          <div className="flex size-11 shrink-0 items-center justify-center rounded-xl bg-primary-soft text-primary">
            <Sparkles className="size-5" />
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Lượt ôn hôm nay</p>
            <p className="mt-0.5 text-2xl font-bold">{data.reviewedToday}</p>
          </div>
        </div>
      </div>

      <div className="flex flex-col gap-4 border-b pb-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => {
              setTab('course')
              setSelectedTopic('ALL')
            }}
            className={cn(
              'rounded-xl px-4 py-2 text-sm font-medium transition-colors',
              tab === 'course'
                ? 'bg-primary-soft text-primary'
                : 'text-muted-foreground hover:bg-muted hover:text-foreground',
            )}
          >
            Chủ đề khóa học ({data.courseDecks.length})
          </button>
          <button
            type="button"
            onClick={() => {
              setTab('personal')
              setSelectedTopic('ALL')
            }}
            className={cn(
              'rounded-xl px-4 py-2 text-sm font-medium transition-colors',
              tab === 'personal'
                ? 'bg-primary-soft text-primary'
                : 'text-muted-foreground hover:bg-muted hover:text-foreground',
            )}
          >
            Bộ từ cá nhân ({data.personalDecks.length})
          </button>
        </div>

        <div className="relative w-full sm:w-72">
          <Search className="pointer-events-none absolute left-3.5 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Tìm chủ đề, khóa học..."
            aria-label="Tìm chủ đề từ vựng"
            className="h-10 pl-10"
          />
        </div>
      </div>

      {topics.length > 0 && (
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setSelectedTopic('ALL')}
            className={cn(
              'rounded-full border px-3.5 py-1.5 text-xs font-semibold transition-colors',
              selectedTopic === 'ALL'
                ? 'border-primary bg-primary text-primary-foreground'
                : 'bg-surface text-muted-foreground hover:bg-muted',
            )}
          >
            Tất cả chủ đề ({rawDecks.length})
          </button>
          {topics.map((topic) => (
            <button
              key={topic}
              type="button"
              onClick={() => setSelectedTopic(topic)}
              className={cn(
                'rounded-full border px-3.5 py-1.5 text-xs font-semibold transition-colors',
                selectedTopic === topic
                  ? 'border-primary bg-primary text-primary-foreground'
                  : 'bg-surface text-muted-foreground hover:bg-muted',
              )}
            >
              {topic}
            </button>
          ))}
        </div>
      )}

      {filteredDecks.length === 0 ? (
        <EmptyState
          icon={BookOpen}
          title={
            tab === 'course'
              ? 'Chưa có chủ đề từ vựng nào phù hợp'
              : 'Bạn chưa có bộ từ cá nhân nào'
          }
          description={
            tab === 'course'
              ? 'Hãy ghi danh vào khóa học có bộ từ vựng hoặc thử đổi từ khóa tìm kiếm.'
              : 'Tạo bộ từ cá nhân hoặc bôi đen từ vựng khi đọc bài Reading để lưu nhanh.'
          }
          action={
            tab === 'personal' && (
              <Button onClick={() => setCreateOpen(true)}>
                <Plus /> Tạo bộ từ đầu tiên
              </Button>
            )
          }
          className="bg-surface"
        />
      ) : (
        <div className="space-y-8">
          {groupedDecks.map(([topicName, decks]) => (
            <section key={topicName} className="space-y-4">
              <div className="flex items-center gap-2">
                <h2 className="border-l-4 border-primary pl-3 text-lg font-bold">{topicName}</h2>
                <Badge tone="neutral">{decks.length} bộ</Badge>
              </div>
              <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
                {decks.map((deck) => (
                  <div key={deck.id} className="flex flex-col gap-2">
                    <FlashcardDeckCard deck={deck} />
                    {tab === 'personal' && (
                      <div className="flex justify-end gap-2 px-1">
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => {
                            addCard.reset()
                            setAddCardDeckId(deck.id)
                          }}
                        >
                          <Plus /> Thêm từ
                        </Button>
                        <Button
                          size="sm"
                          variant="dangerSoft"
                          disabled={deleteDeck.isPending}
                          onClick={() => deleteDeck.mutate(deck.id)}
                        >
                          <Trash2 /> Xóa bộ
                        </Button>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            </section>
          ))}
        </div>
      )}

      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent
          title="Tạo bộ từ vựng cá nhân"
          description="Bộ từ cá nhân giúp bạn ôn tập riêng (không tính vào % hoàn thành khóa học)."
        >
          <form onSubmit={handleCreateDeck} className="space-y-4">
            <Field label="Tên bộ từ" htmlFor="personal-deck-title">
              <Input
                id="personal-deck-title"
                required
                value={deckTitle}
                onChange={(e) => setDeckTitle(e.target.value)}
                placeholder="VD: Collocations Environment"
              />
            </Field>
            <Field label="Chủ đề" htmlFor="personal-deck-topic">
              <Input
                id="personal-deck-topic"
                value={deckTopic}
                onChange={(e) => setDeckTopic(e.target.value)}
                placeholder="VD: Environment"
              />
            </Field>
            <Field label="Mô tả" htmlFor="personal-deck-desc">
              <Textarea
                id="personal-deck-desc"
                value={deckDesc}
                onChange={(e) => setDeckDesc(e.target.value)}
                placeholder="Ghi chú ngắn cho bộ từ..."
              />
            </Field>
            {createDeck.error && (
              <p className="text-xs text-danger">{errorMessage(createDeck.error)}</p>
            )}
            <div className="flex justify-end gap-2">
              <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
                Hủy
              </Button>
              <Button type="submit" loading={createDeck.isPending}>
                Tạo bộ từ
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={!!addCardDeckId} onOpenChange={(open) => !open && setAddCardDeckId(null)}>
        <DialogContent title="Thêm từ vựng mới">
          <form onSubmit={handleAddCard} className="space-y-3.5">
            <Field label="Từ / Cụm từ tiếng Anh" htmlFor="personal-card-term">
              <Input
                id="personal-card-term"
                required
                value={term}
                onChange={(e) => setTerm(e.target.value)}
                placeholder="VD: mitigate"
              />
            </Field>
            <div className="grid grid-cols-2 gap-3">
              <Field label="Phiên âm IPA" htmlFor="personal-card-phonetic">
                <Input
                  id="personal-card-phonetic"
                  value={phonetic}
                  onChange={(e) => setPhonetic(e.target.value)}
                  placeholder="/ˈmɪt.ɪ.ɡeɪt/"
                />
              </Field>
              <Field label="Loại từ" htmlFor="personal-card-pos">
                <Input
                  id="personal-card-pos"
                  value={partOfSpeech}
                  onChange={(e) => setPartOfSpeech(e.target.value)}
                  placeholder="verb"
                />
              </Field>
            </div>
            <Field label="Nghĩa tiếng Việt" htmlFor="personal-card-def-vi">
              <Input
                id="personal-card-def-vi"
                required
                value={definitionVi}
                onChange={(e) => setDefinitionVi(e.target.value)}
                placeholder="giảm nhẹ, làm dịu bớt"
              />
            </Field>
            <Field label="Câu ví dụ" htmlFor="personal-card-example">
              <Textarea
                id="personal-card-example"
                value={exampleSentence}
                onChange={(e) => setExampleSentence(e.target.value)}
                placeholder="Governments must act to mitigate climate risks."
              />
            </Field>
            {addCard.error && <p className="text-xs text-danger">{errorMessage(addCard.error)}</p>}
            <div className="flex justify-end gap-2">
              <Button type="button" variant="outline" onClick={() => setAddCardDeckId(null)}>
                Hủy
              </Button>
              <Button type="submit" loading={addCard.isPending}>
                Lưu từ vựng
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>
    </div>
  )
}
