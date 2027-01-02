import { Chart } from 'chart.js'
import { lineOptions, measurementButtons, timeTick, toggleSeries, tooltipLabel } from './chart-common.ts'
import { chartData, measurements, type HealthRow } from './chart-data.ts'
import { gridColor, measurementColors, tickColor } from './chart-theme.ts'

export function drawReference(canvas: HTMLCanvasElement, points: HealthRow[]) {
  const { labels, datasets } = chartData(points)
  const chart = new Chart<'line'>(canvas, {
    type: 'line',
    data: {
      labels,
      datasets: datasets.map((line, index) => {
        const { field } = measurements[index]!
        const color = measurementColors[field]
        const pointStyle = field === 'bmi' ? 'triangle' : field === 'standardWeight' ? 'rect' : 'circle'
        return { ...line, pointStyle, borderColor: color, backgroundColor: color }
      }),
    },
    options: {
      ...lineOptions(item => tooltipLabel(item, measurements[item.datasetIndex]!.unit)),
      scales: {
        x: {
          grid: { display: false },
          ticks: {
            color: tickColor, font: { size: 14 }, maxRotation: 0,
            autoSkipPadding: 12, maxTicksLimit: 6, callback: timeTick,
          },
        },
        y: { grid: { color: gridColor }, ticks: { maxTicksLimit: 7, color: tickColor, font: { size: 14 } } },
      },
    },
  })

  // 凡例は Enter・Space でも操作できる HTML ボタンにする。
  for (const { button, index } of measurementButtons(canvas)) {
    button.disabled = false
    button.setAttribute('aria-pressed', 'true')
    button.onclick = () => toggleSeries(chart, button, index)
  }
}
