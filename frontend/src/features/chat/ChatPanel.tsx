import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  ArrowRight,
  BookOpen,
  ClipboardList,
  Loader2,
  MessagesSquare,
  SendHorizontal,
  X,
} from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Textarea } from '@/components/ui/input'
import { ErrorState, Skeleton } from '@/components/ui/states'
import {
  boldParts,
  CHAT_MAX_CHARS,
  CHAT_SOURCE_LABEL,
  CHAT_STARTERS,
  chatErrorMessage,
  richBlocks,
} from '@/lib/chat'
import { KIND_LABEL } from '@/lib/personalization'
import { practiceItemPath } from '@/lib/practice'
import { useChatConversation, useSendChatMessage } from '@/lib/queries'
import type { ChatMessage, ChatSuggestedPractice } from '@/lib/types'
import { cn } from '@/lib/utils'
import { useChatStore } from '@/stores/chat'

function Inline({ text }: { text: string }) {
  return (
    <>
      {boldParts(text).map((p, i) =>
        p.bold ? <strong key={i}>{p.text}</strong> : <span key={i}>{p.text}</span>,
      )}
    </>
  )
}

function RichText({ text }: { text: string }) {
  return (
    <div className="space-y-2">
      {richBlocks(text).map((b, i) =>
        b.type === 'p' ? (
          <p key={i}>
            <Inline text={b.text} />
          </p>
        ) : b.type === 'ul' ? (
          <ul key={i} className="list-disc space-y-1 pl-5">
            {b.items.map((item, j) => (
              <li key={j}>
                <Inline text={item} />
              </li>
            ))}
          </ul>
        ) : (
          <ol key={i} className="list-decimal space-y-1 pl-5">
            {b.items.map((item, j) => (
              <li key={j}>
                <Inline text={item} />
              </li>
            ))}
          </ol>
        ),
      )}
    </div>
  )
}

function PracticeCard({ r, onNavigate }: { r: ChatSuggestedPractice; onNavigate: () => void }) {
  const name = r.nameVi ?? r.nameEn ?? r.resourceId
  return (
    <li className="rounded-xl border bg-surface p-3" aria-label={name}>
      <div className="flex flex-wrap items-center gap-2">
        <p className="min-w-0 flex-1 text-sm font-semibold">{name}</p>
        {r.kind && <Badge tone="info">{KIND_LABEL[r.kind]}</Badge>}
      </div>
      {r.errorName && <p className="mt-1 text-xs text-muted-foreground">Sửa lỗi: {r.errorName}</p>}
      <div className="mt-2 flex flex-wrap gap-2">
        <Button size="sm" asChild>
          <Link to={`/run/${r.exerciseId}`} onClick={onNavigate} aria-label={`Luyện ngay: ${name}`}>
            Luyện ngay <ArrowRight />
          </Link>
        </Button>
        {r.practiceItemId && (
          <Button size="sm" variant="ghost" asChild>
            <Link
              to={practiceItemPath(r.practiceItemId)}
              onClick={onNavigate}
              aria-label={`Xem trong Bài luyện của tôi: ${name}`}
            >
              <ClipboardList /> Xem trong Bài luyện
            </Link>
          </Button>
        )}
      </div>
    </li>
  )
}

function MessageView({ m, onNavigate }: { m: ChatMessage; onNavigate: () => void }) {
  if (m.role === 'USER') {
    return (
      <li className="flex justify-end" aria-label="Câu hỏi của bạn">
        <p className="max-w-[85%] whitespace-pre-wrap rounded-2xl rounded-br-md bg-primary px-3.5 py-2 text-sm text-primary-foreground">
          {m.content}
        </p>
      </li>
    )
  }
  return (
    <li className="space-y-2" aria-label="Trả lời của trợ lý">
      <div className="max-w-[95%] rounded-2xl rounded-bl-md bg-muted px-3.5 py-2.5 text-sm leading-relaxed">
        <RichText text={m.content} />
      </div>
      {m.citations.length > 0 && (
        <div className="flex flex-wrap gap-1.5" aria-label="Nguồn">
          {m.citations.map((c) => (
            <span
              key={c.id}
              title={c.title ?? undefined}
              className="inline-flex max-w-full items-center gap-1 rounded-lg bg-info-soft px-2 py-0.5 text-xs text-info"
            >
              <BookOpen className="size-3 shrink-0" />
              <span className="truncate">
                {c.sourceType ? `${CHAT_SOURCE_LABEL[c.sourceType]}: ` : ''}
                {c.title ?? c.id}
              </span>
            </span>
          ))}
        </div>
      )}
      {m.resources.length > 0 && (
        <ul className="space-y-2" aria-label="Bài luyện gợi ý">
          {m.resources.map((r) => (
            <PracticeCard key={r.resourceId} r={r} onNavigate={onNavigate} />
          ))}
        </ul>
      )}
    </li>
  )
}

