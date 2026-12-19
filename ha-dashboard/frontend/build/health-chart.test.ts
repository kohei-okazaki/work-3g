import assert from 'node:assert/strict'
import test from 'node:test'
import { chartData, chartTick } from '../components/health-chart.ts'

test('日時を再ソートせず、同じ日時の記録と欠損値を含めて3系列の順序と精度を維持する', () => {
  const data = chartData([
    { label: '12:30', weight: '62.315', bmi: '21.452', standardWeight: '63.580' },
    { label: '12:00', weight: '61.000', bmi: '21.107', standardWeight: '63.580' },
    { label: '12:00', weight: '60.123', standardWeight: '63.500' },
  ])
  assert.deepEqual(data.labels, ['12:30', '12:00', '12:00'])
  assert.deepEqual(data.datasets.map(({ label, data }) => [label, data]), [
    ['体重', [62.315, 61, 60.123]],
    ['BMI', [21.452, 21.107, null]],
    ['標準体重', [63.58, 63.58, 63.5]],
  ])
})

test('横軸の日時は月日と時分の2行にし、形式が異なる場合は元の表示を保つ', () => {
  assert.deepEqual(chartTick('2024/02/29 00:01:02'), ['02/29', '00:01'])
  assert.equal(chartTick('12:30'), '12:30')
})
