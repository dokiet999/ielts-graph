import { useCallback, useEffect, useRef, useState } from 'react'
import { api, errorMessage } from '@/lib/api'
import type {
  ConversationMode,
  InjectedFlashcardItem,
  ScenarioTaskItem,
  TurnGrammarCorrection,
  TurnVocabularySuggestion,
  VoiceAccent,
  VoiceGender,
} from '@/lib/types'

export interface LiveChatTurn {
  id: string
  speaker: 'USER' | 'AI'
  transcript: string
  streaming?: boolean
  corrections?: TurnGrammarCorrection[]
  vocabularySuggestions?: TurnVocabularySuggestion[]
  firstAudioLatencyMs?: number | null
}

export interface StartConversationConfig {
  mode: ConversationMode
  scenarioId?: string
  topic?: string
  difficultyLevel?: string
  accent: VoiceAccent
  gender: VoiceGender
}

const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'

export function useVoiceConversation(onEnded?: (sessionId: string) => void) {
  const [status, setStatus] = useState<'idle' | 'connecting' | 'connected' | 'rejected' | 'ended' | 'error'>('idle')
  const [error, setError] = useState<string | null>(null)
  const [sessionId, setSessionId] = useState<string | null>(null)
  const [turns, setTurns] = useState<LiveChatTurn[]>([])
  const [tasks, setTasks] = useState<ScenarioTaskItem[]>([])
  const [completedTaskIds, setCompletedTaskIds] = useState<string[]>([])
  const [injectedFlashcards, setInjectedFlashcards] = useState<InjectedFlashcardItem[]>([])
  const [matchedFlashcardIds, setMatchedFlashcardIds] = useState<string[]>([])
  const [allTasksCompleted, setAllTasksCompleted] = useState(false)
  const [isRecording, setIsRecording] = useState(false)
  const [isAiSpeaking, setIsAiSpeaking] = useState(false)
  const [isProcessingTurn, setIsProcessingTurn] = useState(false)
  const [autoVad, setAutoVad] = useState(false)
  const [lastLatencyMs, setLastLatencyMs] = useState<number | null>(null)

  const wsRef = useRef<WebSocket | null>(null)
  const mediaRecorderRef = useRef<MediaRecorder | null>(null)
  const mediaStreamRef = useRef<MediaStream | null>(null)
  const chunksRef = useRef<BlobPart[]>([])
  const audioCtxRef = useRef<AudioContext | null>(null)
  const audioQueueRef = useRef<ArrayBuffer[]>([])
  const playingAudioRef = useRef(false)
  const currentSourceRef = useRef<AudioBufferSourceNode | null>(null)
  const activeVoiceCfgRef = useRef<{ accent: VoiceAccent; gender: VoiceGender }>({
    accent: 'US',
    gender: 'FEMALE',
  })
  const vadRafRef = useRef<number | null>(null)
  const vadAnalyserRef = useRef<AnalyserNode | null>(null)
  const vadSpeechActiveRef = useRef(false)
  const vadLastSpeechAtRef = useRef(0)
  const vadVoiceStartAtRef = useRef(0)
  const heartbeatRef = useRef<number | null>(null)
  const closedCleanlyRef = useRef(false)
  const onEndedRef = useRef(onEnded)
  onEndedRef.current = onEnded

  const stopPlayback = useCallback(() => {
    audioQueueRef.current = []
    playingAudioRef.current = false
    if (currentSourceRef.current) {
      try {
        currentSourceRef.current.stop()
      } catch {
        // ignore already stopped
      }
      currentSourceRef.current = null
    }
    if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
      window.speechSynthesis.cancel()
    }
    setIsAiSpeaking(false)
  }, [])

  const playNextWav = useCallback(async () => {
    if (playingAudioRef.current || audioQueueRef.current.length === 0) {
      return
    }
    const nextBuf = audioQueueRef.current.shift()
    if (!nextBuf) return
    playingAudioRef.current = true
    setIsAiSpeaking(true)
    try {
      const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext
      if (!audioCtxRef.current) {
        audioCtxRef.current = new AudioCtx()
      }
      const ctx = audioCtxRef.current
      if (ctx.state === 'suspended') {
        await ctx.resume()
      }
      const decoded = await ctx.decodeAudioData(nextBuf.slice(0))
      const source = ctx.createBufferSource()
      source.buffer = decoded
      source.connect(ctx.destination)
      currentSourceRef.current = source
      source.onended = () => {
        currentSourceRef.current = null
        playingAudioRef.current = false
        if (audioQueueRef.current.length > 0) {
          void playNextWav()
        } else {
          setIsAiSpeaking(false)
        }
      }
      source.start()
    } catch {
      playingAudioRef.current = false
      setIsAiSpeaking(false)
    }
  }, [])

  const speakBrowserFallback = useCallback((text: string) => {
    if (typeof window === 'undefined' || !('speechSynthesis' in window) || !text.trim()) {
      return
    }
    const utter = new SpeechSynthesisUtterance(text)
    const { accent, gender } = activeVoiceCfgRef.current
    utter.lang = accent === 'UK' ? 'en-GB' : 'en-US'
    const voices = window.speechSynthesis.getVoices()
    const matching = voices.filter((v) =>
      accent === 'UK' ? v.lang.startsWith('en-GB') : v.lang.startsWith('en-US'),
    )
    if (matching.length > 0) {
      const wantMale = gender === 'MALE'
      const picked =
        matching.find((v) =>
          wantMale
            ? /male|george|daniel|david|ryan|mark/i.test(v.name)
            : /female|emma|samantha|victoria|zira|karen|libby/i.test(v.name),
        ) ?? matching[0]
      utter.voice = picked
    }
    utter.onstart = () => setIsAiSpeaking(true)
    utter.onend = () => setIsAiSpeaking(false)
    utter.onerror = () => setIsAiSpeaking(false)
    window.speechSynthesis.speak(utter)
  }, [])

  const interruptAi = useCallback(() => {
    stopPlayback()
    if (wsRef.current?.readyState === WebSocket.OPEN) {
      wsRef.current.send(JSON.stringify({ type: 'interrupt' }))
    }
  }, [stopPlayback])

  const cleanupMedia = useCallback(() => {
    if (vadRafRef.current !== null) {
      cancelAnimationFrame(vadRafRef.current)
      vadRafRef.current = null
    }
    if (mediaRecorderRef.current && mediaRecorderRef.current.state !== 'inactive') {
      try {
        mediaRecorderRef.current.stop()
      } catch {
        // ignore
      }
    }
    mediaStreamRef.current?.getTracks().forEach((t) => t.stop())
    mediaStreamRef.current = null
    setIsRecording(false)
  }, [])

  const connect = useCallback(
    async (cfg: StartConversationConfig) => {
      setStatus('connecting')
      setError(null)
      closedCleanlyRef.current = false
      setIsProcessingTurn(false)
      setTurns([])
      setCompletedTaskIds([])
      setMatchedFlashcardIds([])
      setAllTasksCompleted(false)
      activeVoiceCfgRef.current = { accent: cfg.accent, gender: cfg.gender }

      if (USE_MOCK) {
        setSessionId('80000000-0000-0000-0000-000000000001')
        if (cfg.mode === 'SCENARIO' && cfg.scenarioId) {
          try {
            const detail = await api.scenarioDetail(cfg.scenarioId)
            setTasks(detail.tasks)
            setTurns([
              {
                id: 'mock-open',
                speaker: 'AI',
                transcript: detail.aiOpeningLine,
              },
            ])
            speakBrowserFallback(detail.aiOpeningLine)
          } catch {
            // fallback
          }
        } else {
          const open = `Hi! Let's practice talking about ${cfg.topic || 'Everyday English'}. What are your thoughts?`
          setTurns([{ id: 'mock-open', speaker: 'AI', transcript: open }])
          speakBrowserFallback(open)
        }
        setStatus('connected')
        return
      }

      try {
        const { ticket } = await api.wsTicket()
        const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
        const ws = new WebSocket(`${proto}//${window.location.host}/ws/conversation?ticket=${encodeURIComponent(ticket)}`)
        ws.binaryType = 'arraybuffer'
        wsRef.current = ws

        ws.onopen = () => {
          ws.send(
            JSON.stringify({
              type: 'session.start',
              mode: cfg.mode,
              scenarioId: cfg.scenarioId,
              topic: cfg.topic,
              difficultyLevel: cfg.difficultyLevel,
              accent: cfg.accent,
              gender: cfg.gender,
            }),
          )
          heartbeatRef.current = window.setInterval(() => {
            if (ws.readyState === WebSocket.OPEN) {
              ws.send(JSON.stringify({ type: 'ping' }))
            }
          }, 20_000)
        }

        ws.onmessage = (event) => {
          if (event.data instanceof ArrayBuffer) {
            audioQueueRef.current.push(event.data)
            void playNextWav()
            return
          }
          let msg: Record<string, unknown>
          try {
            msg = JSON.parse(String(event.data))
          } catch {
            return
          }
          const type = String(msg.type ?? '')
          if (type === 'session.started') {
            setSessionId(String(msg.sessionId))
            setTasks((msg.tasks as ScenarioTaskItem[]) ?? [])
            setCompletedTaskIds((msg.completedTaskIds as string[]) ?? [])
            setInjectedFlashcards((msg.injectedFlashcards as InjectedFlashcardItem[]) ?? [])
            setMatchedFlashcardIds((msg.matchedFlashcardIds as string[]) ?? [])
            setStatus('connected')
          } else if (type === 'session.rejected') {
            closedCleanlyRef.current = true
            setIsProcessingTurn(false)
            setStatus('rejected')
            setError(String(msg.message ?? 'Không thể mở phiên nói mới.'))
          } else if (type === 'stt.empty') {
            setIsProcessingTurn(false)
            setError(String(msg.message ?? 'Chưa nghe rõ, hãy thử nói lại.'))
          } else if (type === 'stt.final') {
            setError(null)
            setTurns((prev) => [
              ...prev,
              {
                id: String(msg.turnId),
                speaker: 'USER',
                transcript: String(msg.transcript ?? ''),
              },
            ])
          } else if (type === 'ai.text.delta') {
            const delta = String(msg.delta ?? '')
            setTurns((prev) => {
              const last = prev[prev.length - 1]
              if (last && last.speaker === 'AI' && last.streaming) {
                return [
                  ...prev.slice(0, -1),
                  { ...last, transcript: last.transcript + delta },
                ]
              }
              return [...prev, { id: 'ai-stream', speaker: 'AI', transcript: delta, streaming: true }]
            })
          } else if (type === 'ai.text.done') {
            setIsProcessingTurn(false)
            const latency = typeof msg.firstAudioLatencyMs === 'number' ? msg.firstAudioLatencyMs : null
            if (latency !== null) {
              setLastLatencyMs(latency)
            }
            const finalText = String(msg.text ?? '')
            const hasServerAudio = Boolean(msg.hasServerAudio)
            setTurns((prev) => {
              const last = prev[prev.length - 1]
              if (last && last.speaker === 'AI' && last.streaming) {
                return [
                  ...prev.slice(0, -1),
                  {
                    id: String(msg.turnId),
                    speaker: 'AI',
                    transcript: finalText,
                    streaming: false,
                    firstAudioLatencyMs: latency,
                  },
                ]
              }
              return [
                ...prev,
                {
                  id: String(msg.turnId),
                  speaker: 'AI',
                  transcript: finalText,
                  streaming: false,
                  firstAudioLatencyMs: latency,
                },
              ]
            })
            if (!hasServerAudio && !msg.cancelled) {
              speakBrowserFallback(finalText)
            }
          } else if (type === 'turn.feedback') {
            const turnId = String(msg.turnId ?? '')
            setTurns((prev) =>
              prev.map((t) =>
                t.id === turnId
                  ? {
                      ...t,
                      corrections: (msg.corrections as TurnGrammarCorrection[]) ?? [],
                      vocabularySuggestions: (msg.vocabularySuggestions as TurnVocabularySuggestion[]) ?? [],
                    }
                  : t,
              ),
            )
            if (Array.isArray(msg.matchedFlashcardIds)) {
              setMatchedFlashcardIds(msg.matchedFlashcardIds as string[])
            }
          } else if (type === 'task.updated') {
            setCompletedTaskIds((msg.completedTaskIds as string[]) ?? [])
            if (Array.isArray(msg.matchedFlashcardIds)) {
              setMatchedFlashcardIds(msg.matchedFlashcardIds as string[])
            }
            setAllTasksCompleted(Boolean(msg.allTasksCompleted))
          } else if (type === 'session.ended') {
            closedCleanlyRef.current = true
            setIsProcessingTurn(false)
            setStatus('ended')
            const sid = String(msg.sessionId ?? '')
            if (sid) {
              onEndedRef.current?.(sid)
            } else {
              setError('Phiên hội thoại đã bị ngắt kết nối. Vui lòng tải lại hoặc bắt đầu phiên mới.')
            }
          } else if (type === 'error') {
            setIsProcessingTurn(false)
            setError(String(msg.message ?? 'Đã có lỗi xảy ra.'))
          }
        }

        ws.onerror = () => {
          closedCleanlyRef.current = true
          setIsProcessingTurn(false)
          setStatus('error')
          setError('Mất kết nối WebSocket tới server.')
        }

        ws.onclose = () => {
          if (heartbeatRef.current) {
            window.clearInterval(heartbeatRef.current)
            heartbeatRef.current = null
          }
          setIsProcessingTurn(false)
          if (!closedCleanlyRef.current) {
            setStatus('error')
            setError('Kết nối hội thoại đã bị đóng bất ngờ. Vui lòng thử tải lại trang.')
          }
        }
      } catch (err) {
        setStatus('error')
        setError(errorMessage(err, 'Không thể khởi tạo phiên luyện nói.'))
      }
    },
    [playNextWav, speakBrowserFallback],
  )

  const sendTextMessage = useCallback(
    (text: string) => {
      const clean = text.trim()
      if (!clean) return
      interruptAi()
      if (USE_MOCK) {
        const userId = 'mock-u-' + Date.now()
        setTurns((prev) => [
          ...prev,
          {
            id: userId,
            speaker: 'USER',
            transcript: clean,
          },
          {
            id: 'mock-ai-' + Date.now(),
            speaker: 'AI',
            transcript: 'Thank you! I have noted that down. Is there anything else I can assist you with?',
            firstAudioLatencyMs: 620,
          },
        ])
        setLastLatencyMs(620)
        return
      }
      if (wsRef.current?.readyState === WebSocket.OPEN) {
        setIsProcessingTurn(true)
        wsRef.current.send(JSON.stringify({ type: 'text.message', text: clean }))
      }
    },
    [interruptAi],
  )

  const startTurnRecording = useCallback(async () => {
    setError(null)
    if (isRecording) return
    interruptAi()
    if (!navigator.mediaDevices?.getUserMedia) {
      setError('Trình duyệt không hỗ trợ micro. Bạn có thể gõ tin nhắn bên dưới.')
      return
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
      mediaStreamRef.current = stream
      chunksRef.current = []
      const recorder = new MediaRecorder(stream)
      mediaRecorderRef.current = recorder

      recorder.ondataavailable = (ev) => {
        if (ev.data && ev.data.size > 0) {
          chunksRef.current.push(ev.data)
        }
      }
      recorder.onstop = async () => {
        const mimeType = recorder.mimeType || 'audio/webm'
        const blob = new Blob(chunksRef.current, { type: mimeType })
        stream.getTracks().forEach((t) => t.stop())
        mediaStreamRef.current = null
        setIsRecording(false)

        if (USE_MOCK) {
          sendTextMessage('Yes, I have a reservation and would prefer a quiet room.')
          return
        }
        if (wsRef.current?.readyState === WebSocket.OPEN && blob.size > 0) {
          setIsProcessingTurn(true)
          const buf = await blob.arrayBuffer()
          // Stream in 32KB binary frames matching SRD protocol
          const CHUNK = 32 * 1024
          for (let offset = 0; offset < buf.byteLength; offset += CHUNK) {
            wsRef.current.send(buf.slice(offset, offset + CHUNK))
          }
          wsRef.current.send(JSON.stringify({ type: 'audio.end' }))
        }
      }

      recorder.start(250)
      setIsRecording(true)
    } catch {
      setError('Không thể truy cập micro. Vui lòng cấp quyền micro cho trình duyệt.')
    }
  }, [interruptAi, isRecording, sendTextMessage])

  const stopTurnRecording = useCallback(() => {
    if (mediaRecorderRef.current && mediaRecorderRef.current.state !== 'inactive') {
      mediaRecorderRef.current.stop()
    }
  }, [])

  // Optional hands-free client-side VAD monitor (Auto barge-in + Auto silence stop)
  useEffect(() => {
    if (!autoVad || status !== 'connected') {
      return
    }
    let stopped = false
    let monitorStream: MediaStream | null = null
    let monitorCtx: AudioContext | null = null

    const startVadLoop = async () => {
      try {
        monitorStream = await navigator.mediaDevices.getUserMedia({ audio: true })
        const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext
        monitorCtx = new AudioCtx()
        const src = monitorCtx.createMediaStreamSource(monitorStream)
        const analyser = monitorCtx.createAnalyser()
        analyser.fftSize = 512
        src.connect(analyser)
        vadAnalyserRef.current = analyser
        const dataArray = new Uint8Array(analyser.frequencyBinCount)

        const tick = () => {
          if (stopped) return
          analyser.getByteTimeDomainData(dataArray)
          let sumSq = 0
          for (let i = 0; i < dataArray.length; i++) {
            const centered = (dataArray[i] - 128) / 128
            sumSq += centered * centered
          }
          const rms = Math.sqrt(sumSq / dataArray.length)
          const now = Date.now()
          if (rms > 0.045) {
            vadLastSpeechAtRef.current = now
            if (!vadSpeechActiveRef.current) {
              vadVoiceStartAtRef.current = now
              vadSpeechActiveRef.current = true
            } else if (now - vadVoiceStartAtRef.current > 180) {
              if (isAiSpeaking) {
                interruptAi()
              }
              if (!isRecording && !isProcessingTurn) {
                void startTurnRecording()
              }
            }
          } else if (vadSpeechActiveRef.current && now - vadLastSpeechAtRef.current > 950) {
            vadSpeechActiveRef.current = false
            if (isRecording) {
              stopTurnRecording()
            }
          }
          vadRafRef.current = requestAnimationFrame(tick)
        }
        vadRafRef.current = requestAnimationFrame(tick)
      } catch {
        setAutoVad(false)
      }
    }
    void startVadLoop()
    return () => {
      stopped = true
      if (vadRafRef.current !== null) cancelAnimationFrame(vadRafRef.current)
      monitorStream?.getTracks().forEach((t) => t.stop())
      void monitorCtx?.close()
    }
  }, [autoVad, interruptAi, isAiSpeaking, isProcessingTurn, isRecording, startTurnRecording, status, stopTurnRecording])

  const finishSession = useCallback(async () => {
    cleanupMedia()
    stopPlayback()
    if (USE_MOCK && sessionId) {
      setStatus('ended')
      onEndedRef.current?.(sessionId)
      return
    }
    if (wsRef.current?.readyState === WebSocket.OPEN) {
      closedCleanlyRef.current = true
      wsRef.current.send(JSON.stringify({ type: 'session.finish' }))
      return
    }
    if (sessionId) {
      closedCleanlyRef.current = true
      await api.finishConversation(sessionId)
      setStatus('ended')
      onEndedRef.current?.(sessionId)
    }
  }, [cleanupMedia, sessionId, stopPlayback])

  useEffect(() => {
    return () => {
      closedCleanlyRef.current = true
      cleanupMedia()
      stopPlayback()
      if (heartbeatRef.current) window.clearInterval(heartbeatRef.current)
      wsRef.current?.close()
    }
  }, [cleanupMedia, stopPlayback])

  return {
    status,
    error,
    sessionId,
    turns,
    tasks,
    completedTaskIds,
    injectedFlashcards,
    matchedFlashcardIds,
    allTasksCompleted,
    isRecording,
    isAiSpeaking,
    isProcessingTurn,
    autoVad,
    setAutoVad,
    lastLatencyMs,
    connect,
    startTurnRecording,
    stopTurnRecording,
    sendTextMessage,
    interruptAi,
    finishSession,
  }
}
