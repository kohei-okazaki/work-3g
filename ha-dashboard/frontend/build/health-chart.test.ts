import assert from 'node:assert/strict'
import test from 'node:test'
import { meterAngle, sparkline } from '../components/indicators.ts'
import {
  analysisData, chartData, chartTick, formatValue, latestValue, measurements, nutritionData, workoutData,
} from '../components/charts/chart-data.ts'
import { calloutPosition } from '../components/charts/overview-chart.ts'

test('0件のときは表にない測定値を生成しない', () => {
  const health = chartData([])
  assert.deepEqual(health.labels, [])
  assert.equal(health.datasets.length, 8)
  for (const line of [...health.datasets, ...nutritionData([]).datasets]) assert.deepEqual(line.data, [])
})

test('1件の実測ゼロと未測定を区別し、同じ日時の10件も表の順序を保つ', () => {
  const label = '2024/02/29 12:00:00'
  const single = chartData([{ label, weight: '60.500', bodyFatPercentage: '0.000' }])
  assert.deepEqual(single.datasets.map(line => line.data[0]), [60.5, null, null, 0, null, null, null, null])
  const records = Array.from({ length: 10 }, (_, i) => ({ label, weight: String(69 - i) }))
  const data = chartData(records)
  assert.deepEqual(data.labels, records.map(row => row.label))
  assert.deepEqual(data.datasets[0]!.data, [69, 68, 67, 66, 65, 64, 63, 62, 61, 60])
})

test('年をまたぐ期間で目標との差がゼロの日と未登録日を分ける', () => {
  const range = { start: '2024-12-31', end: '2025-01-02', goal: '60' }
  const points = [{ label: '2024-12-31', difference: '0.000' }, { label: '2025-01-02', difference: '0.125' }]
  const data = analysisData(points, range, 'difference')
  assert.deepEqual(data.labels, ['2024-12-31', '2025-01-01', '2025-01-02'])
  assert.deepEqual(data.datasets[0]!.data, [0, null, 0.125])
})

test('運動・筋トレは表の行と列の順に実測ゼロ、小数、未測定を区別する', () => {
  assert.deepEqual(workoutData([]), { labels: [], values: [] })
  const missing = { label: ' 2024-02-29 ', value: ' — ' }
  assert.deepEqual(workoutData([missing]).values, [null])
  assert.deepEqual(workoutData([
    { label: '2024-02-28', value: '0' }, missing, { label: '2024-03-01', value: ' 42.125 ' },
  ]), { labels: ['2024-02-28', '2024-02-29', '2024-03-01'], values: [0, null, 42.125] })
})

test('TOPのツールチップは表の精度と指標の単位を保ち、吹き出しだけ小数1〜3桁にする', () => {
  assert.deepEqual(measurements.map(({ unit }) => formatValue('60.000', unit)), [
    '60.000 kg', '60.000', '60.000 kg', '60.000 %', '60.000 kg', '60.000 cm', '60.000 kg', '60.000 kg',
  ])
  assert.equal(latestValue('60.000', 'kg'), '60.0 kg')
  assert.equal(latestValue('21.125', ''), '21.125')
  assert.equal(formatValue(0, 'kcal'), '0 kcal')
})

test('日別の摂取量と目標は表の順に並べ、欠測・未設定と実測ゼロを区別する', () => {
  const data = nutritionData([
    { label: '2024-02-28', intake: '0' },
    { label: '2024-02-29', goal: '2000' },
    { label: '2024-03-01', intake: '225', goal: '180' },
  ])
  assert.deepEqual(data.labels, ['02/28', '02/29', '03/01'])
  assert.deepEqual(data.datasets.map(series => series.data), [[0, null, 225], [null, 2000, 180]])
})

test('日時を再ソートせず、同じ日時の記録と欠損値を含めて8系列の順序と精度を維持する', () => {
  const data = chartData([
    { label: '12:30', weight: '62.315', bmi: '21.452', standardWeight: '63.580' },
    { label: '12:00', weight: '61.000', bmi: '21.107', standardWeight: '63.580' },
    { label: '12:00', weight: '60.123', standardWeight: '63.500', bodyFatPercentage: '12.125', muscleMass: '34', waistCircumference: '77', bodyFatMass: '7.29', leanBodyMass: '52.833' },
  ])
  assert.deepEqual(data.labels, ['12:30', '12:00', '12:00'])
  assert.deepEqual(data.datasets.map(({ label, data }) => [label, data]), [
    ['体重', [62.315, 61, 60.123]],
    ['BMI', [21.452, 21.107, null]],
    ['標準体重', [63.58, 63.58, 63.5]],
    ['体脂肪率', [null, null, 12.125]],
    ['筋肉量', [null, null, 34]],
    ['腹囲', [null, null, 77]],
    ['体脂肪量', [null, null, 7.29]],
    ['除脂肪体重', [null, null, 52.833]],
  ])
})

test('横軸の日時は月日と時分の2行にし、形式が異なる場合は元の表示を保つ', () => {
  assert.deepEqual(chartTick('2024/02/29 00:01:02'), ['02/29', '00:01'])
  assert.equal(chartTick('12:30'), '12:30')
})

test('BMIメーターは10から40の半円に収め、範囲外でも針だけを端に固定する', () => {
  assert.deepEqual([5, 10, 22, 25, 40, 50].map(meterAngle), [-90, -90, -18, 0, 90, 90])
})

test('体重のミニグラフで1件は中央、同値は水平、直近の点は右端に置く', () => {
  assert.deepEqual(sparkline([61]), { path: 'M60 24', lastX: 60, lastY: 24 })
  assert.deepEqual(sparkline([61, 61]), { path: 'M4 24 C60 24 60 24 116 24', lastX: 116, lastY: 24 })
  assert.equal(sparkline([65, 64, 66]).lastY, 6)
  assert.equal(sparkline([65, 66, 64]).lastY, 42)
})

test('最新値の吹き出しは隣の点より上に置き、上端では下に回す', () => {
  assert.deepEqual(calloutPosition([100, 80, 110], 160), { top: 36, above: true })
  assert.deepEqual(calloutPosition([12, 40], 160), { top: 56, above: false })
  assert.deepEqual(calloutPosition([15, 150], 160), { top: 0, above: true })
})

test('期間分析で欠測日、目標線の有無、表示系列を区別する', () => {
  const range = { start: '2024-02-28', end: '2024-03-01', goal: '60' }
  const points = [{ label: '2024-02-29', weight: '61.001', bmi: '21', week: '62', month: '63', difference: '-1.001' }]
  const data = analysisData(points, range, 'weight')
  assert.deepEqual(data.labels, ['2024-02-28', '2024-02-29', '2024-03-01'])
  assert.deepEqual(data.datasets.map(line => line.data), [
    [null, 61.001, null], [null, 62, null], [null, 63, null], [60, 60, 60],
  ])
  assert.equal(analysisData(points, { ...range, goal: undefined }, 'weight').datasets.length, 3)
  assert.deepEqual(analysisData(points, range, 'bmi').datasets[0]!.data, [null, 21, null])
  assert.deepEqual(analysisData(points, range, 'difference').datasets[0]!.data, [null, -1.001, null])
})
