import { useState } from 'react'
import { Lightbulb } from 'lucide-react'
import { Button } from '@/components/ui/button'

/** Improvements shown before "see more". */
const IMPROVEMENTS_SHOWN = 3

/** What the AI says to improve: the first few, the rest on demand. */
export function Improvements({ items }: { items: string[] }) {
  const [all, setAll] = useState(false)
  const shown = all ? items : items.slice(0, IMPROVEMENTS_SHOWN)
  return (
    <div className="card p-5">
      <h3 className="flex items-center gap-2 font-semibold">
        <Lightbulb className="size-4 text-warning" /> Cần cải thiện
      </h3>
      <ul className="mt-3 list-disc space-y-1.5 pl-5 text-sm leading-relaxed">
        {shown.map((item, i) => (
          <li key={i}>{item}</li>
        ))}
      </ul>
      {items.length > IMPROVEMENTS_SHOWN && (
        <Button size="sm" variant="link" className="mt-1 px-0" onClick={() => setAll((v) => !v)}>
          {all ? 'Thu gọn' : `Xem thêm ${items.length - IMPROVEMENTS_SHOWN} ý`}
        </Button>
      )}
    </div>
  )
}
