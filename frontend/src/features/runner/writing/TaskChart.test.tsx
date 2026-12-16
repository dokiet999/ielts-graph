import { describe, expect, it } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import type { Task1Chart } from '@/lib/types'
import { TaskChart } from './TaskChart'

const bar: Task1Chart = {
  type: 'bar',
  title: 'Women in five professions',
  unit: '%',
  categories: ['Teaching', 'Nursing'],
  series: [
    { name: '2000', values: [68, 90] },
    { name: '2020', values: [72, 86] },
  ],
}

describe('TaskChart', () => {
  it('draws a bar chart with every value in its label and a legend for two series', () => {
    render(<TaskChart chart={bar} />)

    expect(screen.getByText('Women in five professions')).toBeInTheDocument()
    expect(screen.getByRole('img')).toHaveAccessibleName(
      'Women in five professions: 2000 68, 90; 2020 72, 86',
    )
    expect(screen.getByText('Teaching')).toBeInTheDocument()
    expect(screen.getByText('2000')).toBeInTheDocument()
    expect(screen.getByText('2020')).toBeInTheDocument()
  })

  it('draws a line chart with negative values above an axis at zero', () => {
    render(
      <TaskChart
        chart={{
          type: 'line',
          title: 'Change',
          unit: 'points',
          categories: ['A', 'B', 'C'],
          series: [{ name: 'Change', values: [6, -1, 4] }],
        }}
      />,
    )
    expect(screen.getByRole('img')).toHaveAccessibleName('Change: Change 6, -1, 4')
    // One series: no legend box
    expect(screen.queryByRole('list')).not.toBeInTheDocument()
  })

  it('shows a pie with its shares, a table, a process and two maps', () => {
    render(
      <TaskChart
        chart={{
          type: 'mixed',
          title: 'Mixed',
          parts: [
            {
              type: 'pie',
              title: 'Spending',
              unit: '%',
              pies: [
                {
                  label: 'Income',
                  slices: [
                    { name: 'Rent', value: 60 },
                    { name: 'Food', value: 40 },
                  ],
                },
              ],
            },
            {
              type: 'table',
              title: 'Prices',
              unit: 'US dollars',
              columns: ['Price'],
              rows: [{ label: '2000', values: [1.5] }],
            },
            { type: 'process', title: 'Paper', steps: ['Collect', 'Sort'] },
            {
              type: 'map',
              title: 'Town',
              maps: [
                { label: '1995', features: ['Car park'] },
                { label: 'Today', features: ['Shopping centre'] },
              ],
            },
          ],
        }}
      />,
    )
    expect(screen.getByRole('img', { name: 'Income: Rent 60%, Food 40%' })).toBeInTheDocument()
    expect(screen.getByText('60%')).toBeInTheDocument()
    expect(within(screen.getByRole('table')).getByText('1.5')).toBeInTheDocument()
    expect(
      within(screen.getByRole('list', { name: 'Paper' })).getAllByRole('listitem'),
    ).toHaveLength(2)
    expect(
      within(screen.getByRole('region', { name: 'Today' })).getByText('Shopping centre'),
    ).toBeInTheDocument()
  })
})
