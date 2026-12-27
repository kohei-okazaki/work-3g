import {
  BarController, BarElement, CategoryScale, Chart, Filler, LinearScale, LineController, LineElement, PointElement, Tooltip,
} from 'chart.js'

Chart.register(LineController, LineElement, PointElement, CategoryScale, LinearScale, Tooltip)

// Chart.js は CSS の変数を直接描画できない。同じモードの間は各点で色を再計算しない。
function themeColor(name: string) {
  let theme: string | undefined
  let color: string
  return () => {
    const current = document.documentElement.dataset.theme
    if (!color || theme !== current) {
      theme = current
      color = getComputedStyle(document.body).getPropertyValue('--color-' + name).trim()
    }
    return color
  }
}

const tickColor = themeColor('muted')
const gridColor = themeColor('line')
const panelColor = themeColor('panel')

const series = [
  { field: 'weight', label: '体重', color: themeColor('weight'), pointStyle: 'circle' },
  { field: 'bmi', label: 'BMI', color: themeColor('bmi'), pointStyle: 'triangle' },
  { field: 'standardWeight', label: '標準体重', color: themeColor('goal'), pointStyle: 'rect' },
  { field: 'bodyFatPercentage', label: '体脂肪率', color: themeColor('chart-blue'), pointStyle: 'circle' },
  { field: 'muscleMass', label: '筋肉量', color: themeColor('muscle'), pointStyle: 'circle' },
  { field: 'waistCircumference', label: '腹囲', color: themeColor('waist'), pointStyle: 'circle' },
  { field: 'bodyFatMass', label: '体脂肪量', color: themeColor('fat-mass'), pointStyle: 'circle' },
  { field: 'leanBodyMass', label: '除脂肪体重', color: themeColor('lean'), pointStyle: 'circle' },
] as const

// グラフと代替表で同じ値・同じ欠測を表示する。
function drawWorkout(canvas: HTMLCanvasElement) {
  Chart.register(BarController, BarElement)
  const table = document.getElementById(canvas.dataset.table!) as HTMLTableElement
  const column = Number(canvas.dataset.column)
  const rows = Array.from(table.tBodies[0]!.rows)
  const values = rows.map(row => {
    const text = row.cells[column]!.textContent.trim()
    return text === '—' ? null : Number(text)
  })
  if (values.every(value => value == null)) {
    canvas.parentElement!.hidden = true
    canvas.closest('figure')!.querySelector('figcaption')!.textContent += ' ・ 未測定'
    return
  }
  const bars = canvas.dataset.kind === 'bar'
  new Chart(canvas, {
    type: bars ? 'bar' : 'line',
    data: {
      labels: rows.map(row => row.cells[0]!.textContent.trim()),
      datasets: [{
        label: canvas.getAttribute('aria-label')!, data: values,
        backgroundColor: themeColor(bars ? 'brand' : 'chart-blue'), borderColor: themeColor('chart-blue'),
        borderWidth: 2, pointRadius: rows.length > 50 ? 2 : 4, maxBarThickness: 44,
      }],
    },
    options: {
      responsive: true, maintainAspectRatio: false, animation: false,
      scales: {
        x: { grid: { display: false }, ticks: { color: tickColor, maxTicksLimit: 5, maxRotation: 30 } },
        y: { beginAtZero: bars, grid: { color: gridColor }, ticks: { color: tickColor, maxTicksLimit: 6, precision: bars ? 0 : 2 } },
      },
    },
  })
}

// 日別の表に出力された全暦日を維持する。未登録・欠損・未設定は実測ゼロと区別する。
export function nutritionData(rows: DOMStringMap[]) {
  const intake = themeColor('brand')
  const goal = themeColor('chart-blue')
  return {
    labels: rows.map(row => row.label!.slice(5).replace('-', '/')),
    datasets: [
      {
        label: '摂取カロリー', borderColor: intake, backgroundColor: intake, pointStyle: 'circle',
        data: rows.map(row => row.intake == null ? null : Number(row.intake)),
      },
      {
        label: '目標', borderColor: goal, backgroundColor: goal, pointStyle: 'rectRot', borderDash: [5, 4],
        data: rows.map(row => row.goal == null ? null : Number(row.goal)),
      },
    ],
  }
}

