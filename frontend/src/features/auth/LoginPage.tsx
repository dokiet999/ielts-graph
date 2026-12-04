import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import axios from 'axios'
import { z } from 'zod'
import { Button } from '@/components/ui/button'
import { Field, Input } from '@/components/ui/input'
import { api, errorMessage } from '@/lib/api'
import { homePathForRole } from '@/lib/moderation'
import { useAuthStore } from '@/stores/auth'
import { AuthShell } from './AuthShell'

const schema = z.object({
  username: z.string().trim().min(1, 'Vui lòng nhập tên đăng nhập'),
  password: z.string().min(1, 'Vui lòng nhập mật khẩu'),
})
type FormValues = z.infer<typeof schema>

// Seeded accounts (migration V4 and the mock API use the same ones). Only offered in dev builds.
const DEMO_PASSWORD = 'Demo@123'
const DEMO_ACCOUNTS = [
  { label: 'Học viên', username: 'student_enrolled' },
  { label: 'Giảng viên', username: 'teacher_demo' },
  { label: 'Quản trị viên', username: 'admin_demo' },
] as const

function loginErrorMessage(error: unknown) {
  if (axios.isAxiosError(error)) {
    const code = (error.response?.data as { code?: string } | undefined)?.code
    if (code === 'UNAUTHORIZED') return 'Tên đăng nhập hoặc mật khẩu không đúng.'
  }
  return errorMessage(error)
}

export function LoginPage() {
  const setAuth = useAuthStore((s) => s.setAuth)
  const navigate = useNavigate()
  const from = (useLocation().state as { from?: string } | null)?.from ?? '/'
  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors },
  } = useForm<FormValues>({ resolver: zodResolver(schema) })

  const login = useMutation({
    mutationFn: api.login,
    onSuccess: ({ accessToken, user }) => {
      if (!accessToken) return
      setAuth(accessToken, user)
      const roleHome = homePathForRole(user.role)
      const canUseFrom =
        from &&
        from !== '/' &&
        (user.role === 'ADMIN'
          ? from.startsWith('/admin')
          : user.role === 'TEACHER'
            ? from.startsWith('/teacher')
            : !from.startsWith('/admin') && !from.startsWith('/teacher'))
      navigate(canUseFrom ? from : roleHome, { replace: true })
    },
  })

  return (
    <AuthShell
      title="Đăng nhập"
      subtitle="Chào mừng bạn quay lại! Tiếp tục hành trình IELTS của bạn."
    >
      <form
        onSubmit={handleSubmit((v) => login.mutate({ username: v.username, password: v.password }))}
        className="space-y-4"
        noValidate
      >
        <Field label="Tên đăng nhập" htmlFor="username" error={errors.username?.message}>
          <Input
            id="username"
            type="text"
            autoComplete="username"
            autoCapitalize="none"
            spellCheck={false}
            placeholder="vd: student_enrolled"
            aria-invalid={!!errors.username}
            {...register('username')}
          />
        </Field>
        <Field label="Mật khẩu" htmlFor="password" error={errors.password?.message}>
          <Input
            id="password"
            type="password"
            autoComplete="current-password"
            placeholder="••••••••"
            aria-invalid={!!errors.password}
            {...register('password')}
          />
        </Field>
        {login.error && (
          <p role="alert" className="rounded-xl bg-danger-soft px-3 py-2 text-sm text-danger">
            {loginErrorMessage(login.error)}
          </p>
        )}
        <Button type="submit" className="w-full" loading={login.isPending}>
          Đăng nhập
        </Button>
      </form>

      {import.meta.env.DEV && (
        <div className="mt-4 space-y-2">
          <p className="text-xs font-medium text-muted-foreground">Tài khoản demo (bấm để điền):</p>
          <div className="grid grid-cols-3 gap-2">
            {DEMO_ACCOUNTS.map((item) => (
              <button
                key={item.label}
                type="button"
                className="rounded-xl border border-dashed px-2.5 py-2 text-left text-xs text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
                onClick={() => {
                  setValue('username', item.username)
                  setValue('password', DEMO_PASSWORD)
                }}
              >
                <span className="block font-semibold text-foreground">{item.label}</span>
                <span className="mt-0.5 block truncate">{item.username}</span>
              </button>
            ))}
          </div>
        </div>
      )}

      <p className="mt-6 text-center text-sm text-muted-foreground">
        Chưa có tài khoản?{' '}
        <Link to="/register" className="font-semibold text-primary hover:underline">
          Đăng ký
        </Link>
      </p>
    </AuthShell>
  )
}
