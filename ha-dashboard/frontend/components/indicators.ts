// 要約はスクロール前から表示し、Chart.js は推移グラフが近づくまで読み込まない。
export function drawIndicators() {
  const points = Array.from(document.querySelectorAll<HTMLElement>('#chart-data tr[data-label]'), row => row.dataset)
  const bmi = points.at(-1)?.bmi
  if (bmi) document.getElementById('bmi-needle')?.setAttribute('transform', `rotate(${meterAngle(Number(bmi))} 60 62)`)

  const chart = document.getElementById('weight-trend')
  if (!chart || !points.length) return
  const { path, lastX, lastY } = sparkline(points.map(point => Number(point.weight)))
  const [area, line] = chart.querySelectorAll('path')
  line?.setAttribute('d', path)
  if (points.length > 1) area?.setAttribute('d', path + ' L116 54 H4 Z')
  const marker = chart.querySelector('circle')
  marker?.setAttribute('cx', String(lastX))
  marker?.setAttribute('cy', String(lastY))
}

export function meterAngle(bmi: number) {
  return Math.max(-90, Math.min(90, (bmi - 25) * 6))
}

export function sparkline(weights: number[]) {
  const min = Math.min(...weights)
  const range = Math.max(...weights) - min
  const step = 112 / Math.max(1, weights.length - 1)
  let path = ''
  let lastX = 0
  let lastY = 0
  weights.forEach((weight, index) => {
    const x = weights.length === 1 ? 60 : 4 + index * step
    const y = range ? 42 - (weight - min) / range * 36 : 24
    const mid = (lastX + x) / 2
    path += index ? ` C${mid} ${lastY} ${mid} ${y} ${x} ${y}` : `M${x} ${y}`
    lastX = x
    lastY = y
  })
  return { path, lastX, lastY }
}
