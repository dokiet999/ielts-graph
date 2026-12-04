import { beforeEach, describe, expect, it } from 'vitest'
import { answer, conversationOf, openConversation, resetChat } from './chat'
import { personalizationFixture } from './fixtures/personalization'
import { resetPracticeItems } from './practice'

describe('mock chatbot', () => {
  beforeEach(() => {
    resetChat()
    resetPracticeItems()
  })

  it('reopens the conversation of a context, and keeps it to its learner', () => {
    const c = openConversation('u1', 'SUBMISSION', 'sub-1', 'Bài W')
    expect(openConversation('u1', 'SUBMISSION', 'sub-1', null).id).toBe(c.id)
    expect(openConversation('u1', 'GENERAL', null, null).id).not.toBe(c.id)
    expect(conversationOf('u2', c.id)).toBeNull()
  })

  it('answers by intent, suggests practice saved to the list, and refuses out-of-scope questions', () => {
    const p = personalizationFixture({})
    const general = openConversation('u1', 'GENERAL', null, null)

    const article = answer('u1', general, 'Khi nào dùng the?', p).assistantMessage
    expect(article.intent).toBe('KNOWLEDGE')
    expect(article.citations[0].sourceType).toBe('LESSON')
    expect(article.resources[0].practiceItemId).toBeTruthy()

    // "thế nào" is not the English word "the"
    expect(
      answer('u1', general, 'Coherence band 7 khác band 6 thế nào?', p).assistantMessage
        .citations[0].id,
    ).toBe('rubric:CRIT_W_CC:7')
    expect(answer('u1', general, 'Mình nên luyện gì?', p).assistantMessage.intent).toBe(
      'WHAT_TO_PRACTICE',
    )
    const out = answer('u1', general, 'Giá vàng hôm nay?', p).assistantMessage
    expect(out.intent).toBe('OUT_OF_SCOPE')
    expect(out.resources).toEqual([])
    expect(general.messages).toHaveLength(8)
    expect(() => answer('u1', general, 'test [503]', p)).toThrow()
  })
})
