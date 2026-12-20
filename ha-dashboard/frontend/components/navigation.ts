export function initPageTop() {
  const button = document.getElementById('page_top')
  if (!button) return
  button.addEventListener('click', () => {
    const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    window.scrollTo({ top: 0, behavior: reduced ? 'instant' : 'smooth' })
    document.getElementById('appTitle')?.focus({ preventScroll: true })
  })
}
