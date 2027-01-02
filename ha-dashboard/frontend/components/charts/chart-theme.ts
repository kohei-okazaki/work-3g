import type { Measurement } from './chart-data.ts'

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

export const tickColor = themeColor('muted')
export const gridColor = themeColor('line')
export const panelColor = themeColor('panel')
export const brand = themeColor('brand')
export const blue = themeColor('chart-blue')
export const bmi = themeColor('bmi')
export const goal = themeColor('goal')

export const measurementColors = {
  weight: themeColor('weight'), bmi, standardWeight: goal, bodyFatPercentage: blue,
  muscleMass: themeColor('muscle'), waistCircumference: themeColor('waist'),
  bodyFatMass: themeColor('fat-mass'), leanBodyMass: themeColor('lean'),
}

export function calloutColor(field: Measurement['field']) {
  if (document.documentElement.dataset.theme === 'dark') return measurementColors[field]()
  if (field === 'standardWeight') return '#a34f18'
  return field === 'bmi' ? '#7054ac' : '#007267'
}
