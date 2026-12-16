import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import {
  AlertTriangle,
  ArrowLeft,
  Layers,
  Pencil,
  Plus,
  Sparkles,
  Trash2,
} from 'lucide-react'
import { PageTitle } from '@/components/PageHeading'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent } from '@/components/ui/dialog'
import { Field, Input, Textarea } from '@/components/ui/input'
import { EmptyState, ErrorState, Skeleton } from '@/components/ui/states'
import { ConfirmActionDialog } from '@/features/admin/ModerationDialogs'
import { errorMessage } from '@/lib/api'
import { CONTENT_STATUS_META } from '@/lib/moderation'
import {
  useTeacherAddFlashcards,
  useTeacherCreateFlashcardDeck,
  useTeacherDeleteFlashcard,
  useTeacherDeleteFlashcardDeck,
  useTeacherLessonFlashcards,
  useTeacherUpdateFlashcard,
  useTeacherUpdateFlashcardDeck,
} from '@/lib/queries'
import type { FlashcardItem, TeacherFlashcardDeck } from '@/lib/types'
import { AiExtractFlashcardsDialog } from './AiExtractFlashcardsDialog'

export function TeacherLessonFlashcardsPage() {
  const { lessonId } = useParams<{ lessonId: string }>()
  const { data, isLoading, error, refetch } = useTeacherLessonFlashcards(lessonId)

  const createDeck = useTeacherCreateFlashcardDeck()
  const updateDeck = useTeacherUpdateFlashcardDeck()
  const deleteDeck = useTeacherDeleteFlashcardDeck()
  const addCards = useTeacherAddFlashcards()
  const updateCard = useTeacherUpdateFlashcard()
  const deleteCard = useTeacherDeleteFlashcard()

  const [aiOpen, setAiOpen] = useState(false)
  const [deckModalOpen, setDeckModalOpen] = useState(false)
  const [editDeck, setEditDeck] = useState<TeacherFlashcardDeck | null>(null)
  const [deckTitle, setDeckTitle] = useState('')
  const [deckTopic, setDeckTopic] = useState('')
  const [deckBand, setDeckBand] = useState('6.5')
  const [deckDesc, setDeckDesc] = useState('')
  const [deleteDeckTarget, setDeleteDeckTarget] = useState<TeacherFlashcardDeck | null>(null)

  const [cardDeckId, setCardDeckId] = useState<string | null>(null)
  const [editCard, setEditCard] = useState<FlashcardItem | null>(null)
  const [term, setTerm] = useState('')
  const [phonetic, setPhonetic] = useState('')
  const [partOfSpeech, setPartOfSpeech] = useState('')
  const [definitionVi, setDefinitionVi] = useState('')
  const [definitionEn, setDefinitionEn] = useState('')
  const [exampleSentence, setExampleSentence] = useState('')
  const [collocationsText, setCollocationsText] = useState('')
  const [synonymsText, setSynonymsText] = useState('')

  if (isLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-32" />
        <Skeleton className="h-44" />
      </div>
    )
  }

  if (error || !data) {
    return (
      <ErrorState
        message={error ? errorMessage(error) : 'Không tìm thấy bài học.'}
        onRetry={() => refetch()}
      />
    )
  }

  const lessonStatus = CONTENT_STATUS_META[data.lessonStatus]
  const isFrozen = data.courseStatus === 'PENDING_REVIEW' || data.lessonStatus === 'PENDING_REVIEW'

  const openCreateDeck = () => {
    setEditDeck(null)
    setDeckTitle('')
    setDeckTopic('')
    setDeckBand('6.5')
    setDeckDesc('')
    createDeck.reset()
    setDeckModalOpen(true)
  }

  const openEditDeck = (deck: TeacherFlashcardDeck) => {
    setEditDeck(deck)
    setDeckTitle(deck.title)
    setDeckTopic(deck.topicTag ?? '')
    setDeckBand(deck.targetBand ?? '6.5')
    setDeckDesc(deck.description ?? '')
    updateDeck.reset()
    setDeckModalOpen(true)
  }

  const handleSaveDeck = (e: React.FormEvent) => {
    e.preventDefault()
    if (!deckTitle.trim()) return
    const body = {
      title: deckTitle.trim(),
      topicTag: deckTopic.trim() || undefined,
      targetBand: deckBand.trim() || undefined,
      description: deckDesc.trim() || undefined,
    }
    if (editDeck) {
      updateDeck.mutate(
        { deckId: editDeck.id, body },
        { onSuccess: () => setDeckModalOpen(false) },
      )
    } else {
      createDeck.mutate(
        { lessonId: data.lessonId, body },
        { onSuccess: () => setDeckModalOpen(false) },
      )
    }
  }

  const openAddCard = (deckId: string) => {
    setEditCard(null)
    setCardDeckId(deckId)
    setTerm('')
    setPhonetic('')
    setPartOfSpeech('')
    setDefinitionVi('')
    setDefinitionEn('')
    setExampleSentence('')
    setCollocationsText('')
    setSynonymsText('')
    addCards.reset()
  }

  const openEditCard = (card: FlashcardItem) => {
    setEditCard(card)
    setCardDeckId(card.deckId)
    setTerm(card.term)
    setPhonetic(card.phonetic ?? '')
    setPartOfSpeech(card.partOfSpeech ?? '')
    setDefinitionVi(card.definitionVi)
    setDefinitionEn(card.definitionEn ?? '')
    setExampleSentence(card.exampleSentence ?? '')
    setCollocationsText((card.collocations ?? []).join(', '))
    setSynonymsText((card.synonyms ?? []).join(', '))
    updateCard.reset()
  }

  const handleSaveCard = (e: React.FormEvent) => {
    e.preventDefault()
    if (!cardDeckId || !term.trim() || !definitionVi.trim()) return
    const splitCsv = (v: string) =>
      v
        .split(',')
        .map((s) => s.trim())
        .filter(Boolean)
    const body = {
      term: term.trim(),
      phonetic: phonetic.trim() || undefined,
      partOfSpeech: partOfSpeech.trim() || undefined,
      definitionVi: definitionVi.trim(),
      definitionEn: definitionEn.trim() || undefined,
      exampleSentence: exampleSentence.trim() || undefined,
      collocations: splitCsv(collocationsText),
      synonyms: splitCsv(synonymsText),
    }
    if (editCard) {
      updateCard.mutate(
        { cardId: editCard.id, body },
        { onSuccess: () => setCardDeckId(null) },
      )
    } else {
      addCards.mutate(
        { deckId: cardDeckId, cards: [body] },
        { onSuccess: () => setCardDeckId(null) },
      )
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <Link
          to={`/teacher/courses/${data.courseId}`}
          className="mb-4 inline-flex items-center gap-1.5 text-sm font-medium text-muted-foreground hover:text-foreground"
        >
          <ArrowLeft className="size-4" /> Quay lại khóa học: {data.courseTitle}
        </Link>

        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <div className="mb-2 flex flex-wrap items-center gap-2">
              <Badge tone={lessonStatus.tone}>{lessonStatus.label}</Badge>
              <span className="text-xs text-muted-foreground">{data.sectionTitle}</span>
            </div>
            <PageTitle
              title={`Flashcards: ${data.lessonTitle}`}
              subtitle="Quản lý bộ thẻ từ vựng và sử dụng AI trích xuất từ nội dung bài học hoặc chủ đề."
            />
          </div>

          {!isFrozen && (
            <div className="flex flex-wrap gap-2 self-start">
              <Button variant="outline" onClick={openCreateDeck}>
                <Plus /> Tạo bộ thẻ
              </Button>
              <Button onClick={() => setAiOpen(true)}>
                <Sparkles /> AI trích xuất từ vựng
              </Button>
            </div>
          )}
        </div>
      </div>

      {isFrozen && (
        <div className="flex items-start gap-2.5 rounded-xl bg-warning-soft px-4 py-3 text-sm text-warning">
          <AlertTriangle className="mt-0.5 size-4 shrink-0" />
          <span>
            Nội dung đang ở trạng thái <strong>Chờ duyệt</strong> nên tạm thời khóa chỉnh sửa
            flashcards. Hãy rút duyệt nếu bạn muốn cập nhật.
          </span>
        </div>
      )}

      {data.decks.length === 0 ? (
        <EmptyState
          icon={Layers}
          title="Bài học này chưa có bộ Flashcard nào"
          description="Tạo bộ thẻ thủ công hoặc dùng AI trích xuất từ vựng từ bài đọc / chủ đề của bài học."
          action={
            !isFrozen && (
              <div className="flex flex-wrap justify-center gap-2">
                <Button variant="outline" onClick={openCreateDeck}>
                  <Plus /> Tạo bộ thẻ thủ công
                </Button>
                <Button onClick={() => setAiOpen(true)}>
                  <Sparkles /> AI trích xuất từ vựng
                </Button>
              </div>
            )
          }
          className="bg-surface"
        />
      ) : (
        <div className="space-y-6">
          {data.decks.map((deck) => (
            <div key={deck.id} className="card overflow-hidden">
              <div className="flex flex-col gap-3 border-b bg-muted/40 p-5 sm:flex-row sm:items-center sm:justify-between">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <h2 className="text-lg font-semibold">{deck.title}</h2>
                    {deck.topicTag && <Badge tone="info">{deck.topicTag}</Badge>}
                    {deck.targetBand && <Badge tone="neutral">Band {deck.targetBand}</Badge>}
                    {deck.aiGenerated && (
                      <Badge tone="primary">
                        <Sparkles /> AI hỗ trợ
                      </Badge>
                    )}
                    <Badge tone={deck.cards.length > 0 ? 'success' : 'warning'}>
                      {deck.cards.length} thẻ
                    </Badge>
                  </div>
                  {deck.description && (
                    <p className="text-sm text-muted-foreground">{deck.description}</p>
                  )}
                </div>

                {!isFrozen && (
                  <div className="flex flex-wrap gap-2">
                    <Button size="sm" variant="soft" onClick={() => openAddCard(deck.id)}>
                      <Plus /> Thêm thẻ
                    </Button>
                    <Button size="sm" variant="outline" onClick={() => openEditDeck(deck)}>
                      <Pencil /> Sửa bộ
                    </Button>
                    <Button
                      size="sm"
                      variant="dangerSoft"
                      onClick={() => {
                        deleteDeck.reset()
                        setDeleteDeckTarget(deck)
                      }}
                    >
                      <Trash2 /> Xóa
                    </Button>
                  </div>
                )}
              </div>

              {deck.cards.length === 0 ? (
                <p className="p-5 text-sm text-muted-foreground">
                  Bộ thẻ chưa có từ vựng nào. Hãy thêm thẻ thủ công hoặc dùng AI trích xuất.
                </p>
              ) : (
                <div className="divide-y">
                  {deck.cards.map((card, idx) => (
                    <div
                      key={card.id}
                      className="flex flex-col gap-3 px-5 py-4 sm:flex-row sm:items-start sm:justify-between"
                    >
                      <div className="min-w-0 flex-1 space-y-1">
                        <div className="flex flex-wrap items-baseline gap-2">
                          <span className="text-xs font-semibold text-muted-foreground">
                            #{idx + 1}
                          </span>
                          <span className="font-semibold">{card.term}</span>
                          {card.phonetic && (
                            <span className="text-sm text-muted-foreground">{card.phonetic}</span>
                          )}
                          {card.partOfSpeech && (
                            <Badge tone="neutral">{card.partOfSpeech}</Badge>
                          )}
                          {card.bandLevel && <Badge tone="info">Band {card.bandLevel}</Badge>}
                        </div>
                        <p className="text-sm text-primary">{card.definitionVi}</p>
                        {card.exampleSentence && (
                          <p className="text-xs italic text-muted-foreground">
                            “{card.exampleSentence}”
                          </p>
                        )}
                      </div>

                      {!isFrozen && (
                        <div className="flex shrink-0 gap-2">
                          <Button size="sm" variant="outline" onClick={() => openEditCard(card)}>
                            <Pencil /> Sửa
                          </Button>
                          <Button
                            size="sm"
                            variant="dangerSoft"
                            disabled={deleteCard.isPending}
                            onClick={() => deleteCard.mutate(card.id)}
                          >
                            <Trash2 /> Xóa
                          </Button>
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>
          ))}
        </div>
      )}

      <AiExtractFlashcardsDialog
        lessonId={data.lessonId}
        lessonTitle={data.lessonTitle}
        existingDecks={data.decks}
        open={aiOpen}
        onOpenChange={setAiOpen}
      />

      <Dialog open={deckModalOpen} onOpenChange={setDeckModalOpen}>
        <DialogContent title={editDeck ? 'Cập nhật bộ Flashcard' : 'Tạo bộ Flashcard mới'}>
          <form onSubmit={handleSaveDeck} className="space-y-4">
            <Field label="Tên bộ thẻ" htmlFor="teacher-deck-title">
              <Input
                id="teacher-deck-title"
                required
                value={deckTitle}
                onChange={(e) => setDeckTitle(e.target.value)}
                placeholder="VD: Academic Reading - Vertical Farming"
              />
            </Field>
            <div className="grid grid-cols-2 gap-3">
              <Field label="Chủ đề" htmlFor="teacher-deck-topic">
                <Input
                  id="teacher-deck-topic"
                  value={deckTopic}
                  onChange={(e) => setDeckTopic(e.target.value)}
                  placeholder="Environment"
                />
              </Field>
              <Field label="Band mục tiêu" htmlFor="teacher-deck-band">
                <Input
                  id="teacher-deck-band"
                  value={deckBand}
                  onChange={(e) => setDeckBand(e.target.value)}
                  placeholder="6.5"
                />
              </Field>
            </div>
            <Field label="Mô tả" htmlFor="teacher-deck-desc">
              <Textarea
                id="teacher-deck-desc"
                value={deckDesc}
                onChange={(e) => setDeckDesc(e.target.value)}
              />
            </Field>
            {(createDeck.error || updateDeck.error) && (
              <p className="text-xs text-danger">
                {errorMessage(createDeck.error ?? updateDeck.error)}
              </p>
            )}
            <div className="flex justify-end gap-2">
              <Button type="button" variant="outline" onClick={() => setDeckModalOpen(false)}>
                Hủy
              </Button>
              <Button type="submit" loading={createDeck.isPending || updateDeck.isPending}>
                Lưu bộ thẻ
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={!!cardDeckId} onOpenChange={(open) => !open && setCardDeckId(null)}>
        <DialogContent
          title={editCard ? 'Chỉnh sửa thẻ từ vựng' : 'Thêm thẻ từ vựng mới'}
          className="max-h-[90vh] max-w-lg overflow-y-auto"
        >
          <form onSubmit={handleSaveCard} className="space-y-3.5">
            <Field label="Từ / Cụm từ tiếng Anh" htmlFor="teacher-card-term">
              <Input
                id="teacher-card-term"
                required
                value={term}
                onChange={(e) => setTerm(e.target.value)}
              />
            </Field>
            <div className="grid grid-cols-2 gap-3">
              <Field label="Phiên âm IPA" htmlFor="teacher-card-phonetic">
                <Input
                  id="teacher-card-phonetic"
                  value={phonetic}
                  onChange={(e) => setPhonetic(e.target.value)}
                />
              </Field>
              <Field label="Loại từ" htmlFor="teacher-card-pos">
                <Input
                  id="teacher-card-pos"
                  value={partOfSpeech}
                  onChange={(e) => setPartOfSpeech(e.target.value)}
                />
              </Field>
            </div>
            <Field label="Nghĩa tiếng Việt" htmlFor="teacher-card-vi">
              <Input
                id="teacher-card-vi"
                required
                value={definitionVi}
                onChange={(e) => setDefinitionVi(e.target.value)}
              />
            </Field>
            <Field label="Giải thích tiếng Anh" htmlFor="teacher-card-en">
              <Input
                id="teacher-card-en"
                value={definitionEn}
                onChange={(e) => setDefinitionEn(e.target.value)}
              />
            </Field>
            <Field label="Câu ví dụ" htmlFor="teacher-card-example">
              <Textarea
                id="teacher-card-example"
                value={exampleSentence}
                onChange={(e) => setExampleSentence(e.target.value)}
              />
            </Field>
            <Field label="Collocations (cách nhau bởi dấu phẩy)" htmlFor="teacher-card-col">
              <Input
                id="teacher-card-col"
                value={collocationsText}
                onChange={(e) => setCollocationsText(e.target.value)}
                placeholder="arable land, arable farming"
              />
            </Field>
            <Field label="Từ đồng nghĩa (cách nhau bởi dấu phẩy)" htmlFor="teacher-card-syn">
              <Input
                id="teacher-card-syn"
                value={synonymsText}
                onChange={(e) => setSynonymsText(e.target.value)}
                placeholder="cultivable, fertile"
              />
            </Field>
            {(addCards.error || updateCard.error) && (
              <p className="text-xs text-danger">
                {errorMessage(addCards.error ?? updateCard.error)}
              </p>
            )}
            <div className="flex justify-end gap-2">
              <Button type="button" variant="outline" onClick={() => setCardDeckId(null)}>
                Hủy
              </Button>
              <Button type="submit" loading={addCards.isPending || updateCard.isPending}>
                Lưu thẻ
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>

      <ConfirmActionDialog
        open={!!deleteDeckTarget}
        onOpenChange={(open) => !open && setDeleteDeckTarget(null)}
        title="Xóa bộ Flashcard"
        description={
          deleteDeckTarget
            ? `Xóa vĩnh viễn bộ "${deleteDeckTarget.title}" cùng toàn bộ ${deleteDeckTarget.cards.length} thẻ bên trong?`
            : ''
        }
        confirmLabel="Xóa bộ thẻ"
        confirmVariant="danger"
        loading={deleteDeck.isPending}
        error={deleteDeck.error ? errorMessage(deleteDeck.error) : null}
        onConfirm={() => {
          if (!deleteDeckTarget) return
          deleteDeck.mutate(deleteDeckTarget.id, {
            onSuccess: () => setDeleteDeckTarget(null),
          })
        }}
      />
    </div>
  )
}

