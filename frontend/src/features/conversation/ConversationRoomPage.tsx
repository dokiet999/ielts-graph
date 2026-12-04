import { useEffect, useRef, useState } from 'react'
import { useNavigate, useParams, useSearchParams } from 'react-router-dom'
import {
  AlertTriangle,
  BookmarkPlus,
  CheckCircle2,
  Circle,
  Lightbulb,
  Loader2,
  Mic,
  MicOff,
  PhoneOff,
  Send,
  Sparkles,
  Square,
  Volume2,
  VolumeX,
} from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { PageLoader } from '@/components/ui/states'
import { api } from '@/lib/api'
import { useQuickSaveFlashcard, useScenarioDetail } from '@/lib/queries'
import type { VoiceAccent, VoiceGender } from '@/lib/types'
import { cn } from '@/lib/utils'
import { useVoiceConversation } from './useVoiceConversation'

export function ConversationRoomPage({ mode }: { mode: 'SCENARIO' | 'FREE_TALK' }) {
  const { scenarioId } = useParams<{ scenarioId: string }>()
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()

  const scenarioQuery = useScenarioDetail(mode === 'SCENARIO' ? scenarioId : undefined)
  const quickSave = useQuickSaveFlashcard()

  const [textInput, setTextInput] = useState('')
  const [hints, setHints] = useState<string[]>([])
  const [loadingHint, setLoadingHint] = useState(false)
  const [savedTerms, setSavedTerms] = useState<Record<string, boolean>>({})
  const startedRef = useRef(false)
  const bottomRef = useRef<HTMLDivElement | null>(null)

  const voice = useVoiceConversation((endedSessionId) => {
    navigate(`/speaking/sessions/${endedSessionId}`, { replace: true })
  })

  useEffect(() => {
    if (startedRef.current) return
    if (mode === 'SCENARIO') {
      if (!scenarioQuery.data) return
      startedRef.current = true
      void voice.connect({
        mode: 'SCENARIO',
        scenarioId: scenarioQuery.data.id,
        topic: scenarioQuery.data.topic,
        difficultyLevel: scenarioQuery.data.difficultyLevel,
        accent: scenarioQuery.data.defaultAccent,
        gender: scenarioQuery.data.defaultGender,
      })
    } else {
      startedRef.current = true
      const topic = searchParams.get('topic') || 'Everyday English'
      const level = searchParams.get('level') || 'INTERMEDIATE'
      const accent = (searchParams.get('accent') === 'UK' ? 'UK' : 'US') as VoiceAccent
      const gender = (searchParams.get('gender') === 'MALE' ? 'MALE' : 'FEMALE') as VoiceGender
      void voice.connect({
        mode: 'FREE_TALK',
        topic,
        difficultyLevel: level,
        accent,
        gender,
      })
    }
  }, [mode, scenarioQuery.data, searchParams, voice])

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [voice.turns.length])

  const requestHints = async () => {
    if (!voice.sessionId) return
    setLoadingHint(true)
    try {
      const res = await api.conversationHint(voice.sessionId)
      setHints(res.hints)
    } catch {
      setHints(['Could you explain that again a bit more simply?'])
    } finally {
      setLoadingHint(false)
    }
  }

  const handleSaveTerm = (term: string, definitionVi: string, exampleSentence?: string) => {
    quickSave.mutate(
      { term, definitionVi, exampleSentence },
      {
        onSuccess: () => setSavedTerms((prev) => ({ ...prev, [term]: true })),
      },
    )
  }

  if (mode === 'SCENARIO' && scenarioQuery.isLoading) {
    return <PageLoader />
  }

  return (
    <div className="flex h-screen flex-col bg-background">
      {/* Header */}
      <header className="flex h-16 shrink-0 items-center justify-between border-b bg-surface px-4">
        <div className="min-w-0">
          <div className="flex items-center gap-2">
            <Badge tone={mode === 'SCENARIO' ? 'primary' : 'info'}>
              {mode === 'SCENARIO' ? 'Roleplay (F2)' : 'Free Talk (F3)'}
            </Badge>
            <h1 className="truncate font-bold">
              {scenarioQuery.data?.title || searchParams.get('topic') || 'Free Talk'}
            </h1>
          </div>
          <p className="text-xs text-muted-foreground">
            {scenarioQuery.data
              ? `${scenarioQuery.data.aiPersona} · Vai của bạn: ${scenarioQuery.data.userRole}`
              : 'Hội thoại AI thời gian thực'}
          </p>
        </div>

        <div className="flex items-center gap-2">
          {voice.lastLatencyMs !== null && (
            <Badge tone="neutral" className="hidden sm:inline-flex">
              First-audio: {voice.lastLatencyMs} ms
            </Badge>
          )}
          <Button
            size="sm"
            variant={voice.autoVad ? 'primary' : 'outline'}
            onClick={() => voice.setAutoVad((v) => !v)}
            title="Tự động nhận diện giọng nói và ngắt lời AI"
          >
            {voice.autoVad ? <Mic className="size-4" /> : <MicOff className="size-4" />}
            <span className="hidden sm:inline">VAD tự động: {voice.autoVad ? 'Bật' : 'Tắt'}</span>
          </Button>
          <Button size="sm" variant="danger" onClick={() => void voice.finishSession()}>
            <PhoneOff className="size-4" /> Kết thúc phiên
          </Button>
        </div>
      </header>

      <div className="grid min-h-0 flex-1 lg:grid-cols-[1fr_340px]">
        {/* Chat + Controls */}
        <div className="flex min-h-0 flex-col">
          <div className="flex-1 space-y-4 overflow-y-auto p-4 sm:p-6">
            {voice.status === 'connecting' && (
              <div className="flex items-center gap-2 text-sm text-muted-foreground">
                <Loader2 className="size-4 animate-spin" /> Đang thiết lập kết nối bảo mật WebSocket...
              </div>
            )}

            {voice.error && (
              <div
                role="alert"
                className="flex items-center gap-2 rounded-xl bg-danger-soft px-4 py-3 text-sm text-danger"
              >
                <AlertTriangle className="size-4 shrink-0" />
                <span>{voice.error}</span>
              </div>
            )}

            {voice.allTasksCompleted && (
              <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-success/40 bg-success-soft p-3 text-sm text-success">
                <span className="font-medium">
                  Bạn đã hoàn thành toàn bộ nhiệm vụ của tình huống! Nhấn kết thúc để xem tổng kết hội thoại.
                </span>
                <Button size="sm" onClick={() => void voice.finishSession()}>
                  Xem tổng kết
                </Button>
              </div>
            )}

            {voice.turns.map((turn) => (
              <div
                key={turn.id}
                className={cn(
                  'flex flex-col gap-1.5',
                  turn.speaker === 'USER' ? 'items-end' : 'items-start',
                )}
              >
                <div
                  className={cn(
                    'max-w-[85%] rounded-2xl px-4 py-3 text-sm leading-relaxed shadow-sm',
                    turn.speaker === 'USER'
                      ? 'bg-primary text-primary-foreground'
                      : 'border bg-surface text-foreground',
                  )}
                >
                  <p>{turn.transcript}</p>
                </div>

                {/* Grammar Corrections & One-Click Flashcard Save */}
                {turn.corrections && turn.corrections.length > 0 && (
                  <div className="max-w-[85%] space-y-1.5 rounded-xl border bg-surface p-3 text-xs">
                    <p className="font-semibold text-primary">Gợi ý sửa lỗi câu nói:</p>
                    {turn.corrections.map((c, idx) => (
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

                {turn.vocabularySuggestions && turn.vocabularySuggestions.length > 0 && (
                  <div className="flex max-w-[85%] flex-wrap gap-2">
                    {turn.vocabularySuggestions.map((v) => (
                      <div
                        key={v.term}
                        className="flex items-center gap-2 rounded-xl border bg-surface px-3 py-1.5 text-xs"
                      >
                        <span>
                          <strong>{v.term}</strong>: {v.definitionVi}
                        </span>
                        <Button
                          size="sm"
                          variant="ghost"
                          className="h-6 px-2 text-xs"
                          disabled={!!savedTerms[v.term]}
                          onClick={() => handleSaveTerm(v.term, v.definitionVi, v.exampleSentence)}
                        >
                          <BookmarkPlus className="size-3.5" />
                          {savedTerms[v.term] ? 'Đã lưu' : 'Lưu thẻ'}
                        </Button>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            ))}

            {voice.isProcessingTurn && (
              <div className="flex items-center gap-2 text-xs text-muted-foreground">
                <Loader2 className="size-3.5 animate-spin" /> Đang nhận diện giọng nói...
              </div>
            )}
            <div ref={bottomRef} />
          </div>

          {/* Hints banner */}
          {hints.length > 0 && (
            <div className="border-t bg-primary-soft/40 px-4 py-2.5 text-xs">
              <div className="flex items-center justify-between">
                <span className="font-semibold text-primary">Gợi ý câu trả lời:</span>
                <button
                  type="button"
                  onClick={() => setHints([])}
                  className="text-muted-foreground hover:underline"
                >
                  Ẩn
                </button>
              </div>
              <div className="mt-1.5 flex flex-wrap gap-2">
                {hints.map((h, i) => (
                  <button
                    key={i}
                    type="button"
                    onClick={() => setTextInput(h)}
                    className="rounded-lg border bg-surface px-2.5 py-1 text-left hover:border-primary"
                  >
                    “{h}”
                  </button>
                ))}
              </div>
            </div>
          )}

          {/* Voice & Text Controls */}
          <div className="border-t bg-surface p-3 sm:p-4 space-y-3">
            <div className="flex flex-wrap items-center justify-center gap-3">
              {voice.isAiSpeaking && (
                <Button variant="outline" size="sm" onClick={voice.interruptAi}>
                  <VolumeX className="size-4" /> Ngắt lời AI (Barge-in)
                </Button>
              )}

              {!voice.isRecording ? (
                <Button
                  size="lg"
                  disabled={voice.status !== 'connected' || voice.isProcessingTurn}
                  onClick={() => void voice.startTurnRecording()}
                >
                  <Mic className="size-4" /> Bấm để nói
                </Button>
              ) : (
                <Button size="lg" variant="danger" onClick={voice.stopTurnRecording}>
                  <Square className="size-4 fill-current" /> Dừng & Gửi
                </Button>
              )}

              <Button
                variant="outline"
                size="sm"
                disabled={loadingHint || !voice.sessionId}
                onClick={() => void requestHints()}
              >
                <Lightbulb className="size-4" /> {loadingHint ? 'Đang tạo gợi ý...' : 'Gợi ý'}
              </Button>
            </div>

            <form
              className="flex gap-2"
              onSubmit={(e) => {
                e.preventDefault()
                if (!textInput.trim()) return
                voice.sendTextMessage(textInput)
                setTextInput('')
              }}
            >
              <input
                type="text"
                value={textInput}
                onChange={(e) => setTextInput(e.target.value)}
                placeholder="Hoặc gõ câu trả lời bằng tiếng Anh..."
                className="flex-1 rounded-xl border bg-background px-3 py-2 text-sm"
              />
              <Button type="submit" variant="outline" disabled={!textInput.trim()}>
                <Send className="size-4" />
              </Button>
            </form>
          </div>
        </div>

        {/* Right Sidebar: Tasks & SM-2 Flashcards */}
        <aside className="hidden overflow-y-auto border-l bg-surface p-5 lg:block space-y-6">
          <div className="flex items-center gap-2 text-sm font-semibold">
            <Volume2 className={cn('size-4', voice.isAiSpeaking && 'animate-pulse text-primary')} />
            <span>{voice.isAiSpeaking ? 'AI đang nói...' : 'Sẵn sàng lắng nghe'}</span>
          </div>

          {voice.tasks.length > 0 && (
            <div className="space-y-3">
              <h2 className="text-sm font-bold uppercase tracking-wide text-muted-foreground">
                Nhiệm vụ tình huống ({voice.completedTaskIds.length}/{voice.tasks.length})
              </h2>
              <ul className="space-y-2.5">
                {voice.tasks.map((task) => {
                  const done = voice.completedTaskIds.includes(task.id)
                  return (
                    <li
                      key={task.id}
                      className={cn(
                        'flex items-start gap-2.5 rounded-xl border p-3 text-sm',
                        done ? 'border-success/40 bg-success-soft/50' : 'bg-background',
                      )}
                    >
                      {done ? (
                        <CheckCircle2 className="mt-0.5 size-4 shrink-0 text-success" />
                      ) : (
                        <Circle className="mt-0.5 size-4 shrink-0 text-muted-foreground" />
                      )}
                      <div>
                        <p className={cn(done && 'line-through text-muted-foreground')}>
                          {task.description}
                        </p>
                      </div>
                    </li>
                  )
                })}
              </ul>
            </div>
          )}

          {voice.injectedFlashcards.length > 0 && (
            <div className="space-y-3">
              <div className="flex items-center gap-1.5 text-sm font-bold uppercase tracking-wide text-muted-foreground">
                <Sparkles className="size-4 text-primary" />
                <span>Thử thách từ vựng SM-2</span>
              </div>
              <p className="text-xs text-muted-foreground">
                Dùng các từ đến hạn ôn này trong lúc nói để tự động ghi nhận điểm GOOD:
              </p>
              <ul className="space-y-2">
                {voice.injectedFlashcards.map((card) => {
                  const hit = voice.matchedFlashcardIds.includes(card.cardId)
                  return (
                    <li
                      key={card.cardId}
                      className={cn(
                        'flex items-center justify-between rounded-xl border px-3 py-2 text-xs',
                        hit ? 'border-success/40 bg-success-soft' : 'bg-background',
                      )}
                    >
                      <div>
                        <p className="font-semibold">{card.term}</p>
                        <p className="text-muted-foreground">{card.definitionVi}</p>
                      </div>
                      {hit && <Badge tone="success">Đã dùng ✓</Badge>}
                    </li>
                  )
                })}
              </ul>
            </div>
          )}
        </aside>
      </div>
    </div>
  )
}
