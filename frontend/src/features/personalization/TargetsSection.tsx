import { Goal, Sparkles } from 'lucide-react'
import { SectionLabel } from '@/components/PageHeading'
import { Button } from '@/components/ui/button'
import { Select } from '@/components/ui/select'
import { errorMessage } from '@/lib/api'
import { formatBand } from '@/lib/band'
import { TARGET_BANDS } from '@/lib/personalization'
import { useSetTargetBand } from '@/lib/queries'
import type { SkillTarget, Targets, TargetSkill } from '@/lib/types'
import { SKILL_LABEL } from '@/lib/utils'

function BandSelect({
  id,
  label,
  value,
  disabled,
  onChange,
}: {
  id: string
  label: string
  value: number | null
  disabled: boolean
  onChange: (band: number) => void
}) {
  return (
    <Select
      id={id}
      aria-label={label}
      className="w-28"
      value={value ?? ''}
      disabled={disabled}
      onChange={(e) => e.target.value && onChange(Number(e.target.value))}
    >
      <option value="">Chưa chọn</option>
      {TARGET_BANDS.map((b) => (
        <option key={b} value={b}>
          {b.toFixed(1)}
        </option>
      ))}
    </Select>
  )
}

/**
 * Overall target and the target of each skill. The overall band is the mean of the four skills rounded to the
 * nearest half band, so strong skills let the weaker ones stay below the overall target: the backend suggests
 * that split.
 */
export function TargetsSection({ targets }: { targets: Targets }) {
  const setTarget = useSetTargetBand()
  const set = (skill: TargetSkill, targetBand: number) => setTarget.mutate({ skill, targetBand })
  const pending = (s: SkillTarget) => s.suggestedBand !== null && s.suggestedBand !== s.targetBand
  const toApply = targets.skills.filter(pending)

  const applySuggestions = async () => {
    for (const s of toApply) {
      await setTarget.mutateAsync({ skill: s.skill, targetBand: s.suggestedBand! })
    }
  }

  return (
    <section aria-labelledby="targets-heading" className="mb-8">
      <SectionLabel>
        <span id="targets-heading" className="flex items-center gap-2">
          <Goal className="size-4" /> Mục tiêu band
        </span>
      </SectionLabel>
      <div className="card space-y-4 p-5">
        <div className="flex flex-wrap items-end gap-6">
          <div>
            <label htmlFor="overall-target" className="text-sm text-muted-foreground">
              Band tổng mục tiêu
            </label>
            <div className="mt-1">
              <BandSelect
                id="overall-target"
                label="Band tổng mục tiêu"
                value={targets.overallTarget}
                disabled={setTarget.isPending}
                onChange={(b) => set('OVERALL', b)}
              />
            </div>
          </div>
          {targets.currentOverall !== null && (
            <div>
              <p className="text-sm text-muted-foreground">Band tổng hiện tại</p>
              <p className="text-2xl font-bold">{formatBand(targets.currentOverall)}</p>
            </div>
          )}
          <p
            className="min-w-0 flex-1 text-xs text-muted-foreground"
            title="Kỹ năng nào đang mạnh sẽ bù cho kỹ năng yếu, nên không phải kỹ năng nào cũng cần đạt bằng band tổng."
          >
            Band tổng = trung bình 4 kỹ năng, làm tròn đến 0.5.
          </p>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b text-left text-muted-foreground">
                <th className="py-2 pr-3 font-medium">Kỹ năng</th>
                <th className="py-2 pr-3 font-medium">Hiện tại</th>
                <th className="py-2 pr-3 font-medium">Gợi ý</th>
                <th className="py-2 font-medium">Mục tiêu của bạn</th>
              </tr>
            </thead>
            <tbody>
              {targets.skills.map((s) => (
                <tr key={s.skill} className="border-b last:border-0">
                  <th scope="row" className="py-2 pr-3 text-left font-medium">
                    {SKILL_LABEL[s.skill]}
                  </th>
                  <td className="py-2 pr-3 tabular-nums">
                    {s.currentBand !== null ? formatBand(s.currentBand) : 'Chưa có bài'}
                  </td>
                  <td className="py-2 pr-3 tabular-nums">
                    {s.suggestedBand !== null ? formatBand(s.suggestedBand) : '—'}
                  </td>
                  <td className="py-2">
                    <BandSelect
                      id={`target-${s.skill}`}
                      label={`Mục tiêu ${SKILL_LABEL[s.skill]}`}
                      value={s.targetBand}
                      disabled={setTarget.isPending}
                      onChange={(b) => set(s.skill, b)}
                    />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        {targets.overallTarget === null ? (
          <p className="text-sm text-muted-foreground">
            Chọn band tổng mục tiêu để hệ thống gợi ý mục tiêu cho từng kỹ năng.
          </p>
        ) : (
          toApply.length > 0 && (
            <Button size="sm" onClick={applySuggestions} disabled={setTarget.isPending}>
              <Sparkles /> Dùng mục tiêu gợi ý
            </Button>
          )
        )}
        {setTarget.isError && (
          <p className="text-sm text-danger">{errorMessage(setTarget.error)}</p>
        )}
      </div>
    </section>
  )
}
