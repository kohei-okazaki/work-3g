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

  for (const field of document.querySelectorAll<HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement>('[data-field]')) {
    const error = document.getElementById(field.id + '-error')
    if (!error) continue
    const initialMessage = error.hidden ? '' : error.textContent
    const show = (message: string) => {
      if (error.hidden === !message && error.textContent === message) return
      field.setAttribute('aria-invalid', String(!!message))
      error.hidden = !message
      error.textContent = message
    }
    const validate = () => {
      if (field.validity.valid) show('')
      else if (field.validity.valueMissing) show(field.type === 'file' ? 'ファイルを選択してください。' : '入力してください。')
      else show(field.dataset.formatError ?? field.validationMessage)
    }
    field.addEventListener('invalid', validate)
    field.addEventListener('input', () => {
      if (!error.hidden) validate()
    })
    field.form?.addEventListener('reset', () => window.setTimeout(() => show(initialMessage)))
  }

  // サーバーで検証したエラーも、再表示直後に説明とともに確認できるようにする。
  const invalid = document.querySelector<HTMLElement>('[data-field][aria-invalid="true"]:not([hidden] *)')
  const target = invalid ?? document.querySelector<HTMLElement>('[role="alert"][tabindex="-1"]')
  target?.focus()
}
