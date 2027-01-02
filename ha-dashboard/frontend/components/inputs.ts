import { focusFormError } from './forms'

type Field = HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement

function validationMessage(field: Field) {
  if (field.validity.valid) return ''
  if (field.validity.valueMissing) {
    if (field.type === 'file') return 'ファイルを選択してください。'
    if (field.type === 'radio' || field instanceof HTMLSelectElement) return '選択してください。'
    return '入力してください。'
  }
  return field.dataset.formatError ?? field.validationMessage
}

function bindField(field: Field, error: HTMLElement) {
  const group = field.type === 'radio'
    ? field.closest('fieldset')!.querySelectorAll<HTMLInputElement>('input[type=radio][data-field]')
    : [field]
  const initial = error.hidden ? [] : Array.from(error.childNodes)
  const show = (nodes: (Node | string)[]) => {
    const invalid = nodes.length > 0
    for (const item of group) item.setAttribute('aria-invalid', String(invalid))
    error.hidden = !invalid
    error.replaceChildren(...nodes)
  }
  const validate = () => {
    const message = validationMessage(field)
    if (error.hidden === !message && error.textContent === message) return
    show(message ? [message] : [])
  }
  const correct = () => {
    if (!error.hidden) validate()
  }
  field.addEventListener('invalid', validate)
  field.addEventListener('input', correct)
  field.addEventListener('change', correct)
  // 再表示時のサーバーエラーもフォームの初期状態に含める。
  field.form?.addEventListener('reset', () => window.setTimeout(() => show(initial)))
}

// 複製した種目・セットは追加時に採番し、削除や並べ替えで既存の関連付けを変えない。
let nextId = 0
export function initRepeatedFields(row: HTMLElement) {
  const prefix = 'row-' + ++nextId + '-'
  for (const field of row.querySelectorAll<Field>('[data-field]')) {
    const wrapper = field.closest<HTMLElement>('[data-control]')!
    const id = prefix + field.name
    field.id = id
    wrapper.querySelector('label')!.htmlFor = id
    const error = wrapper.querySelector<HTMLElement>('[role=alert]')!
    error.id = id + '-error'
    field.setAttribute('aria-describedby', error.id)
    bindField(field, error)
  }
}

export function initInputs() {
  for (const form of document.querySelectorAll<HTMLFormElement>('form[data-progress-fields]')) {
    const progress = form.querySelector('progress')
    if (!progress) continue
    const count = form.querySelector<HTMLElement>('[data-progress-count]')
    const names = form.dataset.progressFields!.split(' ')
    progress.max = names.length
    const update = () => {
      const completed = names.filter(name => {
        const field = form.elements.namedItem(name)
        return field && 'value' in field && field.value !== ''
      }).length
      if (progress.value !== completed) progress.value = completed
      const label = `${completed} / ${progress.max}`
      if (count && count.textContent !== label) count.textContent = label
    }
    update()
    form.addEventListener('input', update)
    form.addEventListener('change', update)
    form.addEventListener('reset', () => window.setTimeout(update))
    window.addEventListener('pageshow', update)
  }

  for (const field of document.querySelectorAll<Field>('[data-field]')) {
    const id = field.type === 'radio' ? field.name : field.id
    const error = document.getElementById(id + '-error')
    // 廃止された食品は重量の変更では修正できない。
    if (error && !field.closest('[data-unavailable]')) bindField(field, error)
  }
  focusFormError()
}
