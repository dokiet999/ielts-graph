import { MessagesSquare } from 'lucide-react'
import { Button } from '@/components/ui/button'
import type { ChatContextType } from '@/lib/types'
import { useChatStore } from '@/stores/chat'

/** Opens the assistant on a context: a graded attempt ("Hỏi trợ lý về bài này") or the personalization page. */
export function AskAssistantButton({
  type,
  id = null,
  label = null,
  children = 'Hỏi trợ lý về bài này',
}: {
  type: ChatContextType
  id?: string | null
  label?: string | null
  children?: React.ReactNode
}) {
  const openFor = useChatStore((s) => s.openFor)
  return (
    <Button variant="soft" size="sm" onClick={() => openFor({ type, id, label })}>
      <MessagesSquare /> {children}
    </Button>
  )
}
