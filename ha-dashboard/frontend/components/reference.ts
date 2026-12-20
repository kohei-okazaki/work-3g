import Alpine from '@alpinejs/csp'

Alpine.data('referenceDates', () => {
  const direct = document.getElementById('healthInfoRegDateSelectFlagTrue') as HTMLInputElement
  return {
    single: direct.checked,
    sync() {
      this.single = direct.checked
    },
    reset() {
      // reset イベントの後、ブラウザーが既定の選択を復元してから反映する。
      window.setTimeout(() => this.sync())
    },
  }
})
