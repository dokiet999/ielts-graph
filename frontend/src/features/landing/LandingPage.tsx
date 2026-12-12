import type { MouseEvent, ReactNode } from 'react'
import { Link } from 'react-router-dom'
import {
  ArrowRight,
  BookOpen,
  BookOpenCheck,
  Check,
  ClipboardList,
  Compass,
  FileText,
  GraduationCap,
  Headphones,
  History,
  House,
  Layers,
  LineChart,
  Mic,
  PenLine,
  Route,
  SearchCheck,
  Sparkles,
  Target,
  UserRound,
  Users,
} from 'lucide-react'
import { Logo, LogoMark } from '@/components/Logo'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'

const SECTIONS = [
  { id: 'gioi-thieu', label: 'Giới thiệu' },
  { id: 'ly-do', label: 'Lý do phát triển' },
  { id: 'tinh-nang', label: 'Tính năng' },
  { id: 'gia-tri', label: 'Giá trị mang lại' },
]

const REASONS = [
  {
    icon: Compass,
    problem: 'Tự học thiếu lộ trình',
    answer:
      'Khóa học chia theo band, mỗi chặng có bài học, bài luyện và đề thi thử để biết mình đang ở đâu.',
  },
  {
    icon: PenLine,
    problem: 'Writing và Speaking khó được chấm kịp thời',
    answer: 'AI chấm ngay sau khi nộp: band từng tiêu chí, lỗi trích từ chính bài làm và cách sửa.',
  },
  {
    icon: SearchCheck,
    problem: 'Không rõ điểm yếu nằm ở đâu',
    answer:
      'Đồ thị kiến thức nối các lỗi với kỹ năng liên quan, từ đó gợi ý đúng bài cần luyện trước.',
  },
]

const FEATURES = [
  {
    icon: GraduationCap,
    title: 'Khóa học theo band',
    text: 'Lộ trình từ nền tảng đến band mục tiêu, gồm bài học, bài luyện và bài kiểm tra cuối chặng.',
  },
  {
    icon: BookOpenCheck,
    title: 'Reading & Listening',
    text: 'Làm bài đúng định dạng đề thi, có highlight, ghi chú, tra nghĩa và xem lại đáp án.',
  },
  {
    icon: FileText,
    title: 'Chấm Writing bằng AI',
    text: 'Band 4 tiêu chí cho Task 1 và Task 2, chỉ ra lỗi cụ thể và gợi ý câu hay hơn.',
  },
  {
    icon: Mic,
    title: 'Luyện nói với AI',
    text: 'Hội thoại theo tình huống hoặc nói tự do, có nhận xét phát âm, từ vựng và độ trôi chảy.',
  },
  {
    icon: Layers,
    title: 'Vocabulary',
    text: 'Bộ thẻ từ theo bài học, ôn lại đúng lúc sắp quên để nhớ lâu.',
  },
  {
    icon: Sparkles,
    title: 'Cá nhân hóa',
    text: 'Chẩn đoán điểm nghẽn sau mỗi bài và đề xuất bài luyện phù hợp với band mục tiêu.',
  },
]

const VALUES = [
  {
    icon: Target,
    who: 'Với học viên',
    points: [
      'Biết rõ band hiện tại và cần nâng tiêu chí nào để đạt mục tiêu',
      'Được chấm và sửa bài Writing, Speaking ngay, không phải chờ',
      'Luyện đúng chỗ yếu thay vì làm tràn lan',
      'Theo dõi tiến bộ qua lịch sử làm bài',
    ],
  },
  {
    icon: Users,
    who: 'Với giáo viên',
    points: [
      'Xem tiến độ và điểm yếu của từng học viên trong khóa',
      'Xem lại và điều chỉnh bài chấm của AI khi cần',
      'Soạn bài luyện và bộ từ vựng cho từng bài học',
      'Dành thời gian cho phần cần người dạy nhất',
    ],
  },
]

