import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent } from '@/components/ui/dialog'
import { Field, Input, Textarea } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { errorMessage } from '@/lib/api'
import { useCreateSectionFinalTest, useUpdateExercise } from '@/lib/queries'
import type {
  AdminSectionItem,
  SkillType,
  TeacherExerciseDetail,
  TeacherExerciseSummary,
} from '@/lib/types'
import { SKILL_LABEL } from '@/lib/utils'

const SKILLS: SkillType[] = ['READING', 'LISTENING', 'WRITING', 'SPEAKING']

const DEFAULT_MINUTES_BY_SKILL: Record<SkillType, string> = {
  SPEAKING: '3',
  WRITING: '40',
  LISTENING: '15',
  READING: '20',
}

const schema = z.object({
  title: z.string().trim().min(1, 'Vui lòng nhập tên bài Final Test').max(512),
  skillType: z.enum(['READING', 'LISTENING', 'WRITING', 'SPEAKING']),
  timeLimitMinutes: z
    .string()
    .trim()
    .refine(
      (v) => /^\d+$/.test(v) && Number(v) > 0,
      'Thời gian làm bài phải là số phút nguyên dương',
    ),
  maxAttempts: z
    .string()
    .trim()
    .refine((v) => /^\d+$/.test(v) && Number(v) >= 1, 'Số lần làm tối thiểu là 1'),
  passingScore: z
    .string()
    .trim()
    .refine((v) => !Number.isNaN(Number(v)) && Number(v) >= 0, 'Điểm đạt không được âm'),
  audioUrl: z.string().trim().max(512, 'URL tối đa 512 ký tự').optional(),
  instruction: z.string().trim().max(5000).optional(),
})

type FormValues = z.infer<typeof schema>

function defaultContentForSkill(skill: SkillType): Record<string, unknown> {
  switch (skill) {
    case 'READING':
      return {
        passageTitle: '',
        subtitle: '',
        paragraphs: [{ label: 'A', text: '' }],
      }
    case 'LISTENING':
      return {
        sectionTitle: 'Section 1',
        transcript: [],
      }
    case 'WRITING':
      return { task: 'QT_W2_DISCUSSION' }
    case 'SPEAKING':
      return { part: 'QT_S_PART2', prompt: '' }
  }
}

export function FinalTestFormDialog({
  section,
  exercise,
  defaultSkill,
  open,
  onOpenChange,
  onCreated,
}: {
  section: AdminSectionItem | null
  exercise?: TeacherExerciseSummary | null
  defaultSkill?: SkillType | null
  open: boolean
  onOpenChange: (open: boolean) => void
  onCreated?: (created: TeacherExerciseDetail) => void
}) {
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      {open && section && (
        <FinalTestFormBody
          key={exercise?.id ?? `create-ft-${section.id}`}
          section={section}
          exercise={exercise ?? null}
          defaultSkill={defaultSkill ?? 'SPEAKING'}
          onClose={() => onOpenChange(false)}
          onCreated={onCreated}
        />
      )}
    </Dialog>
  )
}

