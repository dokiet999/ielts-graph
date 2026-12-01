import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { CheckCircle2 } from 'lucide-react'
import { z } from 'zod'
import { Button } from '@/components/ui/button'
import { Field, Input } from '@/components/ui/input'
import { api, errorMessage } from '@/lib/api'
import { useAuthStore } from '@/stores/auth'

// Same rules as the backend (PasswordPolicy).
const schema = z
  .object({
    currentPassword: z.string().min(1, 'Vui lòng nhập mật khẩu hiện tại'),
    newPassword: z
      .string()
      .min(8, 'Mật khẩu tối thiểu 8 ký tự')
      .max(72, 'Mật khẩu tối đa 72 ký tự')
      .regex(/\p{L}/u, 'Mật khẩu cần ít nhất một chữ cái')
      .regex(/\d/, 'Mật khẩu cần ít nhất một chữ số'),
    confirm: z.string(),
  })
  .refine((v) => v.newPassword === v.confirm, {
    path: ['confirm'],
    message: 'Mật khẩu nhập lại không khớp',
  })
type FormValues = z.infer<typeof schema>

/** UC04: the other devices are signed out; this one keeps working with the new token. */
export function ChangePasswordCard() {
  const setAuth = useAuthStore((s) => s.setAuth)
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<FormValues>({ resolver: zodResolver(schema) })

  const change = useMutation({
    mutationFn: api.changePassword,
    onSuccess: ({ accessToken, user }) => {
      if (accessToken) setAuth(accessToken, user)
      reset()
    },
  })

  return (
    <form
      onSubmit={handleSubmit(({ currentPassword, newPassword }) =>
        change.mutate({ currentPassword, newPassword }),
      )}
      className="card mt-6 space-y-5 p-6"
      noValidate
      aria-labelledby="change-password-title"
    >
      <div>
        <h2 id="change-password-title" className="font-semibold">
          Đổi mật khẩu
        </h2>
        <p className="text-sm text-muted-foreground">
          Sau khi đổi, các thiết bị khác sẽ phải đăng nhập lại.
        </p>
      </div>
      <Field
        label="Mật khẩu hiện tại"
        htmlFor="currentPassword"
        error={errors.currentPassword?.message}
      >
        <Input
          id="currentPassword"
          type="password"
          autoComplete="current-password"
          aria-invalid={!!errors.currentPassword}
          {...register('currentPassword')}
        />
      </Field>
      <Field label="Mật khẩu mới" htmlFor="newPassword" error={errors.newPassword?.message}>
        <Input
          id="newPassword"
          type="password"
          autoComplete="new-password"
          aria-invalid={!!errors.newPassword}
          {...register('newPassword')}
        />
      </Field>
      <Field
        label="Nhập lại mật khẩu mới"
        htmlFor="confirmPassword"
        error={errors.confirm?.message}
      >
        <Input
          id="confirmPassword"
          type="password"
          autoComplete="new-password"
          aria-invalid={!!errors.confirm}
          {...register('confirm')}
        />
      </Field>
      {change.error && (
        <p role="alert" className="text-sm text-danger">
          {errorMessage(change.error)}
        </p>
      )}
      <div className="flex items-center justify-end gap-3">
        {change.isSuccess && (
          <span className="flex items-center gap-1.5 text-sm text-success">
            <CheckCircle2 className="size-4" /> Đã đổi mật khẩu
          </span>
        )}
        <Button type="submit" loading={change.isPending}>
          Đổi mật khẩu
        </Button>
      </div>
    </form>
  )
}
