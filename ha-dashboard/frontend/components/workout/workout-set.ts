import { setData } from './workout-data.ts'
import { fields, fill, repeatedRows } from './workout-dom.ts'
import type { WorkoutSet } from './workout-types.ts'

export function readSet(row: Element) {
  return setData(fields(row))
}

export function initSets(entry: HTMLElement, load: 'WEIGHTED' | 'BODYWEIGHT' | null, initial: WorkoutSet[] = []) {
  const sets = entry.querySelector<HTMLElement>('[data-sets]')!
  const add = entry.querySelector<HTMLButtonElement>('[data-add-set]')!
  sets.replaceChildren()
  if (load === null) {
    add.onclick = null
    return
  }

  const weighted = load === 'WEIGHTED'
  entry.querySelector('[data-load]')!.textContent = weighted
    ? '器具を含む合計重量を入力してください。' : '自重種目のため重量は不要です。'
  const append = repeatedRows(sets, add, {
    template: document.querySelector<HTMLTemplateElement>('#set-template')!,
    limit: 50, heading: 'legend', label: number => number + ' セット目', remove: '[data-remove-set]',
  })
  function addSet(value?: WorkoutSet) {
    const row = append()
    if (!row) return
    const field = fields(row)
    fill(field('weight'), value?.weight_kg, weighted)
    fill(field('reps'), value?.repetitions)
    fill(field('rest'), value?.rest_seconds)
    return row
  }

  if (initial.length) initial.forEach(addSet)
  else addSet()
  add.onclick = () => {
    const row = addSet(readSet(sets.lastElementChild!))
    row?.querySelector<HTMLInputElement>('input:enabled')!.focus()
  }
}
