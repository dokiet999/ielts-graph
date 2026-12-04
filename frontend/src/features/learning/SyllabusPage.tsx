import { CoursePageHeader } from '@/layouts/CourseLayout'
import { useCourseContext } from '@/layouts/courseContext'
import { EmptyState } from '@/components/ui/states'
import { ChapterCurriculumAccordion } from './ChapterCurriculumAccordion'

export function SyllabusPage() {
  const { course, section } = useCourseContext()

  return (
    <div>
      <CoursePageHeader title="Bài học" />
      {course.sections.length === 0 ? (
        <EmptyState title="Khóa học này chưa có chương học nào." />
      ) : (
        <ChapterCurriculumAccordion course={course} activeSectionId={section.id} />
      )}
    </div>
  )
}
