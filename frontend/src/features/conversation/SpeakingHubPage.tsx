import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ArrowRight, CheckCircle2, History, MessageSquare, Mic, Volume2 } from 'lucide-react'
import { PageTitle } from '@/components/PageHeading'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { EmptyState, ErrorState, PageLoader } from '@/components/ui/states'
import { useConversationHistory, useScenarios } from '@/lib/queries'
import { errorMessage } from '@/lib/api'
import type { VoiceAccent, VoiceGender } from '@/lib/types'

const FREE_TALK_TOPICS = [
  'Daily Life & Hobbies',
  'Work, Career & Tech',
  'Travel & Culture',
  'Education & AI',
  'Health & Lifestyle',
  'Environment & Cities',
]

export function SpeakingHubPage() {
  const navigate = useNavigate()
  const [tab, setTab] = useState<'scenarios' | 'free-talk' | 'history'>('scenarios')
  const [topicFilter, setTopicFilter] = useState<string>('')
  const [freeTopic, setFreeTopic] = useState<string>(FREE_TALK_TOPICS[0])
  const [freeLevel, setFreeLevel] = useState<string>('INTERMEDIATE')
  const [freeAccent, setFreeAccent] = useState<VoiceAccent>('US')
  const [freeGender, setFreeGender] = useState<VoiceGender>('FEMALE')

  const scenariosQuery = useScenarios()
  const historyQuery = useConversationHistory()

  const topics = useMemo(() => {
    const set = new Set<string>()
    for (const s of scenariosQuery.data ?? []) set.add(s.topic)
    return Array.from(set)
  }, [scenariosQuery.data])

  const filteredScenarios = useMemo(() => {
    const list = scenariosQuery.data ?? []
    if (!topicFilter) return list
    return list.filter((s) => s.topic === topicFilter)
  }, [scenariosQuery.data, topicFilter])

  const startFreeTalk = () => {
    const params = new URLSearchParams({
      topic: freeTopic,
      level: freeLevel,
      accent: freeAccent,
      gender: freeGender,
    })
    navigate(`/speaking/free-talk?${params.toString()}`)
  }

  return (
    <div className="space-y-6">
      <PageTitle
        title="Luyện nói AI Realtime"
        subtitle="Hội thoại tiếng Anh 2 chiều theo thời gian thực với AI, gợi ý sửa lỗi ngữ pháp & từ vựng."
      />

      <div className="flex flex-wrap gap-2 border-b pb-3">
        <Button
          variant={tab === 'scenarios' ? 'primary' : 'outline'}
          size="sm"
          onClick={() => setTab('scenarios')}
        >
          <MessageSquare className="size-4" /> Kịch bản tình huống (F2)
        </Button>
        <Button
          variant={tab === 'free-talk' ? 'primary' : 'outline'}
          size="sm"
          onClick={() => setTab('free-talk')}
        >
          <Mic className="size-4" /> Nói chuyện tự do (F3)
        </Button>
        <Button
          variant={tab === 'history' ? 'primary' : 'outline'}
          size="sm"
          onClick={() => setTab('history')}
        >
          <History className="size-4" /> Lịch sử hội thoại
        </Button>
      </div>

      {tab === 'scenarios' && (
        <div className="space-y-4">
          {topics.length > 0 && (
            <div className="flex flex-wrap items-center gap-2">
              <Button
                size="sm"
                variant={topicFilter === '' ? 'primary' : 'outline'}
                onClick={() => setTopicFilter('')}
              >
                Tất cả chủ đề
              </Button>
              {topics.map((t) => (
                <Button
                  key={t}
                  size="sm"
                  variant={topicFilter === t ? 'primary' : 'outline'}
                  onClick={() => setTopicFilter(t)}
                >
                  {t}
                </Button>
              ))}
            </div>
          )}

          {scenariosQuery.isLoading ? (
            <PageLoader />
          ) : scenariosQuery.isError ? (
            <ErrorState
              message={errorMessage(scenariosQuery.error)}
              onRetry={() => scenariosQuery.refetch()}
            />
          ) : filteredScenarios.length === 0 ? (
            <EmptyState title="Chưa có kịch bản phù hợp" />
          ) : (
            <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
              {filteredScenarios.map((s) => (
                <div
                  key={s.id}
                  className="flex flex-col justify-between rounded-2xl border bg-surface p-5 transition-shadow hover:shadow-md"
                >
                  <div className="space-y-3">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <Badge tone="info">{s.topic}</Badge>
                      <Badge tone="neutral">{s.difficultyLevel}</Badge>
                    </div>

                    <div>
                      <h2 className="text-lg font-bold tracking-tight">{s.title}</h2>
                      <p className="mt-1 line-clamp-3 text-sm text-muted-foreground">{s.context}</p>
                    </div>

                    <div className="space-y-1 text-xs text-muted-foreground">
                      <p>
                        <strong>Vai AI:</strong> {s.aiPersona} ({s.defaultAccent})
                      </p>
                      <p>
                        <strong>Nhiệm vụ:</strong> {s.taskCount} mục tiêu cần hoàn thành
                      </p>
                    </div>
                  </div>

                  <div className="mt-5 pt-3 border-t">
                    <Button
                      className="w-full"
                      onClick={() => navigate(`/speaking/scenarios/${s.id}`)}
                    >
                      Bắt đầu đóng vai <ArrowRight className="size-4" />
                    </Button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {tab === 'free-talk' && (
        <div className="max-w-2xl rounded-2xl border bg-surface p-6 space-y-5">
          <div>
            <h2 className="text-lg font-bold">Thiết lập phiên Nói chuyện tự do (Free Talk)</h2>
            <p className="text-sm text-muted-foreground">
              Chọn chủ đề, trình độ và giọng AI. Hệ thống sẽ trò chuyện trực tiếp bằng giọng nói, gợi ý sửa lỗi ngữ pháp và từ vựng phù hợp.
            </p>
          </div>

          <div className="space-y-2">
            <label className="text-sm font-medium">Chủ đề trò chuyện</label>
            <div className="flex flex-wrap gap-2">
              {FREE_TALK_TOPICS.map((t) => (
                <Button
                  key={t}
                  type="button"
                  size="sm"
                  variant={freeTopic === t ? 'primary' : 'outline'}
                  onClick={() => setFreeTopic(t)}
                >
                  {t}
                </Button>
              ))}
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-3">
            <div className="space-y-1.5">
              <label className="text-sm font-medium" htmlFor="ft-level">
                Trình độ
              </label>
              <select
                id="ft-level"
                value={freeLevel}
                onChange={(e) => setFreeLevel(e.target.value)}
                className="w-full rounded-xl border bg-background px-3 py-2 text-sm"
              >
                <option value="BEGINNER">Beginner</option>
                <option value="ELEMENTARY">Elementary</option>
                <option value="INTERMEDIATE">Intermediate</option>
                <option value="UPPER_INTERMEDIATE">Upper-Intermediate</option>
                <option value="ADVANCED">Advanced</option>
              </select>
            </div>

            <div className="space-y-1.5">
              <label className="text-sm font-medium" htmlFor="ft-accent">
                Giọng AI (Accent)
              </label>
              <select
                id="ft-accent"
                value={freeAccent}
                onChange={(e) => setFreeAccent(e.target.value as VoiceAccent)}
                className="w-full rounded-xl border bg-background px-3 py-2 text-sm"
              >
                <option value="US">Anh-Mỹ (en-US)</option>
                <option value="UK">Anh-Anh (en-GB)</option>
              </select>
            </div>

            <div className="space-y-1.5">
              <label className="text-sm font-medium" htmlFor="ft-gender">
                Giới tính giọng nói
              </label>
              <select
                id="ft-gender"
                value={freeGender}
                onChange={(e) => setFreeGender(e.target.value as VoiceGender)}
                className="w-full rounded-xl border bg-background px-3 py-2 text-sm"
              >
                <option value="FEMALE">Nữ</option>
                <option value="MALE">Nam</option>
              </select>
            </div>
          </div>

          <Button size="lg" onClick={startFreeTalk}>
            <Volume2 className="size-4" /> Bắt đầu Free Talk
          </Button>
        </div>
      )}

      {tab === 'history' && (
        <div className="space-y-3">
          {historyQuery.isLoading ? (
            <PageLoader />
          ) : historyQuery.isError ? (
            <ErrorState
              message={errorMessage(historyQuery.error)}
              onRetry={() => historyQuery.refetch()}
            />
          ) : (historyQuery.data ?? []).length === 0 ? (
            <EmptyState
              icon={History}
              title="Chưa có phiên hội thoại nào"
              description="Hãy thử một kịch bản Roleplay hoặc Free Talk để bắt đầu luyện phản xạ giao tiếp tiếng Anh."
            />
          ) : (
            <div className="space-y-3">
              {historyQuery.data!.map((h) => (
                <div
                  key={h.id}
                  className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border bg-surface p-4"
                >
                  <div className="space-y-1">
                    <div className="flex items-center gap-2">
                      <Badge tone={h.mode === 'SCENARIO' ? 'primary' : 'info'}>
                        {h.mode === 'SCENARIO' ? 'Roleplay (F2)' : 'Free Talk (F3)'}
                      </Badge>
                      <span className="font-semibold">{h.scenarioTitle || h.topic}</span>
                      {h.status === 'COMPLETED' && (
                        <CheckCircle2 className="size-4 text-success" />
                      )}
                    </div>
                    <p className="text-xs text-muted-foreground">
                      {new Date(h.startedAt).toLocaleString('vi-VN')} · Giọng {h.voiceAccent} (
                      {h.voiceGender === 'MALE' ? 'Nam' : 'Nữ'})
                    </p>
                  </div>

                  <div className="flex items-center gap-3">
                    <Badge tone={h.status === 'COMPLETED' ? 'success' : 'neutral'}>
                      {h.status === 'COMPLETED' ? 'Hoàn thành' : 'Đang diễn ra'}
                    </Badge>
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => navigate(`/speaking/sessions/${h.id}`)}
                    >
                      Xem chi tiết
                    </Button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  )
}
