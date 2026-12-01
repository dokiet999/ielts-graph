import { ArrowDown } from 'lucide-react'
import type { Task1Chart } from '@/lib/types'

/** Categorical slots in a fixed order (globals.css --chart-1..6); a series keeps its slot. */
const COLORS = [1, 2, 3, 4, 5, 6].map((i) => `var(--chart-${i})`)
const W = 480
const H = 260
const PAD = { top: 16, right: 24, bottom: 40, left: 44 }

const fmt = (v: number) => (Number.isInteger(v) ? String(v) : v.toFixed(1))

/** 4-5 round ticks covering [lo, hi]. */
function ticks(lo: number, hi: number): number[] {
  const span = hi - lo || 1
  const raw = span / 4
  const mag = 10 ** Math.floor(Math.log10(raw))
  const step = [1, 2, 2.5, 5, 10].map((m) => m * mag).find((s) => s >= raw) ?? raw
  const out = [Math.floor(lo / step) * step]
  // The last tick is at or above the highest value, so no mark goes past the top of the axis
  while (out[out.length - 1] < hi) out.push(Math.round((out[out.length - 1] + step) * 1000) / 1000)
  return out
}

function Legend({ names }: { names: string[] }) {
  if (names.length < 2) return null
  return (
    <ul className="mt-2 flex flex-wrap justify-center gap-x-4 gap-y-1 text-xs text-foreground/80">
      {names.map((n, i) => (
        <li key={n} className="flex items-center gap-1.5">
          <span
            className="inline-block size-2.5 rounded-sm"
            style={{ background: COLORS[i % COLORS.length] }}
          />
          {n}
        </li>
      ))}
    </ul>
  )
}

function Axes({
  yTicks,
  y,
  labels,
  x,
}: {
  yTicks: number[]
  y: (v: number) => number
  labels: string[]
  x: (i: number) => number
}) {
  return (
    <g className="text-[11px]" fill="currentColor">
      {yTicks.map((t) => (
        <g key={t}>
          <line
            x1={PAD.left}
            x2={W - PAD.right}
            y1={y(t)}
            y2={y(t)}
            className={t === 0 ? 'stroke-foreground/40' : 'stroke-border'}
            strokeWidth={1}
          />
          <text x={PAD.left - 6} y={y(t) + 4} textAnchor="end" className="fill-muted-foreground">
            {fmt(t)}
          </text>
        </g>
      ))}
      {labels.map((l, i) => (
        <text
          key={l}
          x={x(i)}
          y={H - PAD.bottom + 16}
          textAnchor="middle"
          className="fill-muted-foreground"
        >
          {l}
        </text>
      ))}
    </g>
  )
}

function SeriesChart({ chart }: { chart: Extract<Task1Chart, { type: 'bar' | 'line' }> }) {
  const all = chart.series.flatMap((s) => s.values)
  // Bars start at zero; a line graph zooms on its range, as IELTS line graphs do
  const yTicks = ticks(
    chart.type === 'bar' ? Math.min(0, ...all) : Math.min(...all),
    Math.max(...all),
  )
  const lo = yTicks[0]
  const hi = yTicks[yTicks.length - 1]
  const plotW = W - PAD.left - PAD.right
  const plotH = H - PAD.top - PAD.bottom
  const y = (v: number) => PAD.top + plotH - ((v - lo) / (hi - lo || 1)) * plotH
  const n = chart.categories.length
  const band = plotW / n
  const x = (i: number) =>
    chart.type === 'bar'
      ? PAD.left + band * i + band / 2
      : PAD.left + (n === 1 ? plotW / 2 : (plotW * i) / (n - 1))
  const label = `${chart.title}: ${chart.series
    .map((s) => `${s.name} ${s.values.map(fmt).join(', ')}`)
    .join('; ')}`

  return (
    <div>
      <svg viewBox={`0 0 ${W} ${H}`} className="w-full" role="img" aria-label={label}>
        <Axes yTicks={yTicks} y={y} labels={chart.categories} x={x} />
        {chart.type === 'bar'
          ? chart.series.map((s, si) => {
              const groupW = Math.min(band * 0.7, 28 * chart.series.length)
              const barW = groupW / chart.series.length - 2
              return s.values.map((v, i) => {
                const left = PAD.left + band * i + (band - groupW) / 2 + si * (barW + 2)
                const top = Math.min(y(v), y(0))
                return (
                  <rect
                    key={`${s.name}-${i}`}
                    x={left}
                    y={top}
                    width={barW}
                    height={Math.max(1, Math.abs(y(v) - y(0)))}
                    rx={3}
                    fill={COLORS[si % COLORS.length]}
                  >
                    <title>{`${s.name}, ${chart.categories[i]}: ${fmt(v)}`}</title>
                  </rect>
                )
              })
            })
          : chart.series.map((s, si) => (
              <g key={s.name}>
                <polyline
                  points={s.values.map((v, i) => `${x(i)},${y(v)}`).join(' ')}
                  fill="none"
                  stroke={COLORS[si % COLORS.length]}
                  strokeWidth={2}
                />
                {s.values.map((v, i) => (
                  <circle
                    key={i}
                    cx={x(i)}
                    cy={y(v)}
                    r={4}
                    fill={COLORS[si % COLORS.length]}
                    className="stroke-surface"
                    strokeWidth={2}
                  >
                    <title>{`${s.name}, ${chart.categories[i]}: ${fmt(v)}`}</title>
                  </circle>
                ))}
              </g>
            ))}
      </svg>
      <Legend names={chart.series.map((s) => s.name)} />
    </div>
  )
}

