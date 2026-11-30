import { Link } from 'react-router-dom'
import {
  ArrowRight,
  CheckCircle2,
  Circle,
  CornerDownRight,
  Layers,
  Loader,
  Sparkles,
} from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import type { FlashcardDeckSummary } from '@/lib/types'
import { percent } from '@/lib/utils'

type DeckStatus = 'done' | 'in-progress' | 'todo'

const ICON: Record<DeckStatus, JSX.Element> = {
  done: <CheckCircle2 className="size-5 fill-success text-white" aria-label="Đã hoàn thành" />,
  'in-progress': <Loader className="size-5 text-info" aria-label="Đang học" />,
  todo: <Circle className="size-5 text-muted-foreground/60" aria-label="Chưa học" />,
}

export function FlashcardDeckCard({ deck }: { deck: FlashcardDeckSummary }) {
  const pct = percent(deck.learnedCards, deck.cardCount)
  const status: DeckStatus = deck.completed
    ? 'done'
    : deck.learnedCards > 0
      ? 'in-progress'
      : 'todo'
  const subtitle = [deck.courseTitle, deck.lessonTitle].filter(Boolean).join(' · ')

  return (
    <Link
      to={`/vocabulary/${deck.id}`}
      className="card group flex flex-col gap-2 p-5 transition-shadow hover:shadow-md"
    >
      <div className="flex items-center gap-2 text-sm text-muted-foreground">
        {ICON[status]}
        <span>{deck.topicTag || 'Vocabulary'}</span>
        <span>·</span>
        <span>{deck.deckType === 'PERSONAL' ? 'Bộ từ cá nhân' : 'Flashcard'}</span>
      </div>

      <p className="font-medium leading-snug group-hover:text-primary">{deck.title}</p>

      {subtitle && (
        <p className="flex items-center gap-1.5 text-sm text-muted-foreground">
          <CornerDownRight className="size-4 shrink-0" /> {subtitle}
        </p>
      )}

      <div className="mt-auto flex flex-wrap items-center gap-2 pt-2">
        {status === 'done' && (
          <Badge tone="success">
            Đã thuộc {deck.learnedCards}/{deck.cardCount} từ ({pct}%)
          </Badge>
        )}
        {status === 'in-progress' && (
          <>
            <Badge tone="info">
              Đang học {deck.learnedCards}/{deck.cardCount} từ ({pct}%)
            </Badge>
            <Badge tone="primary" className="font-semibold">
              Vào học tiếp <ArrowRight className="size-3.5" />
            </Badge>
          </>
        )}
        {status === 'todo' && (
          <Badge>
            <Layers /> {deck.cardCount} từ vựng
          </Badge>
        )}
        {deck.dueCards > 0 && <Badge tone="warning">{deck.dueCards} thẻ cần ôn</Badge>}
        {deck.aiGenerated && (
          <Badge tone="primary">
            <Sparkles /> AI
          </Badge>
        )}
      </div>
    </Link>
  )
}
