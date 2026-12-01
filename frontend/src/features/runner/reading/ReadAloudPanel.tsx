import { useEffect, useRef, useState } from 'react'
import { Loader2, Mic, Square } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { useReadAloud } from '@/lib/queries'
import { readAloudErrorMessage } from '@/lib/readAloud'
import type { ReadAloudItem, ReadAloudResult } from '@/lib/types'

/** A read-aloud take stops by itself after this many seconds (the backend accepts up to 60 s). */
export const READ_ALOUD_LIMIT_SEC = 30

function Score({ label, value }: { label: string; value: number | null }) {
  if (value === null) return null
  return (
    <span className="rounded-lg bg-muted px-2 py-1 text-xs">
      {label} <b className="tabular-nums">{Math.round(value)}</b>/100
    </span>
  )
}

function ResultView({ result }: { result: ReadAloudResult }) {
  const words = [...new Set([...result.mispronouncedWords, ...result.missedWords])]
  return (
    <div className="space-y-2 rounded-xl bg-muted/50 p-3 text-sm" aria-label="Kết quả đọc to">
      <div className="flex flex-wrap items-center gap-2">
        {result.completeness !== null && (
          <Badge tone={result.completeness >= 90 ? 'success' : 'warning'}>
            Đọc đủ {Math.round(result.completeness)}% số từ
          </Badge>
        )}
        <Score label="Chính xác" value={result.accuracy} />
        <Score label="Trôi chảy" value={result.fluency} />
        <Score label="Ngữ điệu" value={result.prosody} />
      </div>
      {result.source === null && (
        <p className="text-xs text-muted-foreground">
          Chưa chấm được điểm phát âm lúc này, chỉ kiểm tra được các từ đã đọc.
        </p>
      )}
      {words.length > 0 ? (
        <p>
          Từ cần luyện lại:{' '}
          {words.map((w) => (
            <span key={w} className="mr-1 rounded-md bg-warning-soft px-1.5 py-0.5 text-warning">
              {w}
            </span>
          ))}
        </p>
      ) : (
        <p className="text-success">Các từ đều được nghe rõ.</p>
      )}
      <p className="text-xs text-muted-foreground">
        Hệ thống nghe được: “{result.transcript || '…'}”
      </p>
    </div>
  )
}

/**
 * Read-aloud part of a KG v1 pronunciation drill: the learner records each sentence and gets feedback on the words
 * and an AI estimate of the pronunciation (POST /exercises/{id}/read-aloud). Nothing is stored.
 */
export function ReadAloudPanel({
  exerciseId,
  items,
}: {
  exerciseId: string
  items: ReadAloudItem[]
}) {
  const readAloud = useReadAloud(exerciseId)
  const [recordingItem, setRecordingItem] = useState<string | null>(null)
  const [pendingItem, setPendingItem] = useState<string | null>(null)
  const [seconds, setSeconds] = useState(0)
  const [results, setResults] = useState<Record<string, ReadAloudResult>>({})
  const [errors, setErrors] = useState<Record<string, string>>({})
  const recorderRef = useRef<MediaRecorder | null>(null)
  const startRef = useRef(0)

  useEffect(() => {
    if (recordingItem === null) return
    const id = window.setInterval(() => {
      const s = Math.round((Date.now() - startRef.current) / 1000)
      setSeconds(s)
      if (s >= READ_ALOUD_LIMIT_SEC && recorderRef.current?.state === 'recording')
        recorderRef.current.stop()
    }, 500)
    return () => window.clearInterval(id)
  }, [recordingItem])

  useEffect(() => () => recorderRef.current?.stream.getTracks().forEach((t) => t.stop()), [])

  const setError = (item: string, message: string | null) =>
    setErrors((e) => {
      const next = { ...e }
      if (message) next[item] = message
      else delete next[item]
      return next
    })

  const start = async (item: string) => {
    setError(item, null)
    if (!navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === 'undefined') {
      setError(item, 'Trình duyệt không hỗ trợ ghi âm.')
      return
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
      const recorder = new MediaRecorder(stream)
      const chunks: BlobPart[] = []
      recorder.ondataavailable = (ev) => ev.data.size > 0 && chunks.push(ev.data)
      recorder.onstop = () => {
        stream.getTracks().forEach((t) => t.stop())
        setRecordingItem(null)
        const type = recorder.mimeType || 'audio/webm'
        const ext = type.includes('ogg') ? 'ogg' : type.includes('mp4') ? 'm4a' : 'webm'
        const blob = new Blob(chunks, { type })
        if (blob.size === 0) {
          setError(item, 'Bản ghi trống. Hãy thử lại.')
          return
        }
        setPendingItem(item)
        readAloud.mutate(
          { item, audio: blob, filename: `read-aloud.${ext}` },
          {
            onSuccess: (r) => setResults((all) => ({ ...all, [item]: r })),
            onError: (e) => setError(item, readAloudErrorMessage(e)),
            onSettled: () => setPendingItem(null),
          },
        )
      }
      recorderRef.current = recorder
      startRef.current = Date.now()
      setSeconds(0)
      setRecordingItem(item)
      recorder.start()
    } catch {
      setError(item, 'Không thể truy cập micro. Hãy cấp quyền micro cho trình duyệt.')
    }
  }

  const stop = () => {
    if (recorderRef.current && recorderRef.current.state !== 'inactive') recorderRef.current.stop()
  }

  return (
    <section aria-labelledby="read-aloud-heading" className="card mt-8 space-y-4 p-5">
      <div>
        <h3 id="read-aloud-heading" className="flex items-center gap-2 font-semibold">
          <Mic className="size-4 text-primary" /> Đọc to và ghi âm
        </h3>
        <p className="mt-1 text-sm text-muted-foreground">
          Đọc từng câu rồi bấm Dừng. Hệ thống cho biết từ nào chưa nghe rõ và ước lượng điểm phát âm
          bằng AI. Bản ghi không được lưu.
        </p>
      </div>
      <ol className="space-y-4">
        {items.map((it) => {
          const recording = recordingItem === it.id
          const pending = pendingItem === it.id
          return (
            <li key={it.id} className="space-y-2" aria-label={`Câu ${it.id}`}>
              <p className="font-medium">
                <span className="mr-2 text-muted-foreground">{it.id}.</span>
                {it.text}
              </p>
              <div className="flex flex-wrap items-center gap-2">
                {recording ? (
                  <Button size="sm" variant="outline" onClick={stop}>
                    <Square /> Dừng ({seconds}s)
                  </Button>
                ) : (
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={recordingItem !== null || pendingItem !== null}
                    onClick={() => start(it.id)}
                    aria-label={`Ghi âm câu ${it.id}`}
                  >
                    <Mic /> {results[it.id] ? 'Đọc lại' : 'Ghi âm'}
                  </Button>
                )}
                {pending && (
                  <span className="flex items-center gap-1 text-sm text-muted-foreground">
                    <Loader2 className="size-4 animate-spin" /> Đang chấm...
                  </span>
                )}
              </div>
              {errors[it.id] && <p className="text-sm text-danger">{errors[it.id]}</p>}
              {results[it.id] && !pending && <ResultView result={results[it.id]} />}
            </li>
          )
        })}
      </ol>
    </section>
  )
}
