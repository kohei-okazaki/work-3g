export function initInputs() {
  for (const form of document.querySelectorAll<HTMLFormElement>('form[data-progress-fields]')) {
    const progress = form.querySelector('progress')
    if (!progress) continue
    const count = form.querySelector<HTMLElement>('[data-progress-count]')
    const names = form.dataset.progressFields!.split(' ')
    progress.max = names.length
    const update = () => {
      progress.value = names.filter(name => {
        const field = form.elements.namedItem(name)
        return field && 'value' in field && field.value !== ''
      }).length
      if (count) count.textContent = `${progress.value} / ${progress.max}`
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
}
