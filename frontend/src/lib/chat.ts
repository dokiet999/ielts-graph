import axios from 'axios'
import type { ChatContextType, ChatSourceType } from './types'

export const CHAT_SOURCE_LABEL: Record<ChatSourceType, string> = {
  LESSON: 'Bài giải thích',
  TOPIC_LESSON: 'Từ vựng chủ đề',
  MODEL_ANSWER: 'Bài mẫu',
  BAND_DESCRIPTOR: 'Mô tả band',
  RUBRIC: 'Rubric',
}

/** Questions to start with, by context. */
export const CHAT_STARTERS: Record<ChatContextType, string[]> = {
  SUBMISSION: [
    'Vì sao bài này chưa đạt band mục tiêu?',
    'Mình nên sửa lỗi nào trước?',
    'Muốn lên band tiếp theo thì cần làm gì?',
  ],
  PERSONALIZATION: [
    'Mình yếu nhất phần nào?',
    'Mình nên luyện gì trước?',
    'Lộ trình để lên band mục tiêu?',
  ],
  GENERAL: [
    'Khi nào dùng mạo từ "the"?',
    'Coherence band 7 khác band 6 thế nào?',
    'Mình nên luyện gì tiếp theo?',
  ],
}

export const CHAT_MAX_CHARS = 1000

export function chatErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as { code?: string } | undefined
    if (data?.code === 'CHAT_RATE_LIMITED') {
      const retry = Number(error.response?.headers?.['retry-after'])
      const minutes = Number.isFinite(retry) && retry > 0 ? Math.ceil(retry / 60) : null
      return `Bạn đã hỏi khá nhiều trong ít phút. Hãy thử lại${minutes ? ` sau khoảng ${minutes} phút` : ' sau ít phút'}.`
    }
    if (data?.code === 'LLM_UNAVAILABLE' || data?.code === 'LLM_TIMEOUT') {
      return 'Trợ lý đang bận hoặc dịch vụ AI tạm thời giới hạn lượt gọi. Hãy thử lại sau ít phút.'
    }
    if (error.code === 'ECONNABORTED') {
      return 'Trợ lý trả lời quá lâu. Hãy thử lại.'
    }
  }
  return 'Chưa gửi được câu hỏi. Hãy thử lại.'
}

export type RichBlock =
  { type: 'p'; text: string } | { type: 'ul'; items: string[] } | { type: 'ol'; items: string[] }

/** The little markdown the assistant writes: paragraphs, "- " and "1. " lists (inline **bold** is done on render). */
export function richBlocks(text: string): RichBlock[] {
  const blocks: RichBlock[] = []
  let paragraph: string[] = []
  const flush = () => {
    if (paragraph.length) blocks.push({ type: 'p', text: paragraph.join(' ') })
    paragraph = []
  }
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim()
    const bullet = /^[-*•]\s+(.*)$/.exec(line)
    const numbered = /^\d+[.)]\s+(.*)$/.exec(line)
    if (bullet || numbered) {
      flush()
      const type = bullet ? 'ul' : 'ol'
      const item = (bullet ?? numbered)![1]
      const last = blocks[blocks.length - 1]
      if (last && last.type === type) last.items.push(item)
      else blocks.push({ type, items: [item] })
    } else if (!line) {
      flush()
    } else {
      paragraph.push(line)
    }
  }
  flush()
  return blocks
}

/** Splits "a **b** c" into text and bold parts. */
export function boldParts(text: string): { text: string; bold: boolean }[] {
  return text
    .split(/(\*\*[^*]+\*\*)/g)
    .filter(Boolean)
    .map((part) =>
      part.startsWith('**') && part.endsWith('**') && part.length > 4
        ? { text: part.slice(2, -2), bold: true }
        : { text: part, bold: false },
    )
}
