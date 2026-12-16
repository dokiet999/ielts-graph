import { describe, expect, it } from 'vitest'
import { boldParts, richBlocks } from './chat'

describe('chat text', () => {
  it('reads paragraphs, bullet and numbered lists', () => {
    expect(richBlocks('Mở đầu\ncùng đoạn\n\n- a\n- b\n1. x\n2) y\nKết')).toEqual([
      { type: 'p', text: 'Mở đầu cùng đoạn' },
      { type: 'ul', items: ['a', 'b'] },
      { type: 'ol', items: ['x', 'y'] },
      { type: 'p', text: 'Kết' },
    ])
  })

  it('splits bold parts, leaving lone stars as text', () => {
    expect(boldParts('Dùng **the** khi **xác định**')).toEqual([
      { text: 'Dùng ', bold: false },
      { text: 'the', bold: true },
      { text: ' khi ', bold: false },
      { text: 'xác định', bold: true },
    ])
    expect(boldParts('a * b')).toEqual([{ text: 'a * b', bold: false }])
  })
})
