import {
  CategoryScale, Chart, Legend, LinearScale, LineController, LineElement, PointElement, Tooltip,
} from 'chart.js'

Chart.register(LineController, LineElement, PointElement, CategoryScale, LinearScale, Legend, Tooltip)

const series = [
  { field: 'weight', label: '体重', color: '#6d36ad', pointStyle: 'circle' },
  { field: 'bmi', label: 'BMI', color: '#00796b', pointStyle: 'triangle' },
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

  const top = canvas.dataset.chart === 'top'
  const mobile = window.matchMedia('(max-width: 767.98px)')
  const showDates = () => !top || !mobile.matches
  const chart = new Chart(canvas, {
    type: 'line',
    data: chartData(points),
    options: {
      responsive: true,
      maintainAspectRatio: false,
      animation: false,
      interaction: { mode: 'index', intersect: false },
      scales: {
        x: { display: showDates(), ticks: { maxRotation: 0, autoSkipPadding: 16 } },
        y: { ticks: { maxTicksLimit: 7 } },
      },
      plugins: {
        legend: { position: 'bottom', labels: { usePointStyle: true, boxWidth: 10 } },
        tooltip: {
          callbacks: {
            label: ({ dataset, raw }) => dataset.label + '：' + raw + (dataset.label === 'BMI' ? '' : ' kg'),
          },
        },
      },
    },
    plugins: [{
      id: 'responsiveDates',
      afterDestroy: () => mobile.removeEventListener('change', updateAxis),
    }],
  })
  function updateAxis() {
    chart.options.scales!.x!.display = showDates()
    chart.update()
  }
  if (top) mobile.addEventListener('change', updateAxis)
}
