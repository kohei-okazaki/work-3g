import { Chart } from 'chart.js'
import { baseOptions, categoryAxis, valueAxis } from './chart-common.ts'
import { workoutData } from './chart-data.ts'
import { blue, brand } from './chart-theme.ts'

export function drawWorkout(canvas: HTMLCanvasElement) {
  const table = document.getElementById(canvas.dataset.table!) as HTMLTableElement
  const column = Number(canvas.dataset.column)
  const { labels, values } = workoutData(Array.from(table.tBodies[0]!.rows, row => ({
    label: row.cells[0]!.textContent, value: row.cells[column]!.textContent,
  })))
  if (values.every(value => value == null)) {
    canvas.parentElement!.hidden = true
    canvas.closest('figure')!.querySelector('figcaption')!.textContent = canvas.getAttribute('aria-label') + ' ・ 未測定'
    return
  }
  const bars = canvas.dataset.kind === 'bar'
  const y = valueAxis()
  new Chart(canvas, {
    type: bars ? 'bar' : 'line',
    data: {
      labels,
      datasets: [{
        label: canvas.getAttribute('aria-label')!, data: values,
        backgroundColor: bars ? brand : blue, borderColor: blue,
        borderWidth: 2, pointRadius: labels.length > 50 ? 2 : 4, maxBarThickness: 44,
      }],
    },
    options: {
      ...baseOptions,
      scales: {
        x: categoryAxis(),
        y: { ...y, beginAtZero: bars, ticks: { ...y.ticks, precision: bars ? 0 : 2 } },
      },
    },
  })
}