function scrollToSection(e: MouseEvent<HTMLAnchorElement>, id: string) {
  const target = document.getElementById(id)
  if (!target) return
  e.preventDefault()
  target.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function SectionTitle({ eyebrow, title, text }: { eyebrow: string; title: string; text?: string }) {
  return (
    <div className="mx-auto max-w-2xl text-center">
      <p className="text-sm font-semibold uppercase tracking-wider text-primary">{eyebrow}</p>
      <h2 className="mt-2 text-3xl font-bold tracking-tight sm:text-4xl">{title}</h2>
      {text && <p className="mt-4 leading-relaxed text-muted-foreground">{text}</p>}
    </div>
  )
}

function Section({
  id,
  className,
  children,
}: {
  id: string
  className?: string
  children: ReactNode
}) {
  return (
    <section id={id} className={cn('scroll-mt-20 px-4 py-20 sm:px-6', className)}>
      <div className="mx-auto max-w-6xl">{children}</div>
    </section>
  )
}

/** A drawing of the learner's home screen, not a screenshot: it only shows what the platform looks like. */
function AppPreview() {
  const nav = [
    { icon: House, label: 'Trang chủ', active: true },
    { icon: BookOpen, label: 'Khóa học' },
    { icon: Mic, label: 'Luyện nói AI' },
    { icon: Layers, label: 'Vocabulary' },
    { icon: History, label: 'Lịch sử làm bài' },
    { icon: Sparkles, label: 'Cá nhân hóa' },
    { icon: ClipboardList, label: 'Bài luyện của tôi' },
    { icon: UserRound, label: 'Hồ sơ' },
  ]
  const bands = [
    { k: 'TR', v: 6 },
    { k: 'CC', v: 6 },
    { k: 'LR', v: 7 },
    { k: 'GRA', v: 6 },
  ]
  return (
    <div
      role="img"
      aria-label="Minh họa màn hình học của IELTS Graph"
      className="relative mx-auto max-w-5xl rounded-2xl border bg-surface p-1.5 shadow-2xl shadow-primary/10"
    >
      <div className="overflow-hidden rounded-xl border bg-background" aria-hidden>
        <div className="flex items-center justify-between border-b bg-surface px-4 py-2.5">
          <div className="flex items-center gap-2">
            <LogoMark className="size-6" />
            <span className="text-xs font-bold">IELTS Graph</span>
          </div>
          <div className="flex items-center gap-2">
            <span className="h-6 w-24 rounded-lg bg-muted" />
            <span className="flex size-7 items-center justify-center rounded-full bg-primary-soft text-[10px] font-bold text-primary">
              HN
            </span>
          </div>
        </div>
        <div className="flex">
          <div className="hidden w-44 shrink-0 space-y-0.5 border-r bg-surface p-2.5 md:block">
            {nav.map(({ icon: Icon, label, active }) => (
              <div
                key={label}
                className={cn(
                  'flex items-center gap-2 rounded-lg px-2.5 py-1.5 text-[11px] font-medium',
                  active ? 'bg-primary-soft text-primary' : 'text-muted-foreground',
                )}
              >
                <Icon className="size-3.5" />
                {label}
              </div>
            ))}
          </div>
          <div className="grid flex-1 gap-3 p-4 text-left sm:grid-cols-3">
            <div className="space-y-3 sm:col-span-2">
              <p className="text-[10px] font-semibold uppercase tracking-wider text-muted-foreground">
                Quá trình học của bạn
              </p>
              <div className="rounded-xl border bg-surface p-3">
                <div className="flex items-center gap-2.5">
                  <span className="flex size-8 items-center justify-center rounded-lg bg-info-soft text-info">
                    <BookOpen className="size-4" />
                  </span>
                  <div>
                    <p className="text-xs font-semibold">IELTS Foundation → Band 6.5</p>
                    <p className="text-[10px] text-muted-foreground">Chặng 3/6 · Writing Task 2</p>
                  </div>
                </div>
                <div className="mt-3 h-1.5 overflow-hidden rounded-full bg-muted">
                  <div className="h-full w-[58%] rounded-full bg-primary" />
                </div>
                <div className="mt-2 flex flex-wrap gap-1.5">
                  {['Reading 6.5', 'Listening 6.0', 'Speaking 5.5'].map((t) => (
                    <span
                      key={t}
                      className="rounded-md bg-muted px-1.5 py-0.5 text-[10px] font-medium"
                    >
                      {t}
                    </span>
                  ))}
                </div>
              </div>
              <div className="rounded-xl border bg-surface p-3">
                <div className="flex items-center justify-between">
                  <p className="text-xs font-semibold">Kết quả Writing Task 2</p>
                  <span className="rounded-md bg-success-soft px-1.5 py-0.5 text-[10px] font-semibold text-success">
                    Band 6.5
                  </span>
                </div>
                <div className="mt-2.5 grid grid-cols-4 gap-1.5">
                  {bands.map((b) => (
                    <div key={b.k} className="rounded-lg bg-muted px-2 py-1.5 text-center">
                      <p className="text-[9px] font-medium text-muted-foreground">{b.k}</p>
                      <p className="text-sm font-bold">{b.v}</p>
                    </div>
                  ))}
                </div>
                <p className="mt-2.5 rounded-lg bg-warning-soft px-2 py-1.5 text-[10px] text-warning">
                  “people is” → “people are” · lỗi hòa hợp chủ ngữ - động từ
                </p>
              </div>
            </div>
            <div className="space-y-3">
              <div className="rounded-xl border bg-surface p-3">
                <p className="text-[10px] text-muted-foreground">Band mục tiêu</p>
                <p className="text-2xl font-bold text-primary">6.5</p>
                <p className="text-[10px] text-muted-foreground">Hiện tại 6.0 · còn 0.5</p>
              </div>
              <div className="rounded-xl border bg-surface p-3">
                <p className="text-xs font-semibold">Nên luyện trước</p>
                <ul className="mt-2 space-y-1.5">
                  {['Mạo từ a/an/the', 'Liên kết ý trong đoạn', 'Từ vựng chủ đề Education'].map(
                    (t) => (
                      <li key={t} className="flex items-center gap-1.5 text-[10px]">
                        <span className="size-1.5 rounded-full bg-primary" />
                        {t}
                      </li>
                    ),
                  )}
                </ul>
              </div>
            </div>
          </div>
        </div>
      </div>
      <div className="pointer-events-none absolute inset-x-0 bottom-0 h-24 rounded-b-2xl bg-gradient-to-t from-background to-transparent" />
    </div>
  )
}

/** First screen for a visitor who is not logged in: what the platform is, then the way to log in. */
export function LandingPage() {
  return (
    <div className="min-h-full bg-background text-foreground">
      <header className="sticky top-0 z-30 border-b bg-surface/90 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-4 px-4 sm:px-6">
          <Logo to="/" />
          <nav className="hidden items-center gap-1 md:flex" aria-label="Các phần của trang">
            {SECTIONS.map((s) => (
              <a
                key={s.id}
                href={`#${s.id}`}
                onClick={(e) => scrollToSection(e, s.id)}
                className="rounded-lg px-3 py-2 text-sm font-medium text-foreground/80 transition-colors hover:bg-muted hover:text-foreground"
              >
                {s.label}
              </a>
            ))}
          </nav>
          <Button asChild size="sm">
            <Link to="/login">Đăng nhập</Link>
          </Button>
        </div>
      </header>

      <main>
        <section className="relative overflow-hidden px-4 pb-16 pt-16 text-center sm:px-6 sm:pt-20">
          <div className="pointer-events-none absolute left-1/2 top-0 -z-0 h-80 w-[46rem] -translate-x-1/2 rounded-full bg-primary-soft blur-3xl" />
          <div className="relative mx-auto max-w-3xl">
            <span className="inline-flex items-center gap-2 rounded-full border bg-surface px-4 py-1.5 text-sm text-foreground/80 shadow-sm">
              <Sparkles className="size-4 text-primary" />
              Học IELTS có lộ trình, chấm bài bằng AI
            </span>
            <h1 className="mt-6 text-4xl font-bold leading-tight tracking-tight sm:text-5xl lg:text-6xl">
              Luyện thi IELTS thông minh
              <span className="block">
                cùng <span className="text-primary">IELTS Graph</span>
              </span>
            </h1>
            <p className="mx-auto mt-6 max-w-2xl text-lg leading-relaxed text-muted-foreground">
              Luyện đủ 4 kỹ năng theo lộ trình band, được AI chấm Writing và Speaking ngay sau khi
              nộp, và biết chính xác cần luyện gì tiếp theo.
            </p>
            <div className="mt-8 flex flex-col items-center justify-center gap-3 sm:flex-row">
              <Button asChild size="lg">
                <Link to="/login">
                  Học viên đăng nhập
                  <ArrowRight />
                </Link>
              </Button>
              <Button asChild size="lg" variant="outline">
                <Link to="/register">Tạo tài khoản</Link>
              </Button>
            </div>
          </div>
          <div className="relative mt-14">
            <AppPreview />
          </div>
        </section>

        <Section id="gioi-thieu" className="bg-surface">
          <div className="grid items-center gap-12 lg:grid-cols-2">
            <div>
              <p className="text-sm font-semibold uppercase tracking-wider text-primary">
                Giới thiệu
              </p>
              <h2 className="mt-2 text-3xl font-bold tracking-tight sm:text-4xl">
                Một nơi để học, luyện và theo dõi band IELTS
              </h2>
              <p className="mt-4 leading-relaxed text-muted-foreground">
                IELTS Graph gom khóa học, bài luyện, đề thi thử và công cụ chấm bài vào một hệ
                thống. Mỗi bài làm đều được ghi lại, chấm theo tiêu chí IELTS và dùng để chẩn đoán
                điểm yếu, nên lộ trình của mỗi học viên thay đổi theo chính kết quả của họ.
              </p>
            </div>
            <div className="grid grid-cols-2 gap-4">
              {[
                { icon: BookOpenCheck, title: 'Reading', text: 'Đề đúng định dạng thi' },
                { icon: Headphones, title: 'Listening', text: 'Nghe và làm bài theo phần' },
                { icon: PenLine, title: 'Writing', text: 'AI chấm 4 tiêu chí' },
                { icon: Mic, title: 'Speaking', text: 'Hội thoại với AI' },
              ].map(({ icon: Icon, title, text }) => (
                <div key={title} className="rounded-2xl border bg-background p-5">
                  <span className="flex size-10 items-center justify-center rounded-xl bg-primary-soft text-primary">
                    <Icon className="size-5" />
                  </span>
                  <p className="mt-3 font-semibold">{title}</p>
                  <p className="mt-1 text-sm text-muted-foreground">{text}</p>
                </div>
              ))}
            </div>
          </div>
        </Section>

        <Section id="ly-do">
          <SectionTitle
            eyebrow="Lý do phát triển"
            title="Những khó khăn khi tự luyện IELTS"
            text="Hệ thống được xây dựng để giải quyết ba vấn đề người tự học hay gặp nhất."
          />
          <div className="mt-12 grid gap-6 md:grid-cols-3">
            {REASONS.map(({ icon: Icon, problem, answer }) => (
              <div key={problem} className="rounded-2xl border bg-surface p-6">
                <span className="flex size-11 items-center justify-center rounded-xl bg-warning-soft text-warning">
                  <Icon className="size-5" />
                </span>
                <h3 className="mt-4 text-lg font-semibold">{problem}</h3>
                <p className="mt-3 flex gap-2 text-sm leading-relaxed text-muted-foreground">
                  <Route className="mt-0.5 size-4 shrink-0 text-primary" />
                  {answer}
                </p>
              </div>
            ))}
          </div>
        </Section>

        <Section id="tinh-nang" className="bg-surface">
          <SectionTitle
            eyebrow="Tính năng"
            title="Đủ công cụ cho cả 4 kỹ năng"
            text="Từ bài học đầu tiên đến đề thi thử, mọi thứ học viên cần đều nằm trong một tài khoản."
          />
          <div className="mt-12 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {FEATURES.map(({ icon: Icon, title, text }) => (
              <div
                key={title}
                className="rounded-2xl border bg-background p-6 transition-shadow hover:shadow-lg hover:shadow-primary/5"
              >
                <span className="flex size-11 items-center justify-center rounded-xl bg-primary text-primary-foreground">
                  <Icon className="size-5" />
                </span>
                <h3 className="mt-4 text-lg font-semibold">{title}</h3>
                <p className="mt-2 text-sm leading-relaxed text-muted-foreground">{text}</p>
              </div>
            ))}
          </div>
        </Section>

        <Section id="gia-tri">
          <SectionTitle eyebrow="Giá trị mang lại" title="Học hiệu quả hơn, dạy nhẹ nhàng hơn" />
          <div className="mt-12 grid gap-6 lg:grid-cols-2">
            {VALUES.map(({ icon: Icon, who, points }) => (
              <div key={who} className="rounded-2xl border bg-surface p-7">
                <div className="flex items-center gap-3">
                  <span className="flex size-11 items-center justify-center rounded-xl bg-primary-soft text-primary">
                    <Icon className="size-5" />
                  </span>
                  <h3 className="text-xl font-semibold">{who}</h3>
                </div>
                <ul className="mt-5 space-y-3">
                  {points.map((p) => (
                    <li key={p} className="flex gap-3 text-sm leading-relaxed">
                      <span className="mt-0.5 flex size-5 shrink-0 items-center justify-center rounded-full bg-success-soft text-success">
                        <Check className="size-3" />
                      </span>
                      {p}
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        </Section>

        <section className="px-4 pb-20 sm:px-6">
          <div className="relative mx-auto max-w-6xl overflow-hidden rounded-3xl bg-primary px-6 py-14 text-center text-primary-foreground">
            <div className="absolute -right-20 -top-20 size-72 rounded-full bg-white/10" />
            <div className="absolute -bottom-24 -left-10 size-72 rounded-full bg-white/5" />
            <div className="relative">
              <LineChart className="mx-auto size-10 opacity-90" />
              <h2 className="mt-4 text-3xl font-bold tracking-tight">
                Bắt đầu lộ trình IELTS của bạn
              </h2>
              <p className="mx-auto mt-3 max-w-xl text-primary-foreground/85">
                Đăng nhập để tiếp tục khóa học, hoặc tạo tài khoản để làm bài đầu tiên và xem band
                của mình.
              </p>
              <div className="mt-8 flex flex-col items-center justify-center gap-3 sm:flex-row">
                <Button asChild size="lg" className="bg-white text-primary hover:bg-white/90">
                  <Link to="/login">Đăng nhập</Link>
                </Button>
                <Button
                  asChild
                  size="lg"
                  variant="outline"
                  className="border-white/40 bg-transparent text-primary-foreground hover:bg-white/10"
                >
                  <Link to="/register">Tạo tài khoản</Link>
                </Button>
              </div>
            </div>
          </div>
        </section>
      </main>

      <footer className="border-t bg-surface px-4 py-8 sm:px-6">
        <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-4 text-sm text-muted-foreground sm:flex-row">
          <Logo to="/" />
          <p className="text-center">
            Điểm do AI chấm chỉ để tham khảo khi luyện tập, không phải điểm thi chính thức.
          </p>
          <p>Đồ án tốt nghiệp · 2026</p>
        </div>
      </footer>
    </div>
  )
}
