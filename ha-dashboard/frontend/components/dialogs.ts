import Alpine from '@alpinejs/csp'

Alpine.data('dialogs', () => ({
  openDialog(event: MouseEvent) {
    const trigger = event.currentTarget
    if (!(trigger instanceof HTMLElement)) return
    const id = trigger.dataset.dialog
    const dialog = id && document.getElementById(id)
    if (dialog instanceof HTMLDialogElement) {
      trigger.focus()
      dialog.showModal()
      if (trigger.hasAttribute('aria-expanded')) {
        trigger.setAttribute('aria-expanded', 'true')
        dialog.addEventListener('close', () => trigger.setAttribute('aria-expanded', 'false'), { once: true })
      }
    }
  },
}))
