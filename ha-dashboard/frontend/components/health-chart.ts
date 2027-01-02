import {
  BarController, BarElement, CategoryScale, Chart, Filler, LinearScale, LineController, LineElement, PointElement, Tooltip,
} from 'chart.js'
import { drawAnalysis } from './charts/analysis-chart.ts'
import { chartRows } from './charts/chart-table.ts'
import { tickColor } from './charts/chart-theme.ts'
import { drawNutrition } from './charts/nutrition-chart.ts'
import { drawOverview } from './charts/overview-chart.ts'
import { drawReference } from './charts/reference-chart.ts'
import { drawWorkout } from './charts/workout-chart.ts'

// 遅延読み込みされたモジュールで、ページ内の全グラフに対して一度だけ登録する。
Chart.register(LineController, LineElement, PointElement, BarController, BarElement, CategoryScale, LinearScale, Tooltip, Filler)

document.addEventListener('themechange', () => {
  for (const chart of Object.values(Chart.instances)) {
    if (!chart.canvas.isConnected) {
      chart.destroy()
      continue
    }
    // 軸タイトルの色は目盛りと異なり、色を返す関数を指定できない。
    const y = chart.options.scales?.y
    if (y && 'title' in y && y.title?.display) y.title.color = tickColor()
    chart.update('none')
  }
})

window.addEventListener('pagehide', event => {
  // 戻る・進むで復元されるページでは、選択中の指標と系列も保持する。
  if (!event.persisted) {
    for (const chart of Object.values(Chart.instances)) chart.destroy()
  }
})

export function drawHealthChart(canvas: HTMLCanvasElement) {
  Chart.getChart(canvas)?.destroy()
  switch (canvas.dataset.chart) {
    case 'workout': return drawWorkout(canvas)
    case 'nutrition': return drawNutrition(canvas)
    case 'analysis': return drawAnalysis(canvas)
    case 'top':
    case 'reference': {
      const points = chartRows('chart-data')
      if (!points.length) return
      return canvas.dataset.chart === 'top' ? drawOverview(canvas, points) : drawReference(canvas, points)
    }
  }
}
