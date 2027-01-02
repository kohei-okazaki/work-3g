import { Chart } from 'chart.js'
import { lineOptions, toggleSeries, tooltipLabel, valueAxis } from './chart-common.ts'
import { analysisData, monthDay, type AnalysisMetric } from './chart-data.ts'
import { chartRows } from './chart-table.ts'
import { blue, bmi, brand, goal, tickColor } from './chart-theme.ts'

const styles = {
  weight: { color: brand, key: 'text-brand', symbol: '━━', dash: [] },
  week: { color: bmi, key: 'text-bmi', symbol: '╍╍', dash: [7, 3] },
  month: { color: blue, key: 'text-chart-blue', symbol: '┄┄', dash: [2, 3] },
  goal: { color: goal, key: 'text-goal', symbol: '╌╌', dash: [10, 4] },
  bmi: { color: bmi, key: 'text-bmi', symbol: '━━', dash: [] },
  difference: { color: goal, key: 'text-goal', symbol: '━━', dash: [] },
}

export function drawAnalysis(canvas: HTMLCanvasElement) {
  const points = chartRows('daily-data')
  const range = { start: canvas.dataset.start!, end: canvas.dataset.end!, goal: canvas.dataset.goal }
  const select = document.querySelector<HTMLSelectElement>('#analysis-metric')!
  const legend = document.getElementById('analysis-legend')!
  const metric = (): AnalysisMetric => select.value === 'bmi' || select.value === 'difference' ? select.value : 'weight'
  const axisTitle = () => metric() === 'bmi' ? 'BMI' : 'kg'

  function chartLines() {
    const data = analysisData(points, range, metric())
    return {
      labels: data.labels,
      datasets: data.datasets.map(line => {
        const { color, dash } = styles[line.field]
        return {
          ...line, borderColor: color, backgroundColor: color, borderDash: dash, borderWidth: 2,
          pointRadius: line.field === 'goal' ? 0 : points.length > 90 ? 1.5 : 3,
        }
      }),
    }
  }

  const initial = chartLines()
  const chart = new Chart(canvas, {
    type: 'line',
    data: initial,
    options: {
      ...lineOptions(item => tooltipLabel(item, metric() === 'bmi' ? '' : 'kg')),
      spanGaps: true,
      scales: {
        x: {
          grid: { display: false },
          ticks: {
            color: tickColor, maxRotation: 0, maxTicksLimit: 6, autoSkipPadding: 12,
            callback(value) { return monthDay(this.getLabelForValue(Number(value))) },
          },
        },
        y: { ...valueAxis(), title: { display: true, color: tickColor(), text: axisTitle() } },
      },
    },
  })

  function renderLegend({ datasets }: ReturnType<typeof chartLines>) {
    legend.replaceChildren()
    datasets.forEach((dataset, index) => {
      const button = document.createElement('button')
      button.type = 'button'
      button.className = 'ui-series'
      button.setAttribute('aria-controls', canvas.id)
      button.setAttribute('aria-label', '期間分析の' + dataset.label + 'を表示')
      button.setAttribute('aria-pressed', 'true')
      const key = document.createElement('span')
      key.setAttribute('aria-hidden', 'true')
      const style = styles[dataset.field]
      key.className = style.key
      key.textContent = style.symbol
      button.append(key, ' ' + dataset.label)
      button.onclick = () => toggleSeries(chart, button, index)
      legend.append(button)
    })
    canvas.setAttribute('aria-label', select.selectedOptions[0]!.text + 'の推移')
  }
  renderLegend(initial)
  select.disabled = false
  select.onchange = () => {
    const lines = chartLines()
    chart.data = lines
    chart.data.datasets.forEach((_, index) => chart.setDatasetVisibility(index, true))
    chart.options.scales!.y!.title!.text = axisTitle()
    chart.update()
    renderLegend(lines)
  }
}
