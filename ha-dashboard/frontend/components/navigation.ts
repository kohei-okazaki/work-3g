import Alpine from '@alpinejs/csp'

const mobile = window.matchMedia('(max-width: 767.98px)')

Alpine.data('navigation', () => ({
  group: '',
  section: '',
  hovered: '',
  narrow: mobile.matches,
  // resize 発火時点では、ブラウザーによっては変更前の matches が返る。
  init() {
    this.resize = this.resize.bind(this)
    mobile.addEventListener('change', this.resize)
  },
  destroy() {
    mobile.removeEventListener('change', this.resize)
  },
  preview(event: PointerEvent) {
    if (this.narrow || event.pointerType !== 'mouse') return
    if (event.target instanceof HTMLAnchorElement && event.target.hasAttribute('aria-expanded')) {
      this.hovered = event.target.id
    }
  },
  endPreview() {
    this.hovered = ''
  },
  expanded(id: string) {
    if (this.hovered) return this.hovered === id || this.hovered.startsWith(id + '-')
    return id === this.group || id === this.section || (this.narrow && id.startsWith(this.group + '-'))
  },
  branch(id: string) {
    return this.expanded(id) ? 'is-open' : ''
  },
  toggle(id: string) {
    this.endPreview()
    if (id.includes('-')) {
      if (this.narrow) return
      this.group = id.slice(0, id.indexOf('-'))
      this.section = this.section === id ? '' : id
    } else {
      this.group = this.group === id ? '' : id
      this.section = ''
    }
  },
  close(event?: Event) {
    if (event?.target instanceof Element && event.target.closest('dialog')) return
    this.endPreview()
    this.group = ''
    this.section = ''
  },
  escape() {
    if (document.querySelector('dialog[open]')) return
    const group = this.hovered.split('-')[0] || this.group
    if (!group) return
    document.getElementById(group)?.focus()
    this.close()
  },
  resize(event: MediaQueryListEvent) {
    this.narrow = event.matches
    this.close()
  },
}))

export function initPageTop() {
  const button = document.getElementById('page_top')
  if (!button) return
  const update = () => { button.hidden = window.scrollY <= 100 }
  window.addEventListener('scroll', update, { passive: true })
  window.addEventListener('pageshow', update)
  button.addEventListener('click', () => {
    const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    window.scrollTo({ top: 0, behavior: reduced ? 'instant' : 'smooth' })
    document.getElementById('appTitle')?.focus({ preventScroll: true })
  })
}
