function displayDate(value: string) {
  return value.replaceAll('-', '/')
}

// 日付入力に未対応のブラウザーでも、月末を超えて翌月に繰り上がる日付を受け付けない。
function isoDate(value: string) {
  if (!/^\d{4}\/\d{2}\/\d{2}$/.test(value) || value.startsWith('0000')) return ''
  const iso = value.replaceAll('/', '-')
  const date = new Date(iso)
  return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === iso ? iso : ''
}

function initDate(field: HTMLInputElement) {
  const initial = field.value
  field.type = 'text'
  field.inputMode = 'numeric'
  field.placeholder = 'yyyy/mm/dd'
  field.defaultValue = displayDate(field.defaultValue)
  field.value = displayDate(initial)

  function validate() {
    const iso = isoDate(field.value)
    let error = ''
    if (field.value && !iso) error = '実在する日付を yyyy/mm/dd 形式で入力してください。'
    else if (iso && field.min && iso < field.min) error = displayDate(field.min) + ' 以降の日付を入力してください。'
    else if (iso && field.max && iso > field.max) error = displayDate(field.max) + ' 以前の日付を入力してください。'
    field.setCustomValidity(error)
  }

  field.addEventListener('input', () => {
    // 数字キーボードでは区切りを補い、途中の修正や削除ではカーソルを動かさない。
    if (field.selectionStart === field.value.length) {
      field.value = field.value.replace(/^(\d{4})(\d)/, '$1/$2').replace(/^(\d{4}\/\d{2})(\d)/, '$1/$2')
    }
    validate()
  })
  field.form?.addEventListener('reset', () => window.setTimeout(validate))
  window.addEventListener('pageshow', validate)
  field.form?.addEventListener('formdata', ({ formData }) => {
    // 単日検索など、無効な欄は送信対象に戻さない。
    const value = formData.get(field.name)
    if (typeof value === 'string') formData.set(field.name, isoDate(value))
  })
  validate()
  addCalendar(field)
}

function addCalendar(field: HTMLInputElement) {
  const picker = document.createElement('input')
  picker.type = 'date'
  if (picker.type !== 'date' || typeof picker.showPicker !== 'function') return
  picker.min = field.min
  picker.max = field.max
  picker.tabIndex = -1
  picker.setAttribute('aria-hidden', 'true')
  const wrapper = document.createElement('span')
  wrapper.className = 'ui-date'
  const button = document.createElement('button')
  button.type = 'button'
  button.className = 'ui-icon'
  button.setAttribute('aria-label', (field.labels?.[0]?.textContent.trim() || '日付') + 'のカレンダーを開く')
  const icon = document.createElement('span')
  icon.dataset.lucide = 'calendar'
  button.append(icon)
  field.before(wrapper)
  wrapper.append(field, picker, button)
  button.addEventListener('click', () => {
    picker.value = field.validity.valid ? isoDate(field.value) : ''
    picker.showPicker()
  })
  picker.addEventListener('change', () => {
    field.value = displayDate(picker.value)
    field.dispatchEvent(new Event('input', { bubbles: true }))
    field.dispatchEvent(new Event('change', { bubbles: true }))
  })
}

export function initDates() {
  for (const field of document.querySelectorAll<HTMLInputElement>('input[type="date"]')) initDate(field)
}
