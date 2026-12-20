import { beforeEach, describe, expect, it, vi } from 'vitest'
import { act, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AxiosError, AxiosHeaders } from 'axios'
import { MemoryRouter } from 'react-router-dom'
import { api } from '@/lib/api'
import type { ChatConversation, ChatMessage } from '@/lib/types'
import { useChatStore } from '@/stores/chat'
import { ChatWidget } from './ChatWidget'

vi.mock('@/lib/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/lib/api')>()),
  api: { chatOpen: vi.fn(), chatSend: vi.fn() },
}))

const conversation = (over: Partial<ChatConversation> = {}): ChatConversation => ({
  id: 'c1',
  contextType: 'GENERAL',
  contextId: null,
  title: null,
  messages: [],
  createdAt: '2026-12-04T00:00:00Z',
  updatedAt: '2026-12-04T00:00:00Z',
  ...over,
})

const msg = (over: Partial<ChatMessage>): ChatMessage => ({
  id: 'm',
  role: 'ASSISTANT',
  content: '',
  intent: null,
  citations: [],
  resources: [],
  createdAt: '2026-12-04T00:00:00Z',
  ...over,
})

function renderWidget() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter>
        <ChatWidget />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('ChatWidget', () => {
  beforeEach(() => {
    useChatStore.setState({ open: false, target: { type: 'GENERAL', id: null, label: null } })
    vi.mocked(api.chatOpen).mockResolvedValue(conversation())
  })

  it('opens the general chat, asks a question and shows the answer with its practice, without the sources', async () => {
    const user = userEvent.setup()
    vi.mocked(api.chatSend).mockResolvedValue({
      userMessage: msg({ id: 'u1', role: 'USER', content: 'Khi nào dùng the?' }),
      assistantMessage: msg({
        id: 'a1',
        intent: 'KNOWLEDGE',
        content: 'Dùng **the** khi:\n- đã nhắc trước đó\n- chỉ có một',
        citations: [
          {
            id: 'lesson:RES_LESSON_ARTICLE_01#1',
            title: 'Mạo từ',
            sourceType: 'LESSON',
            sourceId: 'RES_LESSON_ARTICLE_01',
          },
        ],
        resources: [
          {
            resourceId: 'RES_W_ARTICLE_01',
            nameVi: 'Bài tập mạo từ cơ bản',
            nameEn: null,
            kind: 'drill',
            exerciseId: '60000000-0000-0000-0000-000000000001',
            practiceItemId: 'p1',
            errorType: 'ERR_ARTICLE',
            errorName: 'Lỗi mạo từ',
          },
        ],
      }),
    })
    renderWidget()

    await user.click(screen.getByRole('button', { name: 'Mở trợ lý luyện IELTS' }))
    const panel = await screen.findByRole('dialog', { name: 'Trợ lý luyện IELTS' })
    expect(api.chatOpen).toHaveBeenCalledWith('GENERAL', null)

    await user.type(
      within(panel).getByRole('textbox', { name: 'Câu hỏi cho trợ lý' }),
      'Khi nào dùng the?{Enter}',
    )

    const answer = await within(panel).findByRole('listitem', { name: 'Trả lời của trợ lý' })
    expect(api.chatSend).toHaveBeenCalledWith('c1', 'Khi nào dùng the?')
    expect(within(answer).getByText('the', { selector: 'strong' })).toBeInTheDocument()
    expect(within(answer).getByText('đã nhắc trước đó')).toBeInTheDocument()
    expect(within(answer).queryByLabelText('Nguồn')).not.toBeInTheDocument()
    expect(within(answer).queryByText(/Bài giải thích: Mạo từ/)).not.toBeInTheDocument()
    expect(
      within(answer).getByRole('link', { name: 'Luyện ngay: Bài tập mạo từ cơ bản' }),
    ).toHaveAttribute('href', '/run/60000000-0000-0000-0000-000000000001')
    expect(
      within(answer).getByRole('link', {
        name: 'Xem trong Bài luyện của tôi: Bài tập mạo từ cơ bản',
      }),
    ).toHaveAttribute('href', '/practice?item=p1')
    expect(within(panel).getByText('Khi nào dùng the?', { selector: 'p' })).toBeInTheDocument()
  })

  it('opens on a graded attempt from the result page, with questions to start with', async () => {
    useChatStore.getState().openFor({ type: 'SUBMISSION', id: 'sub-1', label: 'Writing Task 2' })
    vi.mocked(api.chatOpen).mockResolvedValue(
      conversation({ contextType: 'SUBMISSION', contextId: 'sub-1' }),
    )
    renderWidget()

    const panel = await screen.findByRole('dialog')
    expect(panel).toHaveTextContent('Về bài: Writing Task 2')
    expect(api.chatOpen).toHaveBeenCalledWith('SUBMISSION', 'sub-1')
    expect(
      await within(panel).findByRole('button', { name: 'Mình nên sửa lỗi nào trước?' }),
    ).toBeInTheDocument()
    expect(within(panel).getByRole('button', { name: 'Hỏi chung' })).toBeInTheDocument()
  })

  it('puts a late answer in the conversation it was asked in, not the one on screen', async () => {
    const user = userEvent.setup()
    useChatStore.getState().openFor({ type: 'SUBMISSION', id: 'sub-1', label: 'Writing Task 2' })
    vi.mocked(api.chatOpen).mockImplementation(async (type) =>
      type === 'SUBMISSION'
        ? conversation({ id: 'c-sub', contextType: 'SUBMISSION', contextId: 'sub-1' })
        : conversation({ id: 'c-general' }),
    )
    let answer!: (value: Awaited<ReturnType<typeof api.chatSend>>) => void
    vi.mocked(api.chatSend).mockReturnValue(new Promise((resolve) => (answer = resolve)))
    renderWidget()

    const panel = await screen.findByRole('dialog')
    await user.click(await within(panel).findByRole('button', { name: 'Mình nên sửa lỗi nào trước?' }))
    expect(api.chatSend).toHaveBeenCalledWith('c-sub', 'Mình nên sửa lỗi nào trước?')
    expect(within(panel).getByRole('status')).toHaveTextContent('Trợ lý đang soạn')

    // Moves to the general conversation before the answer comes
    await user.click(within(panel).getByRole('button', { name: 'Hỏi chung' }))
    await within(panel).findByRole('button', { name: 'Mình nên luyện gì tiếp theo?' })
    expect(within(panel).queryByRole('status')).not.toBeInTheDocument()
    expect(within(panel).getByRole('button', { name: 'Gửi câu hỏi' })).toBeDisabled() // empty box only

    await act(async () =>
      answer({
        userMessage: msg({ id: 'u1', role: 'USER', content: 'Mình nên sửa lỗi nào trước?' }),
        assistantMessage: msg({ id: 'a1', content: 'Sửa lỗi mạo từ trước.' }),
      }),
    )
    expect(within(panel).queryByText('Sửa lỗi mạo từ trước.')).not.toBeInTheDocument()

    // Back on the attempt: the answer is there
    act(() =>
      useChatStore.getState().openFor({ type: 'SUBMISSION', id: 'sub-1', label: 'Writing Task 2' }),
    )
    expect(await within(panel).findByText('Sửa lỗi mạo từ trước.')).toBeInTheDocument()
  })

  it('keeps the question and explains the error when the assistant is unavailable', async () => {
    const user = userEvent.setup()
    useChatStore.setState({ open: true })
    vi.mocked(api.chatSend).mockRejectedValue(
      new AxiosError('503', 'ERR', undefined, undefined, {
        status: 503,
        statusText: '',
        headers: {},
        config: { headers: new AxiosHeaders() },
        data: { code: 'LLM_UNAVAILABLE' },
      }),
    )
    renderWidget()

    // The box is enabled once the conversation is open
    await screen.findByRole('button', { name: 'Mình nên luyện gì tiếp theo?' })
    const box = screen.getByRole('textbox', { name: 'Câu hỏi cho trợ lý' })
    await user.type(box, 'Coherence là gì?{Enter}')

    expect(await screen.findByRole('alert')).toHaveTextContent('Trợ lý đang bận')
    expect(box).toHaveValue('Coherence là gì?')
  })
})
