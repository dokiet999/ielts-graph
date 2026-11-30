import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

export function FlipFlashcard({
  flipped,
  onToggle,
  front,
  back,
  className,
}: {
  flipped: boolean
  onToggle: () => void
  front: ReactNode
  back: ReactNode
  className?: string
}) {
  return (
    <div className="flashcard-scene">
      <div
        role="button"
        tabIndex={0}
        aria-pressed={flipped}
        aria-label={flipped ? 'Mặt sau thẻ ghi nhớ, nhấn để lật lại' : 'Mặt trước thẻ ghi nhớ, nhấn để lật'}
        onClick={onToggle}
        onKeyDown={(e) => {
          if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault()
            onToggle()
          }
        }}
        className={cn(
          'flashcard-inner cursor-pointer select-none focus:outline-none focus-visible:ring-2 focus-visible:ring-primary/40 rounded-2xl',
          flipped && 'is-flipped',
        )}
      >
        <div
          aria-hidden={flipped}
          className={cn(
            'flashcard-face card flex min-h-[340px] flex-col justify-between p-6 shadow-sm transition-shadow hover:shadow-md sm:p-8',
            flipped && 'pointer-events-none',
            className,
          )}
        >
          {front}
        </div>
        <div
          aria-hidden={!flipped}
          className={cn(
            'flashcard-face flashcard-face-back card flex min-h-[340px] flex-col justify-between p-6 shadow-sm transition-shadow hover:shadow-md sm:p-8',
            !flipped && 'pointer-events-none',
            className,
          )}
        >
          {back}
        </div>
      </div>
    </div>
  )
}