function drawNutrition(canvas: HTMLCanvasElement) {
  const rows = Array.from(document.querySelectorAll<HTMLElement>('#nutrition-days tr[data-label]'), row => row.dataset)
  new Chart(canvas, {
    type: 'line',
    data: nutritionData(rows),
    options: {
      responsive: true, maintainAspectRatio: false, animation: false, spanGaps: false,
      interaction: { mode: 'index', intersect: false },
      elements: { line: { borderWidth: 2 }, point: { radius: 4 } },
      scales: {
        x: { offset: true, grid: { display: false }, ticks: { color: tickColor, maxTicksLimit: 5, maxRotation: 30 } },
        y: { beginAtZero: true, grid: { color: gridColor }, ticks: { color: tickColor, maxTicksLimit: 6 } },
      },
      plugins: { tooltip: { callbacks: { label: ({ dataset, raw }) => dataset.label + '　' + raw + ' kcal' } } },
    },
  })
}

function measurementUnit(field: string) {
  if (field === 'bmi') return ''
  if (field === 'bodyFatPercentage') return ' %'
  if (field === 'waistCircumference') return ' cm'
  return ' kg'
}

export function chartData(points: DOMStringMap[]) {
  return {
    labels: points.map(point => point.label),
    datasets: series.map(({ field, label, color, pointStyle }) => ({
      label, pointStyle, borderColor: color, backgroundColor: color,
      data: points.map(point => point[field] == null ? null : Number(point[field])),
    })),
  }
}

function updateChartThemes() {
  for (const chart of Object.values(Chart.instances)) {
    // 軸タイトルの色は目盛りと異なり、色を返す関数を指定できない。
    const y = chart.options.scales?.y
    if (y && 'title' in y && y.title?.display) y.title.color = tickColor()
    chart.update('none')
  }
}

