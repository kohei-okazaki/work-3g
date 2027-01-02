import { initRepeatedFields } from '../inputs'

type Control = HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement

export function fields(root: ParentNode) {
  return (name: string) => root.querySelector<Control>('[name="' + name + '"]')!
}

export function fill(control: Control, value: number | string | null | undefined, enabled = true) {
  control.value = String(value ?? '')
  control.disabled = !enabled
  control.closest<HTMLElement>('[data-control]')!.hidden = !enabled
}

export function showMode(root: ParentNode, strength: boolean) {
  root.querySelectorAll<HTMLElement>('[data-strength]').forEach(section => { section.hidden = !strength })
  root.querySelectorAll<HTMLElement>('[data-activity]').forEach(section => { section.hidden = strength })
}

type RowOptions = {
  template: HTMLTemplateElement
  limit: number
  heading: string
  label: (number: number) => string
  remove: string
}

export function repeatedRows(container: Element, add: HTMLButtonElement, options: RowOptions) {
  function refresh() {
    const count = container.childElementCount
    Array.from(container.children).forEach((row, index) => {
      row.querySelector(options.heading)!.textContent = options.label(index + 1)
      row.querySelector<HTMLButtonElement>(options.remove)!.disabled = count === 1
    })
    add.disabled = count >= options.limit
  }

  return function append() {
    if (container.childElementCount >= options.limit) return
    const row = options.template.content.firstElementChild!.cloneNode(true) as HTMLElement
    initRepeatedFields(row)
    row.querySelector<HTMLButtonElement>(options.remove)!.onclick = () => {
      if (container.childElementCount <= 1) return
      row.remove()
      refresh()
    }
    container.append(row)
    refresh()
    return row
  }
}
