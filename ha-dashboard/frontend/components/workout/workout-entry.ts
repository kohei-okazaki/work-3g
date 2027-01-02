import { fetchPrevious } from './workout-api.ts'
import { entryData, previousText } from './workout-data.ts'
import { fields, fill, repeatedRows, showMode } from './workout-dom.ts'
import { initSets, readSet } from './workout-set.ts'
import type { ExerciseRequest, WorkoutEntry } from './workout-types.ts'

export function readEntry(row: Element) {
  return entryData(fields(row), Array.from(row.querySelectorAll('[data-sets] > fieldset'), readSet))
}

async function showPrevious(message: HTMLElement, select: HTMLSelectElement) {
  const id = select.value
  message.textContent = '前回の記録を確認中…'
  let text: string
  try {
    text = previousText(await fetchPrevious(id))
  } catch {
    text = '前回の記録を取得できませんでした。'
  }
  // 選択変更前の応答で現在の種目の案内を上書きしない。
  if (select.value === id) message.textContent = text
}

function applyExercise(row: HTMLElement, select: HTMLSelectElement, initial?: WorkoutEntry) {
  const type = select.selectedOptions[0]!.dataset.type!
  const load = type === 'WEIGHTED' || type === 'BODYWEIGHT' ? type : null
  const field = fields(row)
  showMode(row, load !== null)
  fill(field('minutes'), initial?.minutes)
  fill(field('distance'), initial?.distance_km, type === 'DISTANCE' || type === 'STEPS')
  fill(field('steps'), initial?.steps, type === 'STEPS')
  fill(field('calories'), initial?.calories, load === null)
  fill(field('source'), initial?.calorie_source, load === null)
  initSets(row, load, initial?.sets)
  void showPrevious(row.querySelector<HTMLElement>('[data-previous]')!, select)
}

export function initEntries(form: HTMLFormElement, entries: HTMLElement) {
  const template = document.querySelector<HTMLTemplateElement>('#entry-template')!
  const add = form.querySelector<HTMLButtonElement>('#add-entry')!
  const append = repeatedRows(entries, add, {
    template, limit: 30, heading: '[data-index]', label: number => '種目 ' + number, remove: '[data-remove]',
  })

  function addEntry(initial?: WorkoutEntry, exerciseId = initial?.exercise_id) {
    const row = append()
    if (!row) return
    const select = row.querySelector<HTMLSelectElement>('select[name=exercise]')!
    if (exerciseId != null) select.value = String(exerciseId)
    else if (form.dataset.training !== 'true') {
      select.value = select.querySelector<HTMLOptionElement>('[data-type=STEPS]')!.value
    }
    select.onchange = () => applyExercise(row, select)
    applyExercise(row, select, initial)
    return select
  }

  const initial: WorkoutEntry[] = form.dataset.initial ? JSON.parse(form.dataset.initial).exercises : []
  if (initial.length) initial.forEach(entry => addEntry(entry))
  else addEntry()
  add.onclick = () => addEntry()?.focus()

  return function useExercise(id: number, exercise: ExerciseRequest) {
    const option = new Option(exercise.name, String(id))
    option.dataset.type = exercise.record_type
    template.content.querySelector('select')!.append(option)
    const selects = entries.querySelectorAll<HTMLSelectElement>('select[name=exercise]')
    for (const select of selects) select.append(option.cloneNode(true))
    const inputs = entries.firstElementChild!.querySelectorAll<HTMLInputElement>('input:enabled')
    if (entries.childElementCount === 1 && !Array.from(inputs).some(input => input.value)) {
      const select = selects[0]!
      select.value = String(id)
      select.dispatchEvent(new Event('change'))
      select.focus()
    } else {
      addEntry(undefined, id)?.focus()
    }
  }
}
