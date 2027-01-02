export const measurements = [
  { field: 'weight', label: '体重', unit: 'kg' },
  { field: 'bmi', label: 'BMI', unit: '' },
  { field: 'standardWeight', label: '標準体重', unit: 'kg' },
  { field: 'bodyFatPercentage', label: '体脂肪率', unit: '%' },
  { field: 'muscleMass', label: '筋肉量', unit: 'kg' },
  { field: 'waistCircumference', label: '腹囲', unit: 'cm' },
  { field: 'bodyFatMass', label: '体脂肪量', unit: 'kg' },
  { field: 'leanBodyMass', label: '除脂肪体重', unit: 'kg' },
] as const

export type Measurement = typeof measurements[number]
export type HealthRow = { label: string } & Partial<Record<Measurement['field'], string>>
export type AnalysisMetric = 'weight' | 'bmi' | 'difference'
type DailyRow = { label: string } & Partial<Record<AnalysisMetric | 'week' | 'month', string>>
type Period = { start: string, end: string, goal?: string }
type NutritionRow = { label: string, intake?: string, goal?: string }

function chartNumber(value: string | undefined) {
  return value == null || value === '—' ? null : Number(value)
}

// 同一日時の記録を含め、並び順と精度はサーバーが出力した代替表に従う。
export function chartData(points: HealthRow[]) {
  return {
    labels: points.map(point => point.label),
    datasets: measurements.map(({ field, label }) => ({
      label, data: points.map(point => chartNumber(point[field])),
    })),
  }
}

// 軸だけを短縮し、ツールチップと代替テキストには元の日時を残す。
export function chartTick(label: string) {
  const date = /^\d{4}\/(\d{2}\/\d{2}) (\d{2}:\d{2}):\d{2}$/.exec(label)
  return date ? date.slice(1) : label
}

export function monthDay(date: string) {
  return date.slice(5).replace('-', '/')
}

export function formatValue(value: string | number, unit: string) {
  return unit ? value + ' ' + unit : String(value)
}

export function latestValue(value: string, unit: string) {
  const number = Number(value).toLocaleString('ja-JP', { minimumFractionDigits: 1, maximumFractionDigits: 3 })
  return formatValue(number, unit)
}

// 暦日を等間隔に配置し、移動平均と目標との差は表にある集計済みの値だけを使う。
export function analysisData(points: DailyRow[], range: Period, metric: AnalysisMetric) {
  const rows = new Map(points.map(row => [row.label, row]))
  const labels: string[] = []
  const end = Date.parse(range.end)
  for (let time = Date.parse(range.start); time <= end; time += 86_400_000) {
    labels.push(new Date(time).toISOString().slice(0, 10))
  }
  const line = (field: AnalysisMetric | 'week' | 'month' | 'goal', label: string) => ({
    field, label,
    data: labels.map(date => chartNumber(field === 'goal' ? range.goal : rows.get(date)?.[field])),
  })
  if (metric === 'bmi') return { labels, datasets: [line('bmi', 'BMI')] }
  if (metric === 'difference') return { labels, datasets: [line('difference', '目標との差')] }
  const datasets = [line('weight', '体重'), line('week', '7日移動平均'), line('month', '30日移動平均')]
  if (range.goal != null) datasets.push(line('goal', '目標体重'))
  return { labels, datasets }
}

export function workoutData(rows: { label: string, value: string }[]) {
  return {
    labels: rows.map(row => row.label.trim()),
    values: rows.map(row => chartNumber(row.value.trim())),
  }
}

// 日別の表に出力された全暦日を維持する。未登録・欠損・未設定は実測ゼロと区別する。
export function nutritionData(rows: NutritionRow[]) {
  return {
    labels: rows.map(row => monthDay(row.label)),
    datasets: [
      { label: '摂取カロリー', data: rows.map(row => chartNumber(row.intake)) },
      { label: '目標', data: rows.map(row => chartNumber(row.goal)) },
    ] as const,
  }
}
