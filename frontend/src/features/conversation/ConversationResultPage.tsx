import { useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { ArrowLeft, BookmarkPlus, CheckCircle2 } from 'lucide-react'
import { PageTitle } from '@/components/PageHeading'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ErrorState, PageLoader } from '@/components/ui/states'
import { errorMessage } from '@/lib/api'
import { useConversationDetail, useQuickSaveFlashcard } from '@/lib/queries'

export function ConversationResultPage() {
  const { sessionId } = useParams<{ sessionId: string }>()
  const navigate = useNavigate()
  const query = useConversationDetail(sessionId)
  const quickSave = useQuickSaveFlashcard()
  const [savedTerms, setSavedTerms] = useState<Record<string, boolean>>({})

  if (query.isLoading) return <PageLoader />
  if (query.isError || !query.data) {
    return (
      <ErrorState
        message={errorMessage(query.error, 'Không tải được kết quả hội thoại.')}
        onRetry={() => query.refetch()}
      />
    )
  }

  const session = query.data
  const userTurns = session.turns.filter((t) => t.speaker === 'USER')
  const userTurnCount = session.structuredFeedback?.turnCount ?? userTurns.length
  const totalWords =
    session.structuredFeedback?.totalWords ??
    userTurns.reduce(
      (sum, t) => sum + (t.transcript.trim() ? t.transcript.trim().split(/\s+/).length : 0),
      0,
    )
  const suggestions = session.structuredFeedback?.vocabularySuggestions ?? []

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between gap-3">
        <Button variant="outline" size="sm" onClick={() => navigate('/speaking')}>
          <ArrowLeft className="size-4" /> Quay lại Luyện nói AI
        </Button>
      </div>

      <PageTitle
        title={session.scenarioTitle || `Free Talk: ${session.topic}`}
        subtitle={
          session.structuredFeedback?.summaryVi ||
          'Tổng kết nội dung hội thoại, gợi ý sửa lỗi ngữ pháp và từ vựng.'
        }
      />

      <div className="rounded-2xl border bg-surface p-5 space-y-4">
        <h2 className="font-bold">Tổng quan phiên hội thoại</h2>
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <div className="rounded-xl border bg-background p-4">
            <p className="text-xs text-muted-foreground">Lượt nói của bạn</p>
            <p className="mt-1.5 text-2xl font-bold">{userTurnCount}</p>
          </div>
          <div className="rounded-xl border bg-background p-4">
            <p className="text-xs text-muted-foreground">Tổng số từ đã nói</p>
            <p className="mt-1.5 text-2xl font-bold">{totalWords}</p>
          </div>
          {session.tasks.length > 0 && (
            <div className="rounded-xl border bg-background p-4">
              <p className="text-xs text-muted-foreground">Nhiệm vụ hoàn thành</p>
              <p className="mt-1.5 text-2xl font-bold">
                {session.completedTaskIds.length}/{session.tasks.length}
              </p>
            </div>
          )}
          <div className="rounded-xl border bg-background p-4">
            <p className="text-xs text-muted-foreground">Từ vựng SM-2 đã dùng</p>
            <p className="mt-1.5 text-2xl font-bold">{session.matchedFlashcardIds.length}</p>
          </div>
        </div>
      </div>

      {suggestions.length > 0 && (
        <div className="rounded-2xl border bg-surface p-5 space-y-3">
          <h2 className="font-bold">Từ vựng &amp; Cách diễn đạt gợi ý (Lưu nhanh vào Flashcard)</h2>
          <div className="grid gap-3 md:grid-cols-2">
            {suggestions.map((v) => (
              <div
                key={v.term}
                className="flex items-start justify-between gap-3 rounded-xl border p-3 text-sm"
              >
                <div>
                  <p className="font-semibold">{v.term}</p>
                  <p className="text-xs text-muted-foreground">{v.definitionVi}</p>
                  {v.exampleSentence && (
                    <p className="mt-1 text-xs italic text-muted-foreground">
                      “{v.exampleSentence}”
                    </p>
                  )}
                </div>
                <Button
                  size="sm"
                  variant="outline"
                  disabled={!!savedTerms[v.term]}
                  onClick={() =>
                    quickSave.mutate(
                      {
                        term: v.term,
                        definitionVi: v.definitionVi,
                        exampleSentence: v.exampleSentence,
                      },
                      { onSuccess: () => setSavedTerms((p) => ({ ...p, [v.term]: true })) },
                    )
                  }
                >
                  {savedTerms[v.term] ? (
                    <>
                      <CheckCircle2 className="size-4 text-success" /> Đã lưu
                    </>
                  ) : (
                    <>
                      <BookmarkPlus className="size-4" /> Lưu thẻ
                    </>
                  )}
                </Button>
              </div>
            ))}
          </div>
        </div>
      )}

      <div className="rounded-2xl border bg-surface p-5 space-y-3">
        <h2 className="font-bold">Toàn bộ nội dung hội thoại</h2>
        <div className="space-y-3">
          {session.turns.map((t) => (
            <div key={t.id} className="rounded-xl border bg-background p-3 text-sm space-y-2">
              <div className="flex items-center justify-between">
                <Badge tone={t.speaker === 'USER' ? 'primary' : 'neutral'}>
                  {t.speaker === 'USER' ? 'Bạn' : 'AI'}
                </Badge>
                {t.firstAudioLatencyMs && (
                  <span className="text-xs text-muted-foreground">
                    First-audio: {t.firstAudioLatencyMs} ms
                  </span>
                )}
              </div>
              <p>{t.transcript}</p>
              {t.speaker === 'USER' &&
                t.grammarFeedback?.corrections &&
                t.grammarFeedback.corrections.length > 0 && (
                  <div className="space-y-1 rounded-lg border bg-surface p-2.5 text-xs">
                    <p className="font-semibold text-primary">Gợi ý sửa lỗi câu nói:</p>
                    {t.grammarFeedback.corrections.map((c, idx) => (
                      <div key={idx} className="space-y-0.5">
                        <p>
                          <span className="line-through text-danger">{c.original}</span> →{' '}
                          <span className="font-medium text-success">{c.corrected}</span>{' '}
                          <Badge tone="neutral">{c.errorType}</Badge>
                        </p>
                        {c.explanationVi && (
                          <p className="text-muted-foreground">{c.explanationVi}</p>
                        )}
                      </div>
                    ))}
                  </div>
                )}
            </div>
          ))}
        </div>
      </div>
    </div>
  )
}
