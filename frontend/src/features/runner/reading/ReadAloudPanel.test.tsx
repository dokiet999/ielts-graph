import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AxiosError, type AxiosResponse } from 'axios'
import { api } from '@/lib/api'
import { ReadAloudPanel } from './ReadAloudPanel'

vi.mock('@/lib/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/lib/api')>()),
  api: { readAloud: vi.fn() },
}))

/** A MediaRecorder that produces one small chunk when stopped. */
class FakeRecorder {
  state: 'inactive' | 'recording' = 'inactive'
  mimeType = 'audio/webm'
  stream: { getTracks: () => { stop: () => void }[] }
  ondataavailable: ((ev: { data: Blob }) => void) | null = null
  onstop: (() => void) | null = null
  constructor(stream: FakeRecorder['stream']) {
    this.stream = stream
  }
  start() {
    this.state = 'recording'
  }
  stop() {
    this.state = 'inactive'
    this.ondataavailable?.({ data: new Blob(['abc'], { type: 'audio/webm' }) })
    this.onstop?.()
  }
}

const ITEMS = [
  { id: '1', text: 'She watched the buses.' },
  { id: '2', text: 'He helped his friends.' },
]

function renderPanel() {
  const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <ReadAloudPanel exerciseId="ex-1" items={ITEMS} />
    </QueryClientProvider>,
  )
}

describe('ReadAloudPanel', () => {
  beforeEach(() => {
    vi.stubGlobal('MediaRecorder', FakeRecorder)
    Object.defineProperty(navigator, 'mediaDevices', {
      configurable: true,
      value: { getUserMedia: vi.fn().mockResolvedValue({ getTracks: () => [{ stop: vi.fn() }] }) },
    })
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('records a sentence, sends it with its item and shows the words to practise', async () => {
    vi.mocked(api.readAloud).mockResolvedValue({
      item: '1',
      referenceText: 'She watched the buses.',
      transcript: 'she watch the buses',
      completeness: 75,
      missedWords: ['watched'],
      mispronouncedWords: ['buses'],
      accuracy: 70,
      fluency: 82,
      prosody: 64,
      source: 'gemini',
    })
    renderPanel()

    await userEvent.click(screen.getByRole('button', { name: 'Ghi âm câu 1' }))
    // While recording, the other sentences cannot be recorded
    expect(screen.getByRole('button', { name: 'Ghi âm câu 2' })).toBeDisabled()
    await userEvent.click(screen.getByRole('button', { name: /Dừng/ }))

    const result = await screen.findByLabelText('Kết quả đọc to')
    expect(api.readAloud).toHaveBeenCalledWith('ex-1', '1', expect.any(Blob), 'read-aloud.webm')
    expect(result).toHaveTextContent('Đọc đủ 75% số từ')
    expect(result).toHaveTextContent('Chính xác 70/100')
    expect(within(result).getByText('watched')).toBeInTheDocument()
    expect(within(result).getByText('buses')).toBeInTheDocument()
    expect(result).toHaveTextContent('she watch the buses')
    expect(screen.getByRole('button', { name: 'Ghi âm câu 1' })).toHaveTextContent('Đọc lại')
  })

  it('says when the pronunciation could not be scored', async () => {
    vi.mocked(api.readAloud).mockResolvedValue({
      item: '2',
      referenceText: 'He helped his friends.',
      transcript: 'he helped his friends',
      completeness: 100,
      missedWords: [],
      mispronouncedWords: [],
      accuracy: null,
      fluency: null,
      prosody: null,
      source: null,
    })
    renderPanel()

    await userEvent.click(screen.getByRole('button', { name: 'Ghi âm câu 2' }))
    await userEvent.click(screen.getByRole('button', { name: /Dừng/ }))

    const result = await screen.findByLabelText('Kết quả đọc to')
    expect(result).toHaveTextContent('Chưa chấm được điểm phát âm')
    expect(result).toHaveTextContent('Các từ đều được nghe rõ')
  })

  it('shows the error of a failed request next to the sentence, in Vietnamese', async () => {
    vi.mocked(api.readAloud).mockRejectedValue(
      new AxiosError('Service Unavailable', 'ERR_BAD_RESPONSE', undefined, undefined, {
        status: 503,
        data: { code: 'ASR_UNAVAILABLE', message: 'The speech recognition service failed' },
      } as AxiosResponse),
    )
    renderPanel()

    await userEvent.click(screen.getByRole('button', { name: 'Ghi âm câu 1' }))
    await userEvent.click(screen.getByRole('button', { name: /Dừng/ }))

    expect(
      await within(screen.getByRole('listitem', { name: 'Câu 1' })).findByText(/đang bận/),
    ).toBeInTheDocument()
  })
})