/** The chat panel: one conversation per context (a graded attempt, the personalization page or general). */
export function ChatPanel() {
  const { target, setOpen, openGeneral } = useChatStore()
  const conversation = useChatConversation(target.type, target.id)
  const send = useSendChatMessage()
  const [text, setText] = useState('')
  const bottom = useRef<HTMLDivElement>(null)
  const messages = conversation.data?.messages ?? []
  const shownId = conversation.data?.id ?? null
  // The conversation on screen, read when an answer fails: the learner may have switched to another one
  const shownIdRef = useRef(shownId)
  useEffect(() => {
    shownIdRef.current = shownId
  }, [shownId])
  // The question waiting for its answer and the last error belong to the conversation they were sent to
  const sentHere = send.variables?.conversationId === shownId
  const pending = send.isPending && sentHere ? send.variables!.text : null
  const sendError = send.isError && sentHere ? send.error : null

  useEffect(() => {
    bottom.current?.scrollIntoView?.({ block: 'end' })
  }, [messages.length, pending])

  const submit = (question: string) => {
    const q = question.trim()
    if (!q || !conversation.data || pending) return
    const conversationId = conversation.data.id
    setText('')
    send.mutate(
      { conversationId, text: q },
      {
        // Given back to type again, unless the learner has moved to another conversation
        onError: () => {
          if (shownIdRef.current === conversationId) setText(q)
        },
      },
    )
  }
  const close = () => setOpen(false)

  return (
    <section
      role="dialog"
      aria-label="Trợ lý luyện IELTS"
      className="card fixed bottom-24 right-4 z-40 flex h-[min(640px,calc(100vh-8rem))] w-[min(420px,calc(100vw-2rem))] flex-col overflow-hidden p-0 shadow-xl sm:right-6"
    >
      <header className="flex items-start gap-3 border-b px-4 py-3">
        <div className="flex size-9 shrink-0 items-center justify-center rounded-full bg-primary-soft text-primary">
          <MessagesSquare className="size-5" />
        </div>
        <div className="min-w-0 flex-1">
          <p className="font-semibold">Trợ lý luyện IELTS</p>
          <p className="truncate text-xs text-muted-foreground">
            {target.type === 'SUBMISSION'
              ? `Về bài: ${target.label ?? conversation.data?.title ?? 'bài làm của bạn'}`
              : target.type === 'PERSONALIZATION'
                ? 'Về hồ sơ cá nhân hóa của bạn'
                : 'Hỏi về IELTS và bài luyện'}
          </p>
        </div>
        {target.type !== 'GENERAL' && (
          <Button size="sm" variant="ghost" onClick={openGeneral}>
            Hỏi chung
          </Button>
        )}
        <Button size="icon" variant="ghost" onClick={close} aria-label="Đóng trợ lý">
          <X />
        </Button>
      </header>

      <div className="flex-1 overflow-y-auto px-4 py-3">
        {conversation.isLoading ? (
          <div className="space-y-3" aria-busy="true" aria-label="Đang mở cuộc trò chuyện">
            <Skeleton className="h-16" />
            <Skeleton className="h-10" />
          </div>
        ) : conversation.error ? (
          <ErrorState
            message={chatErrorMessage(conversation.error)}
            onRetry={() => conversation.refetch()}
          />
        ) : (
          <ol className="space-y-4" aria-label="Tin nhắn">
            {messages.length === 0 && !pending && (
              <li className="space-y-3 text-sm text-muted-foreground">
                <p>
                  Mình trả lời dựa trên bài làm, hồ sơ của bạn và tài liệu của hệ thống. Bạn có thể
                  bắt đầu với:
                </p>
                <div className="flex flex-col items-start gap-2">
                  {CHAT_STARTERS[target.type].map((q) => (
                    <button
                      key={q}
                      type="button"
                      onClick={() => submit(q)}
                      className="rounded-xl border px-3 py-1.5 text-left text-foreground hover:bg-muted"
                    >
                      {q}
                    </button>
                  ))}
                </div>
              </li>
            )}
            {messages.map((m) => (
              <MessageView key={m.id} m={m} onNavigate={close} />
            ))}
            {pending && (
              <>
                <MessageView
                  m={{
                    id: 'pending',
                    role: 'USER',
                    content: pending,
                    intent: null,
                    citations: [],
                    resources: [],
                    createdAt: '',
                  }}
                  onNavigate={close}
                />
                <li className="flex items-center gap-2 text-sm text-muted-foreground" role="status">
                  <Loader2 className="size-4 animate-spin" /> Trợ lý đang soạn câu trả lời…
                </li>
              </>
            )}
          </ol>
        )}
        {sendError && (
          <p role="alert" className="mt-3 rounded-xl bg-danger-soft px-3 py-2 text-sm text-danger">
            {chatErrorMessage(sendError)}
          </p>
        )}
        <div ref={bottom} />
      </div>

      <form
        className="border-t p-3"
        onSubmit={(e) => {
          e.preventDefault()
          submit(text)
        }}
      >
        <div className="flex items-end gap-2">
          <Textarea
            value={text}
            onChange={(e) => setText(e.target.value.slice(0, CHAT_MAX_CHARS))}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault()
                submit(text)
              }
            }}
            rows={2}
            placeholder="Hỏi về bài làm, kiến thức IELTS hoặc nên luyện gì…"
            aria-label="Câu hỏi cho trợ lý"
            className="min-h-0 resize-none py-2"
            disabled={!conversation.data}
          />
          <Button
            type="submit"
            size="icon"
            aria-label="Gửi câu hỏi"
            disabled={!text.trim() || !conversation.data || !!pending}
          >
            <SendHorizontal />
          </Button>
        </div>
        <p className={cn('mt-1.5 text-[11px] text-muted-foreground')}>
          Câu trả lời do AI tạo, dựa trên dữ liệu của bạn và tài liệu của hệ thống; có thể chưa
          chính xác.
        </p>
      </form>
    </section>
  )
}