function arc(cx: number, cy: number, r: number, start: number, end: number) {
  const p = (a: number) => [cx + r * Math.sin(a), cy - r * Math.cos(a)]
  const [x1, y1] = p(start)
  const [x2, y2] = p(end)
  return `M ${cx} ${cy} L ${x1} ${y1} A ${r} ${r} 0 ${end - start > Math.PI ? 1 : 0} 1 ${x2} ${y2} Z`
}

function PieChart({ chart }: { chart: Extract<Task1Chart, { type: 'pie' }> }) {
  const names = [...new Set(chart.pies.flatMap((p) => p.slices.map((s) => s.name)))]
  return (
    <div>
      <div className="flex flex-wrap justify-center gap-6">
        {chart.pies.map((pie) => {
          const total = pie.slices.reduce((s, x) => s + x.value, 0) || 1
          let angle = 0
          return (
            <figure key={pie.label} className="text-center">
              <svg
                viewBox="0 0 200 200"
                className="size-44"
                role="img"
                aria-label={`${pie.label}: ${pie.slices.map((s) => `${s.name} ${fmt(s.value)}%`).join(', ')}`}
              >
                {pie.slices.map((s) => {
                  const start = angle
                  angle += (s.value / total) * 2 * Math.PI
                  return (
                    <path
                      key={s.name}
                      d={arc(100, 100, 92, start, angle)}
                      fill={COLORS[names.indexOf(s.name) % COLORS.length]}
                      className="stroke-surface"
                      strokeWidth={2}
                    >
                      <title>{`${s.name}: ${fmt(s.value)}%`}</title>
                    </path>
                  )
                })}
              </svg>
              {chart.pies.length > 1 && (
                <figcaption className="text-sm font-medium">{pie.label}</figcaption>
              )}
            </figure>
          )
        })}
      </div>
      <ul className="mt-3 flex flex-wrap justify-center gap-x-4 gap-y-1 text-xs text-foreground/80">
        {names.map((n, i) => (
          <li key={n} className="flex items-center gap-1.5 whitespace-nowrap">
            <span
              className="inline-block size-2.5 shrink-0 rounded-sm"
              style={{ background: COLORS[i % COLORS.length] }}
            />
            {n}
            {chart.pies.length === 1 && (
              <span className="tabular-nums text-muted-foreground">
                {fmt(chart.pies[0].slices.find((s) => s.name === n)?.value ?? 0)}%
              </span>
            )}
          </li>
        ))}
      </ul>
    </div>
  )
}

function DataTable({ chart }: { chart: Extract<Task1Chart, { type: 'table' }> }) {
  return (
    <div className="overflow-x-auto">
      <table className="w-full text-sm">
        <thead>
          <tr className="border-b">
            <th className="px-3 py-2 text-left font-medium text-muted-foreground">
              {chart.unit ? `(${chart.unit})` : ''}
            </th>
            {chart.columns.map((c) => (
              <th key={c} className="px-3 py-2 text-right font-semibold">
                {c}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {chart.rows.map((r) => (
            <tr key={r.label} className="border-b last:border-0">
              <th scope="row" className="px-3 py-2 text-left font-medium">
                {r.label}
              </th>
              {r.values.map((v, i) => (
                <td key={i} className="px-3 py-2 text-right tabular-nums">
                  {fmt(v)}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function Process({ chart }: { chart: Extract<Task1Chart, { type: 'process' }> }) {
  return (
    <ol className="space-y-1" aria-label={chart.title}>
      {chart.steps.map((step, i) => (
        <li key={i} className="flex flex-col items-center">
          <div className="flex w-full items-center gap-3 rounded-xl border bg-background px-3 py-2 text-sm">
            <span className="flex size-6 shrink-0 items-center justify-center rounded-full bg-primary-soft text-xs font-semibold text-primary">
              {i + 1}
            </span>
            {step}
          </div>
          {i < chart.steps.length - 1 && (
            <ArrowDown className="my-0.5 size-4 text-muted-foreground" aria-hidden />
          )}
        </li>
      ))}
    </ol>
  )
}

function Maps({ chart }: { chart: Extract<Task1Chart, { type: 'map' }> }) {
  return (
    <div className="grid gap-3 sm:grid-cols-2">
      {chart.maps.map((m) => (
        <section key={m.label} aria-label={m.label} className="rounded-xl border bg-background p-3">
          <p className="mb-2 font-semibold">{m.label}</p>
          <ul className="list-disc space-y-1 pl-5 text-sm">
            {m.features.map((f) => (
              <li key={f}>{f}</li>
            ))}
          </ul>
        </section>
      ))}
    </div>
  )
}

function ChartBody({ chart }: { chart: Task1Chart }) {
  switch (chart.type) {
    case 'bar':
    case 'line':
      return <SeriesChart chart={chart} />
    case 'pie':
      return <PieChart chart={chart} />
    case 'table':
      return <DataTable chart={chart} />
    case 'process':
      return <Process chart={chart} />
    case 'map':
      return <Maps chart={chart} />
    case 'mixed':
      return (
        <div className="space-y-5">
          {chart.parts.map((p, i) => (
            <TaskChart key={i} chart={p} />
          ))}
        </div>
      )
  }
}

/** The chart, table, process or map of a Writing Task 1 prompt (exercises.content.chart). */
export function TaskChart({ chart }: { chart: Task1Chart }) {
  return (
    <figure className="rounded-2xl border bg-surface p-4">
      <figcaption className="mb-3 text-center text-sm font-semibold">
        {chart.title}
        {'unit' in chart && chart.unit && chart.type !== 'pie' && chart.type !== 'table' && (
          <span className="font-normal text-muted-foreground"> ({chart.unit})</span>
        )}
      </figcaption>
      <ChartBody chart={chart} />
    </figure>
  )
}