function FinalTestFormBody({
  section,
  exercise,
  defaultSkill,
  onClose,
  onCreated,
}: {
  section: AdminSectionItem
  exercise: TeacherExerciseSummary | null
  defaultSkill: SkillType
  onClose: () => void
  onCreated?: (created: TeacherExerciseDetail) => void
}) {
  const isEdit = !!exercise
  const hasSubmissions = (exercise?.submissionCount ?? 0) > 0
  const createFinalTest = useCreateSectionFinalTest()
  const updateExercise = useUpdateExercise()
  const mutation = isEdit ? updateExercise : createFinalTest

  const initialSkill = exercise?.skillType ?? defaultSkill
  const {
    register,
    watch,
    setValue,
    handleSubmit,
    formState: { errors },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      title: exercise?.title ?? '',
      skillType: initialSkill,
      timeLimitMinutes:
        exercise?.timeLimit && exercise.timeLimit > 0
          ? String(Math.ceil(exercise.timeLimit / 60))
          : DEFAULT_MINUTES_BY_SKILL[initialSkill],
      maxAttempts: String(exercise?.maxAttempts ?? 1),
      passingScore: String(exercise?.passingScore ?? 6),
      audioUrl: exercise?.audioUrl ?? '',
      instruction: exercise?.instruction ?? '',
    },
  })

  const selectedSkill = watch('skillType')

  const onSubmit = (values: FormValues) => {
    const timeLimit = Number(values.timeLimitMinutes) * 60
    const body = {
      title: values.title.trim(),
      skillType: values.skillType,
      exerciseType: 'FINAL_TEST' as const,
      timeLimit,
      maxAttempts: Number(values.maxAttempts),
      passingScore: Number(values.passingScore),
      ordering: exercise?.ordering ?? 1,
      audioUrl: values.audioUrl?.trim() || undefined,
      instruction: values.instruction?.trim() || undefined,
      content: isEdit ? undefined : defaultContentForSkill(values.skillType),
    }

    if (isEdit && exercise) {
      updateExercise.mutate(
        { id: exercise.id, body },
        { onSuccess: () => onClose() },
      )
      return
    }

    createFinalTest.mutate(
      { sectionId: section.id, body },
      {
        onSuccess: (created) => {
          onClose()
          onCreated?.(created)
        },
      },
    )
  }

  return (
    <DialogContent
      title={isEdit ? 'Chỉnh sửa Final Test' : `Tạo Final Test · Chương ${section.ordering}`}
      description={
        isEdit
          ? `Cập nhật thông tin bài kiểm tra cuối chương "${section.title}".`
          : `Bài kiểm tra cuối chương riêng cho "${section.title}". Mỗi chương có tối đa 1 bài Final Test.`
      }
      className="max-w-xl"
    >
      <form onSubmit={handleSubmit(onSubmit)} className="mt-4 space-y-4" noValidate>
        <Field label="Tên bài Final Test" htmlFor="ft-title" error={errors.title?.message}>
          <Input
            id="ft-title"
            placeholder="VD: Speaking Final Test - Chương 1"
            {...register('title')}
          />
        </Field>

        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Kỹ năng" htmlFor="ft-skill" error={errors.skillType?.message}>
            <Select
              id="ft-skill"
              disabled={hasSubmissions}
              {...register('skillType', {
                onChange: (e) => {
                  if (!isEdit) {
                    const nextSkill = e.target.value as SkillType
                    setValue('timeLimitMinutes', DEFAULT_MINUTES_BY_SKILL[nextSkill])
                  }
                },
              })}
            >
              {SKILLS.map((sk) => (
                <option key={sk} value={sk}>
                  {SKILL_LABEL[sk]}
                </option>
              ))}
            </Select>
          </Field>

          <Field
            label="Thời gian làm bài (phút)"
            htmlFor="ft-time"
            error={errors.timeLimitMinutes?.message}
          >
            <Input
              id="ft-time"
              type="number"
              min={1}
              {...register('timeLimitMinutes')}
            />
          </Field>
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <Field
            label="Số lượt làm tối đa"
            htmlFor="ft-attempts"
            error={errors.maxAttempts?.message}
          >
            <Input id="ft-attempts" type="number" min={1} {...register('maxAttempts')} />
          </Field>

          <Field
            label="Điểm đạt (Band)"
            htmlFor="ft-passing"
            error={errors.passingScore?.message}
          >
            <Input id="ft-passing" type="number" min={0} step={0.5} {...register('passingScore')} />
          </Field>
        </div>

        {selectedSkill === 'LISTENING' && (
          <Field label="URL Audio (Listening)" htmlFor="ft-audio" error={errors.audioUrl?.message}>
            <Input
              id="ft-audio"
              placeholder="https://... hoặc /static/audio/..."
              {...register('audioUrl')}
            />
          </Field>
        )}

        <Field
          label="Hướng dẫn làm bài (tùy chọn)"
          htmlFor="ft-instruction"
          error={errors.instruction?.message}
        >
          <Textarea
            id="ft-instruction"
            rows={3}
            placeholder="Nhập yêu cầu hoặc hướng dẫn cho bài Final Test..."
            {...register('instruction')}
          />
        </Field>

        {hasSubmissions && (
          <p className="rounded-xl bg-warning-soft px-3.5 py-2.5 text-xs text-warning">
            Bài Final Test đã có học viên nộp bài nên không thể đổi kỹ năng.
          </p>
        )}

        {mutation.error && (
          <p role="alert" className="rounded-xl bg-danger-soft px-3.5 py-2.5 text-sm text-danger">
            {errorMessage(mutation.error)}
          </p>
        )}

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" onClick={onClose}>
            Hủy
          </Button>
          <Button type="submit" loading={mutation.isPending}>
            {isEdit ? 'Lưu thay đổi' : 'Tạo & soạn câu hỏi'}
          </Button>
        </div>
      </form>
    </DialogContent>
  )
}
