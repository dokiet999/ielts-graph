import { MessagesSquare, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { useChatStore } from '@/stores/chat'
import { ChatPanel } from './ChatPanel'

/** Floating button of the assistant on every learner page (not in the exercise runner, so not in a final test). */
export function ChatWidget() {
  const { open, setOpen } = useChatStore()
  return (
    <>
      {open && <ChatPanel />}
      <Button
        className="fixed bottom-6 right-4 z-40 h-12 rounded-full px-5 shadow-lg sm:right-6"
        onClick={() => setOpen(!open)}
        aria-label={open ? 'Đóng trợ lý' : 'Mở trợ lý luyện IELTS'}
        aria-expanded={open}
      >
        {open ? <X /> : <MessagesSquare />}
        <span className="hidden sm:inline">{open ? 'Đóng' : 'Trợ lý'}</span>
      </Button>
    </>
  )
}
