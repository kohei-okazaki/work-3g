import {
  CategoryScale, Chart, Filler, LinearScale, LineController, LineElement, PointElement, Tooltip,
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
  if (canvas.dataset.chart === 'top') return drawOverview(canvas, points)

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

// 狭い画面で直前の点を覆わないよう、吹き出しと水平位置が重なる点を避ける。
export function calloutPosition(heights: number[], bottom: number) {
  const above = Math.min(...heights) - 44
  const below = Math.max(...heights) + 16
  if (above >= 0 || below + 28 > bottom) return { top: Math.max(0, above), above: true }
  return { top: below, above: false }
}

function drawOverview(canvas: HTMLCanvasElement, points: DOMStringMap[]) {
  Chart.register(Filler)
  const data = chartData(points)
  const colors = getComputedStyle(canvas)
  const palette = ['--color-weight', '--color-bmi', '--color-goal'].map(name => colors.getPropertyValue(name).trim())
  const buttons = document.querySelectorAll<HTMLButtonElement>('[data-series]')
  const last = points.length - 1
  let selected = 0
  let fade: Animation | undefined
  const unit = () => series[selected]!.field === 'bmi' ? '' : ' kg'
  const dataset = () => {
    const color = palette[selected]!
    return {
      ...data.datasets[selected]!, borderColor: color, borderWidth: 3, tension: 0.32,
      fill: 'start' as const, pointBorderWidth: 2, pointHoverRadius: 6,
      pointRadius: points.map((_, index) => index === last ? 6 : 4),
      pointBackgroundColor: points.map((_, index) => index === last ? color : '#fff'),
      pointBorderColor: points.map((_, index) => index === last ? '#fff' : color),
      pointStyle: 'circle' as const,
    }
  }

  const chart = new Chart<'line'>(canvas, {
    type: 'line',
    data: { labels: data.labels, datasets: [dataset()] },
    options: {
      responsive: true, maintainAspectRatio: false,
      animation: false,
      interaction: { mode: 'index', intersect: false },
      layout: { padding: { top: 10, right: 10 } },
      scales: {
        x: {
          offset: points.length === 1, grid: { display: false }, border: { display: false },
          ticks: {
            maxRotation: 0, autoSkipPadding: 10, color: '#52686c',
            callback(value) { return chartTick(this.getLabelForValue(Number(value))) },
          },
        },
        y: {
          grace: '8%', grid: { color: '#dce8e6' }, border: { display: false, dash: [4, 4] },
          ticks: { maxTicksLimit: 6, color: '#52686c', padding: 8 },
        },
      },
      plugins: {
        tooltip: {
          callbacks: {
            label: ({ dataIndex, dataset }) =>
              dataset.label + '：' + points[dataIndex]![series[selected]!.field] + unit(),
          },
        },
      },
    },
    plugins: [{
      id: 'overview',
      beforeDatasetsDraw(chart) {
        const { chartArea, ctx } = chart
        const gradient = ctx.createLinearGradient(0, chartArea.top, 0, chartArea.bottom)
        gradient.addColorStop(0, palette[selected] + '38')
        gradient.addColorStop(1, palette[selected] + '03')
        const line = chart.getDatasetMeta(0).dataset
        if (line) line.options.backgroundColor = gradient
      },
      afterDatasetsDraw(chart) {
        if (chart.getActiveElements().length) return
        const { ctx, chartArea } = chart
        const value = points[last]![series[selected]!.field]
        const point = chart.getDatasetMeta(0).data[last]
        if (!point || value == null) return
        const { x } = point
        const label = Number(value).toLocaleString('ja-JP', { minimumFractionDigits: 1, maximumFractionDigits: 3 }) + unit()
        ctx.save()
        ctx.font = 'bold 13px sans-serif'
        const width = ctx.measureText(label).width + 18
        const left = Math.max(2, Math.min(chart.width - width - 2, x - width / 2))
        const heights = chart.getDatasetMeta(0).data
          .filter((item, i) => item.x >= left - 8 && chart.data.datasets[0]!.data[i] != null)
          .map(item => item.y)
        const { top, above } = calloutPosition(heights, chartArea.bottom)
        const base = above ? top + 28 : top
        ctx.fillStyle = selected === 2 ? '#a34f18' : selected === 1 ? '#7054ac' : '#007267'
        ctx.beginPath()
        ctx.roundRect(left, top, width, 28, 8)
        ctx.moveTo(x - 5, base)
        ctx.lineTo(x, base + (above ? 5 : -5))
        ctx.lineTo(x + 5, base)
        ctx.fill()
        ctx.fillStyle = '#fff'
        ctx.fillText(label, left + 9, top + 19)
        ctx.restore()
      },
    }],
  })
  buttons.forEach(button => {
    button.disabled = false
    button.onclick = () => {
      const index = series.findIndex(item => item.field === button.dataset.series)
      if (index < 0 || index === selected) return
      selected = index
      buttons.forEach(item => item.setAttribute('aria-pressed', String(item === button)))
      document.getElementById('chart-unit')!.textContent = unit() ? '（kg）' : ''
      // 切替中の画面回転にも追従できるよう、座標は即時に確定し、不透明度だけを変える。
      Object.assign(chart.data.datasets[0]!, dataset())
      chart.update()
      fade?.cancel()
      if (!matchMedia('(prefers-reduced-motion: reduce)').matches) {
        fade = canvas.animate([{ opacity: 0.4 }, { opacity: 1 }], { duration: 220, easing: 'ease-out' })
      }
    }
  })
}
