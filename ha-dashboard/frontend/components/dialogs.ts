import Alpine from '@alpinejs/csp'

Alpine.data('dialogs', () => ({
  openDialog(event: MouseEvent) {
    const trigger = event.currentTarget
    if (!(trigger instanceof HTMLElement)) return
    const id = trigger instanceof HTMLAnchorElement ? trigger.hash.slice(1) : trigger.dataset.dialog
    const dialog = id && document.getElementById(id)
    if (dialog instanceof HTMLDialogElement) {
      trigger.focus()
      dialog.showModal()
      if (dialog.classList.contains('dashboard-dialog')) dialog.focus()
    }
  },
  closeDialog(event: MouseEvent) {
    if (event.currentTarget instanceof HTMLElement) event.currentTarget.closest('dialog')?.close()
  },
}))
