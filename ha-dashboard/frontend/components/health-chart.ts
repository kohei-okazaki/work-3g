import {
  CategoryScale, Chart, Legend, LinearScale, LineController, LineElement, PointElement, Tooltip,
} from 'chart.js'

Chart.register(LineController, LineElement, PointElement, CategoryScale, LinearScale, Legend, Tooltip)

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
  const points = Array.from(canvas.querySelectorAll<HTMLElement>('[data-label]'), row => row.dataset)
  if (!points.length) return

  new Chart(canvas, {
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
            maxRotation: 0, autoSkipPadding: 12, maxTicksLimit: 6,
            callback(value) {
              return chartTick(this.getLabelForValue(Number(value)))
            },
          },
        },
        y: { ticks: { maxTicksLimit: 7 } },
      },
      plugins: {
        legend: { position: 'bottom', labels: { usePointStyle: true, boxWidth: 10, color: '#163c41' } },
        tooltip: {
          callbacks: {
            label: ({ dataset, raw }) => dataset.label + '：' + raw + (dataset.label === 'BMI' ? '' : ' kg'),
          },
        },
      },
    },
  })
}

// 軸だけを短縮し、ツールチップと代替テキストには元の日時を残す。
export function chartTick(label: string) {
  const date = /^\d{4}\/(\d{2}\/\d{2}) (\d{2}:\d{2}):\d{2}$/.exec(label)
  return date ? date.slice(1) : label
}
