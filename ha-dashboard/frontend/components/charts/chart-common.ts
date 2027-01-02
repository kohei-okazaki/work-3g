import type { Chart, Scale, TooltipItem } from 'chart.js'
import { chartTick, formatValue, measurements } from './chart-data.ts'
import { gridColor, tickColor } from './chart-theme.ts'

export const baseOptions = { responsive: true, maintainAspectRatio: false, animation: false } as const

// Chart.js が設定を書き換えるため、軸とツールチップはグラフごとに作る。
export function lineOptions(label: (item: TooltipItem<'line'>) => string) {
  return {
    ...baseOptions,
    interaction: { mode: 'index' as const, intersect: false },
    plugins: { tooltip: { callbacks: { label } } },
  }
}

export function tooltipLabel({ dataset, raw }: TooltipItem<'line'>, unit: string, value = String(raw), separator = '：') {
  return dataset.label + separator + formatValue(value, unit)
}

export function timeTick(this: Scale, value: string | number) {
  return chartTick(this.getLabelForValue(Number(value)))
}

export function categoryAxis() {
  return { grid: { display: false }, ticks: { color: tickColor, maxTicksLimit: 5, maxRotation: 30 } }
}

export function valueAxis() {
  return { grid: { color: gridColor }, ticks: { color: tickColor, maxTicksLimit: 6 } }
}

// TOP と照会で代替表と同じ順の指標をボタンに対応付ける。
export function measurementButtons(canvas: HTMLCanvasElement) {
  const buttons = document.querySelectorAll<HTMLButtonElement>('[data-series]')
  return Array.from(buttons).filter(button => button.getAttribute('aria-controls') === canvas.id)
    .map(button => ({ button, index: measurements.findIndex(item => item.field === button.dataset.series) }))
    .filter(({ index }) => index >= 0)
}

export function toggleSeries(chart: Chart<'line'>, button: HTMLButtonElement, index: number) {
  const visible = !chart.isDatasetVisible(index)
  chart.setDatasetVisibility(index, visible)
  chart.update()
  button.setAttribute('aria-pressed', String(visible))
}
