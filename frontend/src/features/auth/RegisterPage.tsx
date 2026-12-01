import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Clock3, GraduationCap, Presentation } from 'lucide-react'
import { z } from 'zod'
import { Button } from '@/components/ui/button'
import { Field, Input } from '@/components/ui/input'
import { api, errorMessage } from '@/lib/api'
import { cn } from '@/lib/utils'
import { useAuthStore } from '@/stores/auth'
import { AuthShell } from './AuthShell'

// Same rules as the backend (PasswordPolicy), so most mistakes are caught before sending.
const schema = z
  .object({
    role: z.enum(['STUDENT', 'TEACHER']),
    fullName: z.string().trim().min(2, 'Vui lòng nhập họ tên').max(255),
    username: z
      .string()
      .trim()
      .toLowerCase()
      .regex(/^[a-z0-9_.]{3,50}$/, '3–50 ký tự: chữ thường, số, dấu "_" hoặc "."'),
    email: z.string().trim().min(1, 'Vui lòng nhập email').email('Email không hợp lệ').max(255),
    password: z
      .string()
      .min(8, 'Mật khẩu tối thiểu 8 ký tự')
      .max(72, 'Mật khẩu tối đa 72 ký tự')
      .regex(/\p{L}/u, 'Mật khẩu cần ít nhất một chữ cái')
      .regex(/\d/, 'Mật khẩu cần ít nhất một chữ số'),
    confirm: z.string(),
  })
  .refine((v) => v.password === v.confirm, {
    path: ['confirm'],
    message: 'Mật khẩu nhập lại không khớp',
  })
type FormValues = z.infer<typeof schema>

const ROLES = [
  { value: 'STUDENT', label: 'Học viên', hint: 'Vào học ngay', icon: GraduationCap },
  { value: 'TEACHER', label: 'Giảng viên', hint: 'Cần quản trị viên duyệt', icon: Presentation },
] as const

export function RegisterPage() {
  const setAuth = useAuthStore((s) => s.setAuth)
  const navigate = useNavigate()
  const [pendingTeacher, setPendingTeacher] = useState<string | null>(null)
  const {
    register,
    handleSubmit,
    watch,
    formState: { errors },
  } = useForm<FormValues>({ resolver: zodResolver(schema), defaultValues: { role: 'STUDENT' } })
  const role = watch('role')

  const signup = useMutation({
    mutationFn: api.register,
    onSuccess: ({ accessToken, user }) => {
      // FR-1.02: a teacher gets no token until an admin approves the account
      if (!accessToken) {
        setPendingTeacher(user.username ?? user.fullName)
        return
      }
      setAuth(accessToken, user)
      navigate('/', { replace: true })
    },
  })

  if (pendingTeacher) {
    return (
      <AuthShell title="Đăng ký thành công" subtitle="Tài khoản giảng viên đang chờ duyệt.">
        <div className="space-y-4 rounded-2xl border bg-surface p-5 text-sm">
          <Clock3 className="size-8 text-primary" aria-hidden />
          <p>
            Tài khoản <span className="font-semibold">@{pendingTeacher}</span> đã được tạo. Bạn có
            thể đăng nhập sau khi quản trị viên phê duyệt.
          </p>
          <Button className="w-full" onClick={() => navigate('/login', { replace: true })}>
            Về trang đăng nhập
          </Button>
        </div>
      </AuthShell>
    )
  }

  return (
    <AuthShell title="Tạo tài khoản" subtitle="Bắt đầu luyện IELTS ngay hôm nay.">
      <form
        onSubmit={handleSubmit(({ role, fullName, username, email, password }) =>
          signup.mutate({ role, fullName, username, password, email }),
        )}
        className="space-y-4"
        noValidate
      >
        <fieldset className="space-y-1.5">
          <legend className="text-sm font-medium">Bạn là</legend>
          <div className="grid grid-cols-2 gap-2">
            {ROLES.map(({ value, label, hint, icon: Icon }) => (
              <label
                key={value}
                className={cn(
                  'flex cursor-pointer items-start gap-2.5 rounded-xl border px-3 py-2.5 text-sm transition-colors',
                  role === value ? 'border-primary bg-primary/5' : 'hover:bg-muted',
                )}
              >
                <input type="radio" value={value} className="sr-only" {...register('role')} />
                <Icon className="mt-0.5 size-4 shrink-0 text-primary" aria-hidden />
                <span>
                  <span className="block font-semibold">{label}</span>
                  <span className="block text-xs text-muted-foreground">{hint}</span>
                </span>
              </label>
            ))}
          </div>
        </fieldset>
        <Field label="Họ và tên" htmlFor="fullName" error={errors.fullName?.message}>
          <Input
            id="fullName"
            autoComplete="name"
            aria-invalid={!!errors.fullName}
            {...register('fullName')}
          />
        </Field>
        <Field label="Tên đăng nhập" htmlFor="username" error={errors.username?.message}>
          <Input
            id="username"
            autoComplete="username"
            autoCapitalize="none"
            spellCheck={false}
            placeholder="vd: nguyen_an"
            aria-invalid={!!errors.username}
            {...register('username')}
          />
        </Field>
        <Field label="Email" htmlFor="email" error={errors.email?.message}>
          <Input
            id="email"
            type="email"
            autoComplete="email"
            aria-invalid={!!errors.email}
            {...register('email')}
          />
        </Field>
        <Field label="Mật khẩu" htmlFor="password" error={errors.password?.message}>
          <Input
            id="password"
            type="password"
            autoComplete="new-password"
            aria-invalid={!!errors.password}
            {...register('password')}
          />
        </Field>
        <Field label="Nhập lại mật khẩu" htmlFor="confirm" error={errors.confirm?.message}>
          <Input
            id="confirm"
            type="password"
            autoComplete="new-password"
            aria-invalid={!!errors.confirm}
            {...register('confirm')}
          />
        </Field>
        {signup.error && (
          <p role="alert" className="rounded-xl bg-danger-soft px-3 py-2 text-sm text-danger">
            {errorMessage(signup.error)}
          </p>
        )}
        <Button type="submit" className="w-full" loading={signup.isPending}>
          Đăng ký
        </Button>
      </form>

      <p className="mt-6 text-center text-sm text-muted-foreground">
        Đã có tài khoản?{' '}
        <Link to="/login" className="font-semibold text-primary hover:underline">
          Đăng nhập
        </Link>
      </p>
    </AuthShell>
  )
}
