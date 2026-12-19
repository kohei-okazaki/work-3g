// #1356 で置き換える入力プラグインとの接点。検証は送信制御より先に登録する。
export function initInputPlugins() {
  for (const form of document.querySelectorAll<HTMLFormElement>('form[data-validation-position]')) {
    jQuery(form).validationEngine({ promptPosition: form.dataset.validationPosition! })
  }

  for (const form of document.querySelectorAll<HTMLFormElement>('form[data-progress-fields]')) {
    const names = form.dataset.progressFields!.split(' ')
    const progress = new Mprogress()
    const update = () => {
      const filled = names.filter(name => {
        const field = form.elements.namedItem(name)
        return field && 'value' in field && field.value
      })
      progress.set(filled.length / names.length)
    }
    form.addEventListener('change', event => {
      if (event.target instanceof HTMLInputElement && names.includes(event.target.name)) update()
    })
    form.addEventListener('reset', () => window.setTimeout(update))
  }
}
