import { Chart } from 'chart.js'
import { categoryAxis, lineOptions, tooltipLabel, valueAxis } from './chart-common.ts'
import { nutritionData } from './chart-data.ts'
import { chartRows } from './chart-table.ts'
import { blue, brand } from './chart-theme.ts'

export function drawNutrition(canvas: HTMLCanvasElement) {
  const { labels, datasets: [intake, goal] } = nutritionData(chartRows('nutrition-days'))
  new Chart<'line'>(canvas, {
    type: 'line',
    data: {
      labels,
      datasets: [
        { ...intake, borderColor: brand, backgroundColor: brand, pointStyle: 'circle' },
        { ...goal, borderColor: blue, backgroundColor: blue, pointStyle: 'rectRot', borderDash: [5, 4] },
      ],
    },
    options: {
      ...lineOptions(item => tooltipLabel(item, 'kcal', String(item.raw), '　')),
      spanGaps: false,
      elements: { line: { borderWidth: 2 }, point: { radius: 4 } },
      scales: {
        x: { ...categoryAxis(), offset: true },
        y: { ...valueAxis(), beginAtZero: true },
      },
    },
  })
}
