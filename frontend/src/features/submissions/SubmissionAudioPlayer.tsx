import { useEffect, useRef } from 'react'
import { Loader2, RefreshCw, Volume2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { errorMessage } from '@/lib/api'
import { useSubmissionAudio } from '@/lib/queries'
import { cn } from '@/lib/utils'

export function SubmissionAudioPlayer({
  submissionId,
  className,
}: {
  submissionId: string
  className?: string
}) {
  const audioQuery = useSubmissionAudio(submissionId, true)
  const audioRef = useRef<HTMLAudioElement | null>(null)
  const retriedUrlRef = useRef<string | null>(null)

  const url = audioQuery.data?.url
  const expiresAt = audioQuery.data?.expiresAt
  const refetch = audioQuery.refetch

  useEffect(() => {
    if (!expiresAt || !url) return
    const expiresMs = Date.parse(expiresAt)
    if (!Number.isFinite(expiresMs)) return

    let active = true
    let deferredEl: HTMLAudioElement | null = null
    const triggerRefetch = () => {
      if (!active) return
      void refetch()
    }
    const handleDeferred = () => {
      if (deferredEl) {
        deferredEl.removeEventListener('pause', handleDeferred)
        deferredEl.removeEventListener('ended', handleDeferred)
        deferredEl = null
      }
      triggerRefetch()
    }

    const delayMs = Math.max(10_000, expiresMs - Date.now() - 30_000)
    const timer = window.setTimeout(() => {
      const el = audioRef.current
      if (el && !el.paused) {
        deferredEl = el
        el.addEventListener('pause', handleDeferred, { once: true })
        el.addEventListener('ended', handleDeferred, { once: true })
        return
      }
      triggerRefetch()
    }, delayMs)

    return () => {
      active = false
      window.clearTimeout(timer)
      if (deferredEl) {
        deferredEl.removeEventListener('pause', handleDeferred)
        deferredEl.removeEventListener('ended', handleDeferred)
      }
    }
  }, [expiresAt, url, refetch])

  const handlePlay = () => {
    if (!expiresAt) return
    const expiresMs = Date.parse(expiresAt)
    if (Number.isFinite(expiresMs) && Date.now() >= expiresMs - 5_000) {
      void refetch()
    }
  }

  const handleError = () => {
    if (!url || retriedUrlRef.current === url) return
    retriedUrlRef.current = url
    void refetch()
  }

  if (audioQuery.isLoading) {
    return (
      <div className={cn('flex items-center gap-2 text-sm text-muted-foreground', className)}>
        <Loader2 className="size-4 animate-spin text-primary" />
        <span>Đang tải bản ghi âm...</span>
      </div>
    )
  }

  if (audioQuery.error || !url) {
    return (
      <div className={cn('flex flex-wrap items-center justify-between gap-3 text-sm', className)}>
        <span className="text-danger">
          {audioQuery.error ? errorMessage(audioQuery.error) : 'Không thể tải bản ghi âm.'}
        </span>
        <Button type="button" variant="outline" size="sm" onClick={() => void refetch()}>
          <RefreshCw className="size-3.5" /> Tải lại âm thanh
        </Button>
      </div>
    )
  }

  return (
    <div className={className}>
      <p className="flex items-center gap-2 text-sm font-semibold">
        <Volume2 className="size-4 text-primary" /> Bản ghi âm bài nói
      </p>
      <audio
        ref={audioRef}
        controls
        preload="metadata"
        src={url}
        onPlay={handlePlay}
        onError={handleError}
        aria-label="Nghe lại bài nói"
        className="mt-2 w-full"
      />
    </div>
  )
}
