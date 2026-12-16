import { Layers } from 'lucide-react'
import { CoursePageHeader } from '@/layouts/CourseLayout'
import { useCourseContext } from '@/layouts/courseContext'
import { EmptyState, ErrorState, Skeleton } from '@/components/ui/states'
import { ProgressBanner } from '@/features/learning/ProgressBanner'
import { errorMessage } from '@/lib/api'
import { useSectionFlashcardDecks } from '@/lib/queries'
import { FlashcardDeckCard } from './FlashcardDeckCard'

export function SectionFlashcardsPage() {
  const { section } = useCourseContext()
  const { data, isLoading, error, refetch } = useSectionFlashcardDecks(section.id)

  if (error) return <ErrorState message={errorMessage(error)} onRetry={() => refetch()} />

  const decks = data ?? []
  const countableDecks = decks.filter((d) => d.cardCount > 0)
  const completedCount = countableDecks.filter((d) => d.completed).length
  const inProgressCount = countableDecks.filter((d) => !d.completed && d.learnedCards > 0).length

  return (
    <div className="space-y-8">
      <CoursePageHeader title="Vocabulary theo giai đoạn" />

      {!isLoading && countableDecks.length > 0 && (
        <ProgressBanner
          done={completedCount}
          inProgress={inProgressCount}
          total={countableDecks.length}
          noun="bộ thẻ"
        />
      )}

      {isLoading ? (
        <div className="grid gap-4 md:grid-cols-2">
          <Skeleton className="h-40" />
          <Skeleton className="h-40" />
        </div>
      ) : decks.length === 0 ? (
        <EmptyState
          icon={Layers}
          title="Giai đoạn này chưa có bộ Flashcard nào."
          description="Khi giáo viên thêm từ vựng cho bài học, các bộ thẻ ôn tập sẽ hiển thị tại đây."
        />
      ) : (
        <div className="grid gap-4 md:grid-cols-2">
          {decks.map((deck) => (
            <FlashcardDeckCard key={deck.id} deck={deck} />
          ))}
        </div>
      )}
    </div>
  )
}

