import { useState } from 'react'
import { Check, Sparkles, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent } from '@/components/ui/dialog'
import { Field, Input, Textarea } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { errorMessage } from '@/lib/api'
import {
  useAiExtractFlashcards,
  useTeacherAddFlashcards,
  useTeacherCreateFlashcardDeck,
} from '@/lib/queries'
import type {
  AiExtractSourceMode,
  ExtractedFlashcardDraft,
  FlashcardInput,
  TeacherFlashcardDeck,
} from '@/lib/types'

interface EditableDraft extends ExtractedFlashcardDraft {
  selected: boolean
}

export function AiExtractFlashcardsDialog({
  lessonId,
  lessonTitle,
  existingDecks,
  open,
  onOpenChange,
}: {
  lessonId: string
  lessonTitle: string
  existingDecks: TeacherFlashcardDeck[]
  open: boolean
  onOpenChange: (open: boolean) => void
}) {
  const aiExtract = useAiExtractFlashcards()
  const createDeck = useTeacherCreateFlashcardDeck()
  const addCards = useTeacherAddFlashcards()

  const [sourceMode, setSourceMode] = useState<AiExtractSourceMode>('HYBRID')
  const [topic, setTopic] = useState('')
  const [sourceText, setSourceText] = useState('')
  const [targetBand, setTargetBand] = useState('6.5')
  const [cardCount, setCardCount] = useState(10)

  const [deckTitle, setDeckTitle] = useState('')
  const [topicTag, setTopicTag] = useState('')
  const [targetDeckId, setTargetDeckId] = useState<string>('NEW')
  const [drafts, setDrafts] = useState<EditableDraft[]>([])

  const handleExtract = (e: React.FormEvent) => {
    e.preventDefault()
    aiExtract.mutate(
      {
        lessonId,
        body: {
          sourceMode,
          topic: topic.trim() || undefined,
          sourceText: sourceText.trim() || undefined,
          targetBand,
          cardCount,
        },
      },
      {
        onSuccess: (res) => {
          setDeckTitle(res.deckTitle || `Từ vựng: ${lessonTitle}`)
          setTopicTag(res.topicTag ?? topic.trim())
          setDrafts(res.cards.map((c) => ({ ...c, selected: true })))
        },
      },
    )
  }

  const updateDraft = (index: number, patch: Partial<EditableDraft>) => {
    setDrafts((prev) => prev.map((item, idx) => (idx === index ? { ...item, ...patch } : item)))
  }

  const removeDraft = (index: number) => {
    setDrafts((prev) => prev.filter((_, idx) => idx !== index))
  }

  const selectedInputs: FlashcardInput[] = drafts
    .filter((d) => d.selected && d.term.trim() && d.definitionVi.trim())
    .map((d) => ({
      term: d.term.trim(),
      phonetic: d.phonetic?.trim() || undefined,
      partOfSpeech: d.partOfSpeech?.trim() || undefined,
      definitionVi: d.definitionVi.trim(),
      definitionEn: d.definitionEn?.trim() || undefined,
      exampleSentence: d.exampleSentence?.trim() || undefined,
      collocations: d.collocations ?? [],
      synonyms: d.synonyms ?? [],
      bandLevel: d.bandLevel?.trim() || targetBand,
    }))

  const saving = createDeck.isPending || addCards.isPending
  const saveError = createDeck.error ?? addCards.error

  const handleSave = () => {
    if (selectedInputs.length === 0) return
    if (targetDeckId === 'NEW') {
      createDeck.mutate(
        {
          lessonId,
          body: {
            title: deckTitle.trim() || `Từ vựng: ${lessonTitle}`,
            topicTag: topicTag.trim() || undefined,
            targetBand,
            aiGenerated: true,
            cards: selectedInputs,
          },
        },
        {
          onSuccess: () => {
            setDrafts([])
            onOpenChange(false)
          },
        },
      )
    } else {
      addCards.mutate(
        { deckId: targetDeckId, cards: selectedInputs },
        {
          onSuccess: () => {
            setDrafts([])
            onOpenChange(false)
          },
        },
      )
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent
        title="AI trích xuất từ vựng theo bài học / chủ đề"
        description="AI tạo danh sách bản nháp để bạn chỉnh sửa và kiểm duyệt trước khi lưu chính thức cho học viên."
        className="max-h-[90vh] max-w-3xl overflow-y-auto"
      >
        <form onSubmit={handleExtract} className="space-y-4">
          <div className="grid gap-3 sm:grid-cols-3">
            <Field label="Nguồn trích xuất" htmlFor="ai-source-mode">
              <Select
                id="ai-source-mode"
                value={sourceMode}
                onChange={(e) => setSourceMode(e.target.value as AiExtractSourceMode)}
              >
                <option value="HYBRID">Bài học + Chủ đề/Văn bản</option>
                <option value="LESSON_CONTENT">Từ nội dung bài học</option>
                <option value="CUSTOM_TOPIC">Từ chủ đề / đoạn văn tự nhập</option>
              </Select>
            </Field>
            <Field label="Band mục tiêu" htmlFor="ai-target-band">
              <Select
                id="ai-target-band"
                value={targetBand}
                onChange={(e) => setTargetBand(e.target.value)}
              >
                {['5.5', '6.0', '6.5', '7.0', '7.5', '8.0'].map((b) => (
                  <option key={b} value={b}>
                    Band {b}
                  </option>
                ))}
              </Select>
            </Field>
            <Field label="Số lượng thẻ" htmlFor="ai-card-count">
              <Input
                id="ai-card-count"
                type="number"
                min={3}
                max={20}
                value={cardCount}
                onChange={(e) => setCardCount(Number(e.target.value) || 10)}
              />
            </Field>
          </div>

          <Field label="Chủ đề học (tùy chọn)" htmlFor="ai-topic">
            <Input
              id="ai-topic"
              value={topic}
              onChange={(e) => setTopic(e.target.value)}
              placeholder="VD: Urbanization & Sustainable Cities"
            />
          </Field>

          {sourceMode !== 'LESSON_CONTENT' && (
            <Field label="Đoạn văn / Từ khóa bổ sung (tùy chọn)" htmlFor="ai-source-text">
              <Textarea
                id="ai-source-text"
                value={sourceText}
                onChange={(e) => setSourceText(e.target.value)}
                placeholder="Dán đoạn Reading, đề Writing/Speaking hoặc ghi chú bài giảng..."
              />
            </Field>
          )}

          {aiExtract.error && (
            <p className="rounded-xl bg-danger-soft px-3 py-2 text-xs text-danger">
              {errorMessage(aiExtract.error)}
            </p>
          )}

          <div className="flex justify-end">
            <Button type="submit" loading={aiExtract.isPending}>
              <Sparkles /> {drafts.length > 0 ? 'Trích xuất lại' : 'Tạo bản nháp bằng AI'}
            </Button>
          </div>
        </form>

        {drafts.length > 0 && (
          <div className="mt-6 space-y-4 border-t pt-5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="font-semibold">
                Xem trước & Chỉnh sửa ({selectedInputs.length}/{drafts.length} thẻ được chọn)
              </h3>
              <Badge tone="info">Bản nháp AI</Badge>
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <Field label="Lưu vào bộ thẻ" htmlFor="ai-save-target">
                <Select
                  id="ai-save-target"
                  value={targetDeckId}
                  onChange={(e) => setTargetDeckId(e.target.value)}
                >
                  <option value="NEW">+ Tạo bộ thẻ mới</option>
                  {existingDecks.map((d) => (
                    <option key={d.id} value={d.id}>
                      Thêm vào: {d.title}
                    </option>
                  ))}
                </Select>
              </Field>
              {targetDeckId === 'NEW' && (
                <Field label="Tên bộ thẻ mới" htmlFor="ai-new-deck-title">
                  <Input
                    id="ai-new-deck-title"
                    value={deckTitle}
                    onChange={(e) => setDeckTitle(e.target.value)}
                    placeholder="Tên bộ thẻ..."
                  />
                </Field>
              )}
            </div>

            <div className="max-h-80 space-y-3 overflow-y-auto pr-1">
              {drafts.map((draft, idx) => (
                <div key={`${draft.term}-${idx}`} className="rounded-xl border p-3.5 space-y-2.5">
                  <div className="flex items-center justify-between gap-2">
                    <label className="flex items-center gap-2 text-sm font-medium">
                      <input
                        type="checkbox"
                        checked={draft.selected}
                        onChange={(e) => updateDraft(idx, { selected: e.target.checked })}
                      />
                      <span>Thẻ #{idx + 1}</span>
                    </label>
                    <button
                      type="button"
                      aria-label={`Bỏ thẻ ${draft.term}`}
                      onClick={() => removeDraft(idx)}
                      className="rounded-lg p-1 text-danger hover:bg-danger-soft"
                    >
                      <Trash2 className="size-4" />
                    </button>
                  </div>
                  <div className="grid gap-2 sm:grid-cols-3">
                    <Input
                      aria-label={`Từ vựng ${idx + 1}`}
                      value={draft.term}
                      onChange={(e) => updateDraft(idx, { term: e.target.value })}
                      placeholder="Term"
                    />
                    <Input
                      aria-label={`Phiên âm ${idx + 1}`}
                      value={draft.phonetic ?? ''}
                      onChange={(e) => updateDraft(idx, { phonetic: e.target.value })}
                      placeholder="IPA"
                    />
                    <Input
                      aria-label={`Loại từ ${idx + 1}`}
                      value={draft.partOfSpeech ?? ''}
                      onChange={(e) => updateDraft(idx, { partOfSpeech: e.target.value })}
                      placeholder="Part of speech"
                    />
                  </div>
                  <Input
                    aria-label={`Nghĩa tiếng Việt ${idx + 1}`}
                    value={draft.definitionVi}
                    onChange={(e) => updateDraft(idx, { definitionVi: e.target.value })}
                    placeholder="Nghĩa tiếng Việt"
                  />
                  <Input
                    aria-label={`Câu ví dụ ${idx + 1}`}
                    value={draft.exampleSentence ?? ''}
                    onChange={(e) => updateDraft(idx, { exampleSentence: e.target.value })}
                    placeholder="Câu ví dụ"
                  />
                </div>
              ))}
            </div>

            {saveError && (
              <p className="rounded-xl bg-danger-soft px-3 py-2 text-xs text-danger">
                {errorMessage(saveError)}
              </p>
            )}

            <div className="flex justify-end gap-2">
              <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
                Đóng
              </Button>
              <Button
                type="button"
                disabled={selectedInputs.length === 0}
                loading={saving}
                onClick={handleSave}
              >
                <Check /> Lưu {selectedInputs.length} thẻ vào bài học
              </Button>
            </div>
          </div>
        )}
      </DialogContent>
    </Dialog>
  )
}

