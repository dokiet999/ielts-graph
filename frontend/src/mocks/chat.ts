import type {
  ChatCitation,
  ChatContextType,
  ChatConversation,
  ChatIntent,
  ChatMessage,
  ChatSuggestedPractice,
  Personalization,
} from '@/lib/types'
import { savePracticeItem } from './practice'

/**
 * Mock of the chatbot (/api/chat): same contract as the backend, with canned answers instead of GraphRAG and
 * Gemini. Put `[503]` in a question to see how the panel handles an unavailable AI service.
 */
const conversations = new Map<string, ChatConversation & { userId: string }>()

export function resetChat() {
  conversations.clear()
}

export function openConversation(
  userId: string,
  contextType: ChatContextType,
  contextId: string | null,
  title: string | null,
): ChatConversation {
  const existing = [...conversations.values()].find(
    (c) => c.userId === userId && c.contextType === contextType && c.contextId === contextId,
  )
  if (existing) return existing
  const now = new Date().toISOString()
  const conversation = {
    id: `chat-${crypto.randomUUID()}`,
    userId,
    contextType,
    contextId,
    title,
    messages: [],
    createdAt: now,
    updatedAt: now,
  }
  conversations.set(conversation.id, conversation)
  return conversation
}

export function conversationOf(userId: string, id: string) {
  const c = conversations.get(id)
  return c && c.userId === userId ? c : null
}

const message = (
  role: ChatMessage['role'],
  content: string,
  extra: Partial<ChatMessage> = {},
): ChatMessage => ({
  id: `msg-${crypto.randomUUID()}`,
  role,
  content,
  intent: null,
  citations: [],
  resources: [],
  createdAt: new Date().toISOString(),
  ...extra,
})

const fold = (text: string) =>
  text
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/[đĐ]/g, 'd')
    .toLowerCase()

const OUT_OF_SCOPE_WORDS = ['thoi tiet', 'gia vang', 'bong da', 'chung khoan', 'nau an', 'bitcoin']
const PRACTICE_WORDS = [
  'luyen',
  'nen hoc',
  'tap gi',
  'yeu nhat',
  'cai thien',
  'lo trinh',
  'len band',
]

const ARTICLE: ChatCitation = {
  id: 'lesson:RES_LESSON_ARTICLE_01#1',
  title: 'Mạo từ',
  sourceType: 'LESSON',
  sourceId: 'RES_LESSON_ARTICLE_01',
}
const GRA_6: ChatCitation = {
  id: 'band:BD_W_GRA_6',
  title: 'Writing · Grammatical Range & Accuracy · band 6',
  sourceType: 'BAND_DESCRIPTOR',
  sourceId: 'BD_W_GRA_6',
}
const CC_7: ChatCitation = {
  id: 'rubric:CRIT_W_CC:7',
  title: 'Rubric Writing · Coherence and Cohesion · band 7',
  sourceType: 'RUBRIC',
  sourceId: 'CRIT_W_CC',
}

/** Throws a status for `[503]`, else answers like the backend would. */
export function answer(
  userId: string,
  conversation: ChatConversation,
  text: string,
  personalization: Personalization,
): { userMessage: ChatMessage; assistantMessage: ChatMessage } {
  if (text.includes('[503]')) throw new Error('LLM_UNAVAILABLE')
  const q = fold(text)
  let intent: ChatIntent =
    conversation.contextType === 'SUBMISSION'
      ? 'MY_SUBMISSION'
      : conversation.contextType === 'PERSONALIZATION' || PRACTICE_WORDS.some((w) => q.includes(w))
        ? 'WHAT_TO_PRACTICE'
        : 'KNOWLEDGE'
  let content: string
  let citations: ChatCitation[] = []
  let suggest = false
  if (OUT_OF_SCOPE_WORDS.some((w) => q.includes(w))) {
    intent = 'OUT_OF_SCOPE'
    content = 'Mình chỉ hỗ trợ các câu hỏi về luyện thi IELTS và bài luyện trên hệ thống thôi nhé.'
    // The English word "the" (not "thế", which folds to "the")
  } else if (q.includes('mao tu') || /(^|[^\p{L}])the([^\p{L}]|$)/u.test(text.toLowerCase())) {
    citations = [ARTICLE]
    suggest = true
    content =
      'Dùng **the** khi người đọc biết bạn đang nói tới cái nào:\n- đã nhắc trước đó;\n- chỉ có một (the government);\n- có cụm xác định phía sau (**the number of** students).\n\nKhi nói chung với danh từ số nhiều hoặc không đếm được thì **không** dùng mạo từ: *Technology is changing education*.'
  } else if (intent === 'MY_SUBMISSION') {
    citations = [GRA_6]
    suggest = true
    content =
      'Grammar đang là tiêu chí kéo điểm tổng xuống. Band 6 cần **kết hợp câu đơn và câu phức**, lỗi không làm khó hiểu.\n\nTrong bài bạn có 2 lỗi mạo từ, ví dụ "the technology is…" nói về công nghệ nói chung nên bỏ **the**.\n\nBước tiếp theo: làm bài luyện mạo từ bên dưới, rồi viết lại đoạn mở bài.'
  } else if (intent === 'WHAT_TO_PRACTICE') {
    suggest = true
    content =
      'Theo hồ sơ của bạn, nên ưu tiên:\n1. **Kết hợp từ (collocation)**: lỗi lặp lại nhiều nhất ở Lexical Resource.\n2. **Câu phức**: band mục tiêu cần câu đa dạng hơn.\n\nBắt đầu với bài luyện bên dưới.'
  } else {
    citations = [CC_7]
    content =
      'Coherence band 7 cần **trình tự ý rõ ràng** và dùng từ nối **linh hoạt**, có thể còn vài chỗ dùng chưa chuẩn. Band 6 thì liên kết **máy móc** hoặc lạm dụng từ nối.'
  }

  const resources: ChatSuggestedPractice[] = []
  if (suggest && intent !== 'OUT_OF_SCOPE') {
    const weakness = personalization.skills[0]?.weaknesses[0]
    const r = weakness?.resources.find((x) => x.exerciseId)
    if (weakness && r?.exerciseId) {
      const item = savePracticeItem(
        userId,
        {
          resourceId: r.resourceId,
          skill: 'SKILL_W',
          mode: 'REPAIR',
          errorType: weakness.errorType.id,
        },
        personalization,
      )
      resources.push({
        resourceId: r.resourceId,
        nameVi: r.nameVi,
        nameEn: r.nameEn,
        kind: r.kind ?? null,
        exerciseId: r.exerciseId,
        practiceItemId: item.id,
        errorType: weakness.errorType.id,
        errorName: weakness.errorType.nameVi,
      })
    }
  }

  const userMessage = message('USER', text.trim())
  const assistantMessage = message('ASSISTANT', content, { intent, citations, resources })
  conversation.messages.push(userMessage, assistantMessage)
  conversation.updatedAt = assistantMessage.createdAt
  if (!conversation.title) conversation.title = text.trim().slice(0, 80)
  return { userMessage, assistantMessage }
}
