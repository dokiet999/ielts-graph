import { create } from 'zustand'
import type { ChatContextType } from '@/lib/types'

export interface ChatTarget {
  type: ChatContextType
  /** The graded attempt of a SUBMISSION chat. */
  id: string | null
  /** Shown in the panel header, e.g. "Bài Writing Task 2". */
  label: string | null
}

const GENERAL: ChatTarget = { type: 'GENERAL', id: null, label: null }

interface ChatState {
  open: boolean
  target: ChatTarget
  setOpen: (open: boolean) => void
  /** Opens the panel on a context, e.g. "Hỏi trợ lý về bài này" on a result page. */
  openFor: (target: ChatTarget) => void
  /** Back to the general conversation. */
  openGeneral: () => void
}

/** Not persisted: a page reload starts on the general conversation (its history is kept by the backend). */
export const useChatStore = create<ChatState>()((set) => ({
  open: false,
  target: GENERAL,
  setOpen: (open) => set({ open }),
  openFor: (target) => set({ open: true, target }),
  openGeneral: () => set({ open: true, target: GENERAL }),
}))
