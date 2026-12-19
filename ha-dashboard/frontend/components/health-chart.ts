import {
  CategoryScale, Chart, LinearScale, LineController, LineElement, PointElement, Tooltip,
} from 'chart.js'

Chart.register(LineController, LineElement, PointElement, CategoryScale, LinearScale, Tooltip)

const series = [
  { field: 'weight', label: '体重', color: '#00776c', pointStyle: 'circle' },
  { field: 'bmi', label: 'BMI', color: '#6948b8', pointStyle: 'triangle' },
  { field: 'standardWeight', label: '標準体重', color: '#c04a0b', pointStyle: 'rect' },
] as const

export function chartData(points: DOMStringMap[]) {
  return {
    labels: points.map(point => point.label),
    datasets: series.map(({ field, label, color, pointStyle }) => ({
      label, pointStyle, borderColor: color, backgroundColor: color,
      data: points.map(point => point[field] == null ? null : Number(point[field])),
    })),
  }
}

export function drawHealthChart(canvas: HTMLCanvasElement) {
  Chart.getChart(canvas)?.destroy()
  const points = Array.from(document.querySelectorAll<HTMLElement>('#chart-data tr[data-label]'), row => row.dataset)
  if (!points.length) return

  const chart = new Chart(canvas, {
    type: 'line',
    data: chartData(points),
    options: {
      responsive: true,
      maintainAspectRatio: false,
      animation: false,
      interaction: { mode: 'index', intersect: false },
      scales: {
        x: {
          grid: { display: false },
          ticks: {
            color: '#49656b', font: { size: 14 },
            maxRotation: 0, autoSkipPadding: 12, maxTicksLimit: 6,
            callback(value) {
              return chartTick(this.getLabelForValue(Number(value)))
            },
          },
        },
        y: { ticks: { maxTicksLimit: 7, color: '#49656b', font: { size: 14 } } },
      },
      plugins: {
        tooltip: {
          callbacks: {
            label: ({ dataset, raw }) => dataset.label + '：' + raw + (dataset.label === 'BMI' ? '' : ' kg'),
          },
        },
      },
    },
  })

  // 凡例はキーボードでも切り替えられる HTML ボタンにする。
  for (const button of document.querySelectorAll<HTMLButtonElement>('[data-series]')) {
    const index = series.findIndex(item => item.field === button.dataset.series)
    if (index < 0) continue
    button.disabled = false
    button.onclick = () => {
      const visible = !chart.isDatasetVisible(index)
      chart.setDatasetVisibility(index, visible)
      chart.update()
      button.setAttribute('aria-pressed', String(visible))
    }
  }
}

// 軸だけを短縮し、ツールチップと代替テキストには元の日時を残す。
export function chartTick(label: string) {
  const date = /^\d{4}\/(\d{2}\/\d{2}) (\d{2}:\d{2}):\d{2}$/.exec(label)
  return date ? date.slice(1) : label
}