export function drawHealthChart(canvas: HTMLCanvasElement) {
  // 同じページの複数のグラフを1つのリスナーで更新する。
  document.addEventListener('themechange', updateChartThemes)
  Chart.getChart(canvas)?.destroy()
  if (canvas.dataset.chart === 'workout') return drawWorkout(canvas)
  if (canvas.dataset.chart === 'nutrition') return drawNutrition(canvas)
  if (canvas.dataset.chart === 'analysis') return drawAnalysis(canvas)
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
            color: tickColor, font: { size: 14 },
            maxRotation: 0, autoSkipPadding: 12, maxTicksLimit: 6,
            callback(value) {
              return chartTick(this.getLabelForValue(Number(value)))
            },
          },
        },
        y: { grid: { color: gridColor }, ticks: { maxTicksLimit: 7, color: tickColor, font: { size: 14 } } },
      },
      plugins: {
        tooltip: {
          callbacks: {
            label: ({ dataset, raw, datasetIndex }) => dataset.label + '：' + raw + measurementUnit(series[datasetIndex]!.field),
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
  const buttons = document.querySelectorAll<HTMLButtonElement>('[data-series]')
  const last = points.length - 1
  let selected = 0
  let fade: Animation | undefined
  const unit = () => measurementUnit(series[selected]!.field)
  const dataset = () => {
    const color = series[selected]!.color
    return {
      ...data.datasets[selected]!, borderColor: color, borderWidth: 3, tension: 0.32,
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
      responsive: true, maintainAspectRatio: false,
      animation: false,
      interaction: { mode: 'index', intersect: false },
      layout: { padding: { top: 10, right: 10 } },
      scales: {
        x: {
          offset: points.length === 1, grid: { display: false }, border: { display: false },
          ticks: {
            maxRotation: 0, autoSkipPadding: 10, color: tickColor,
            callback(value) { return chartTick(this.getLabelForValue(Number(value))) },
          },
        },
        y: {
          grace: '8%', grid: { color: gridColor }, border: { display: false, dash: [4, 4] },
          ticks: { maxTicksLimit: 6, color: tickColor, padding: 8 },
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
        const color = series[selected]!.color()
        gradient.addColorStop(0, color + '38')
        gradient.addColorStop(1, color + '03')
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
        const dark = document.documentElement.dataset.theme === 'dark'
        ctx.fillStyle = dark ? series[selected]!.color() : selected === 2 ? '#a34f18' : selected === 1 ? '#7054ac' : '#007267'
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
  buttons.forEach(button => {
    button.disabled = false
    button.onclick = () => {
      const index = series.findIndex(item => item.field === button.dataset.series)
      if (index < 0 || index === selected) return
      selected = index
      buttons.forEach(item => item.setAttribute('aria-pressed', String(item === button)))
      document.getElementById('chart-unit')!.textContent = unit() ? '（' + unit().trim() + '）' : ''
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

// 暦日を等間隔に配置する。未登録日の値は補間せず、表にある実測日だけを描く。
export function analysisData(points: DOMStringMap[], range: DOMStringMap, metric: string) {
  const rows = new Map(points.map(row => [row.label, row]))
  const labels: string[] = []
  const end = Date.parse(range.end!)
  for (let time = Date.parse(range.start!); time <= end; time += 86_400_000) {
    labels.push(new Date(time).toISOString().slice(0, 10))
  }
  const line = (field: string, label: string, color: () => string, dash: number[] = []) => ({
    label, borderColor: color, backgroundColor: color, borderDash: dash, borderWidth: 2,
    pointRadius: field === 'goal' ? 0 : points.length > 90 ? 1.5 : 3,
    data: labels.map(date => {
      const value = field === 'goal' ? range.goal : rows.get(date)?.[field]
      return value == null ? null : Number(value)
    }),
  })
  if (metric === 'bmi') return { labels, datasets: [line('bmi', 'BMI', themeColor('bmi'))] }
  if (metric === 'difference') return { labels, datasets: [line('difference', '目標との差', themeColor('goal'))] }
  const datasets = [
    line('weight', '体重', themeColor('brand')),
    line('week', '7日移動平均', themeColor('bmi'), [7, 3]),
    line('month', '30日移動平均', themeColor('chart-blue'), [2, 3]),
  ]
  if (range.goal != null) datasets.push(line('goal', '目標体重', themeColor('goal'), [10, 4]))
  return { labels, datasets }
}

function drawAnalysis(canvas: HTMLCanvasElement) {
  const points = Array.from(document.querySelectorAll<HTMLElement>('#daily-data tr[data-label]'), row => row.dataset)
  const select = document.querySelector<HTMLSelectElement>('#analysis-metric')!
  const legend = document.getElementById('analysis-legend')!
  const chart = new Chart(canvas, {
    type: 'line',
    data: analysisData(points, canvas.dataset, select.value),
    options: {
      responsive: true,
      maintainAspectRatio: false,
      animation: false,
      spanGaps: true,
      interaction: { mode: 'index', intersect: false },
      scales: {
        x: {
          grid: { display: false },
          ticks: {
            color: tickColor, maxRotation: 0, maxTicksLimit: 6, autoSkipPadding: 12,
            callback(value) { return this.getLabelForValue(Number(value)).slice(5).replace('-', '/') },
          },
        },
        y: {
          title: { display: true, color: tickColor(), text: 'kg' },
          grid: { color: gridColor }, ticks: { color: tickColor, maxTicksLimit: 6 },
        },
      },
      plugins: {
        tooltip: {
          callbacks: {
            label: ({ dataset, raw }) => dataset.label + '：' + raw + (select.value === 'bmi' ? '' : ' kg'),
          },
        },
      },
    },
  })

  function renderLegend() {
    legend.replaceChildren()
    chart.data.datasets.forEach((dataset, index) => {
      const button = document.createElement('button')
      button.type = 'button'
      button.className = 'ui-series'
      button.setAttribute('aria-controls', canvas.id)
      button.setAttribute('aria-label', '期間分析の' + dataset.label + 'を表示')
      button.setAttribute('aria-pressed', 'true')
      const key = document.createElement('span')
      key.setAttribute('aria-hidden', 'true')
      key.className = select.value === 'bmi' ? 'text-bmi' : select.value === 'difference' ? 'text-goal'
        : ['text-brand', 'text-bmi', 'text-chart-blue', 'text-goal'][index]!
      key.textContent = ['━━', '╍╍', '┄┄', '╌╌'][index]!
      button.append(key, ' ' + dataset.label)
      button.onclick = () => {
        const visible = !chart.isDatasetVisible(index)
        chart.setDatasetVisibility(index, visible)
        chart.update()
        button.setAttribute('aria-pressed', String(visible))
      }
      legend.append(button)
    })
    canvas.setAttribute('aria-label', select.selectedOptions[0]!.text + 'の推移')
  }
  renderLegend()
  select.disabled = false
  select.onchange = () => {
    chart.data = analysisData(points, canvas.dataset, select.value)
    chart.data.datasets.forEach((_, index) => chart.setDatasetVisibility(index, true))
    chart.options.scales!.y!.title!.text = select.value === 'bmi' ? 'BMI' : 'kg'
    chart.update()
    renderLegend()
  }
}
