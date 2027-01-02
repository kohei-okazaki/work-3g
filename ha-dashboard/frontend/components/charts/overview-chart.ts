import { Chart } from 'chart.js'
import { lineOptions, measurementButtons, timeTick, tooltipLabel } from './chart-common.ts'
import { chartData, latestValue, measurements, type HealthRow } from './chart-data.ts'
import { calloutColor, gridColor, measurementColors, panelColor, tickColor } from './chart-theme.ts'

// 狭い画面で直前の点を覆わないよう、吹き出しと水平位置が重なる点を避ける。
export function calloutPosition(heights: number[], bottom: number) {
  const above = Math.min(...heights) - 44
  const below = Math.max(...heights) + 16
  if (above >= 0 || below + 28 > bottom) return { top: Math.max(0, above), above: true }
  return { top: below, above: false }
}

export function drawOverview(canvas: HTMLCanvasElement, points: HealthRow[]) {
  const data = chartData(points)
  const buttons = measurementButtons(canvas)
  const last = points.length - 1
  let selected = 0
  let fade: Animation | undefined
  const metric = () => measurements[selected]!
  const dataset = () => {
    const color = measurementColors[metric().field]
    return {
      ...data.datasets[selected]!, borderColor: color, backgroundColor: color, borderWidth: 3, tension: 0.32,
      fill: 'start' as const, pointBorderWidth: 2, pointHoverRadius: 6,
      pointRadius: points.map((_, index) => index === last ? 6 : 4),
      pointBackgroundColor: ({ dataIndex }: { dataIndex: number }) => dataIndex === last ? color() : panelColor(),
      pointBorderColor: ({ dataIndex }: { dataIndex: number }) => dataIndex === last ? panelColor() : color(),
      pointStyle: 'circle' as const,
    }
  }

  const chart = new Chart<'line'>(canvas, {
    type: 'line',
    data: { labels: data.labels, datasets: [dataset()] },
    options: {
      ...lineOptions(item => tooltipLabel(item, metric().unit, points[item.dataIndex]![metric().field])),
      layout: { padding: { top: 10, right: 10 } },
      scales: {
        x: {
          offset: points.length === 1, grid: { display: false }, border: { display: false },
          ticks: {
            maxRotation: 0, autoSkipPadding: 10, color: tickColor,
            callback: timeTick,
          },
        },
        y: {
          grace: '8%', grid: { color: gridColor }, border: { display: false, dash: [4, 4] },
          ticks: { maxTicksLimit: 6, color: tickColor, padding: 8 },
        },
      },
    },
    plugins: [{
      id: 'overview',
      afterDestroy() { fade?.cancel() },
      beforeDatasetsDraw(chart) {
        const { chartArea, ctx } = chart
        const gradient = ctx.createLinearGradient(0, chartArea.top, 0, chartArea.bottom)
        const color = measurementColors[metric().field]()
        gradient.addColorStop(0, color + '38')
        gradient.addColorStop(1, color + '03')
        const line = chart.getDatasetMeta(0).dataset
        if (line) line.options.backgroundColor = gradient
      },
      afterDatasetsDraw(chart) {
        if (chart.getActiveElements().length) return
        const { ctx, chartArea } = chart
        const value = points[last]![metric().field]
        const point = chart.getDatasetMeta(0).data[last]
        if (!point || value == null) return
        const { x } = point
        const label = latestValue(value, metric().unit)
        ctx.save()
        ctx.font = 'bold 13px sans-serif'
        const width = ctx.measureText(label).width + 18
        const left = Math.max(2, Math.min(chart.width - width - 2, x - width / 2))
        const heights = chart.getDatasetMeta(0).data
          .filter((item, i) => item.x >= left - 8 && chart.data.datasets[0]!.data[i] != null)
          .map(item => item.y)
        const { top, above } = calloutPosition(heights, chartArea.bottom)
        const base = above ? top + 28 : top
        ctx.fillStyle = calloutColor(metric().field)
        ctx.beginPath()
        ctx.roundRect(left, top, width, 28, 8)
        ctx.moveTo(x - 5, base)
        ctx.lineTo(x, base + (above ? 5 : -5))
        ctx.lineTo(x + 5, base)
        ctx.fill()
        ctx.fillStyle = panelColor()
        ctx.fillText(label, left + 9, top + 19)
        ctx.restore()
      },
    }],
  })

  for (const { button, index } of buttons) {
    button.disabled = false
    button.onclick = () => {
      if (index === selected) return
      selected = index
      buttons.forEach(item => item.button.setAttribute('aria-pressed', String(item.button === button)))
      const { unit } = metric()
      document.getElementById('chart-unit')!.textContent = unit ? '（' + unit + '）' : ''
      // 切替中の画面回転にも追従できるよう、座標は即時に確定し、不透明度だけを変える。
      Object.assign(chart.data.datasets[0]!, dataset())
      chart.update()
      fade?.cancel()
      if (!matchMedia('(prefers-reduced-motion: reduce)').matches) {
        fade = canvas.animate([{ opacity: 0.4 }, { opacity: 1 }], { duration: 220, easing: 'ease-out' })
      }
    }
  }
}
