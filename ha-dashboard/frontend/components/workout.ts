import { initRepeatedFields } from './inputs'

type SetEntry = { weight_kg: number | null, repetitions: number | null, rest_seconds: number | null }
type Entry = {
  exercise_id: number, minutes: number | null, distance_km: number | null, steps: number | null,
  calories: number | null, calorie_source: string | null, sets: SetEntry[]
}

function field(root: ParentNode, name: string) {
  return root.querySelector<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>('[name="' + name + '"]')!
}

function numeric(root: ParentNode, name: string) {
  const control = field(root, name)
  return control.disabled || !control.value ? null : Number(control.value)
}

function optional(root: ParentNode, name: string, enabled: boolean) {
  const control = field(root, name)
  control.disabled = !enabled
  control.closest<HTMLElement>('[data-control]')!.hidden = !enabled
}

function selectMode(root: ParentNode, strength: boolean) {
  root.querySelectorAll<HTMLElement>('[data-strength]').forEach(section => { section.hidden = !strength })
  root.querySelectorAll<HTMLElement>('[data-activity]').forEach(section => { section.hidden = strength })
}

function readSet(row: Element): SetEntry {
  return { weight_kg: numeric(row, 'weight'), repetitions: numeric(row, 'reps'), rest_seconds: numeric(row, 'rest') }
}

function readEntry(row: Element): Entry {
  return {
    exercise_id: Number(field(row, 'exercise').value), minutes: numeric(row, 'minutes'),
    distance_km: numeric(row, 'distance'), steps: numeric(row, 'steps'), calories: numeric(row, 'calories'),
    calorie_source: field(row, 'source').disabled ? null : field(row, 'source').value || null,
    sets: Array.from(row.querySelectorAll('fieldset'), readSet),
  }
}

function addSet(container: HTMLElement, weighted: boolean, value?: SetEntry) {
  const row = document.querySelector<HTMLTemplateElement>('#set-template')!.content
    .firstElementChild!.cloneNode(true) as HTMLFieldSetElement
  initRepeatedFields(row)
  optional(row, 'weight', weighted)
  field(row, 'weight').value = String(value?.weight_kg ?? '')
  field(row, 'reps').value = String(value?.repetitions ?? '')
  field(row, 'rest').value = String(value?.rest_seconds ?? '')
  const refresh = () => {
    Array.from(container.children).forEach((item, index) => {
      item.querySelector('legend')!.textContent = (index + 1) + ' セット目'
      item.querySelector<HTMLButtonElement>('[data-remove-set]')!.disabled = container.childElementCount === 1
    })
    container.parentElement!.querySelector<HTMLButtonElement>('[data-add-set]')!.disabled = container.childElementCount >= 50
  }
  row.querySelector('button')!.onclick = () => { row.remove(); refresh() }
  container.append(row)
  refresh()
}

async function showPrevious(row: HTMLElement, id: string) {
  const message = row.querySelector<HTMLElement>('[data-previous]')!
  message.textContent = '前回の記録を確認中…'
  try {
    const response = await fetch('/workouts/previous?exerciseId=' + encodeURIComponent(id), {
      headers: { Accept: 'application/json' },
    })
    if (!response.ok || response.redirected) throw new Error()
    const previous: { date?: string, exercises?: Entry[] } = await response.json()
    if (field(row, 'exercise').value !== id) return
    const details = previous.exercises?.map(item => [
      item.minutes + ' 分', item.distance_km == null ? '' : item.distance_km + ' km',
      item.steps == null ? '' : item.steps + ' 歩',
      ...item.sets.map(set => (set.weight_kg == null ? '自重' : set.weight_kg + ' kg') + ' × ' + set.repetitions + ' 回'),
    ].filter(Boolean).join(' / ')).join('、')
    message.textContent = previous.date ? '前回 ' + previous.date + '　' + details : 'この種目は初めての記録です。'
  } catch {
    if (field(row, 'exercise').value === id) message.textContent = '前回の記録を取得できませんでした。'
  }
}

// 二重送信を防ぎ、再入力時は利用者の入力を保持する。
function onSave(form: HTMLFormElement, payload: () => object, success: (id: number) => void) {
  form.addEventListener('submit', async event => {
    event.preventDefault()
    const button = form.querySelector<HTMLButtonElement>('button[type=submit]')!
    if (button.disabled) return
    button.disabled = true
    const alert = form.querySelector<HTMLElement>('[role=alert][tabindex]')!
    alert.hidden = true
    let message = '保存結果を確認できませんでした。ログイン状態と運動履歴をご確認ください。'
    try {
      const response = await fetch(form.action, {
        method: 'POST', body: JSON.stringify(payload()),
        headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': field(form, '_csrf').value },
      })
      if (response.redirected) {
        window.location.assign('/login')
        return
      }
      const result = await response.json()
      if (response.ok && Number.isSafeInteger(result)) {
        success(result)
        return
      }
      if (response.status === 400 && result.message) message = result.message
    } catch {
      message = '通信に失敗しました。再送信する前に保存結果をご確認ください。'
    } finally {
      button.disabled = false
    }
    alert.textContent = message
    alert.hidden = false
    alert.focus()
  })
}

export function initWorkout() {
  const form = document.querySelector<HTMLFormElement>('#workout-form')
  if (!form) return
  const entries = form.querySelector<HTMLElement>('#entries')!
  const template = document.querySelector<HTMLTemplateElement>('#entry-template')!.content
  const add = form.querySelector<HTMLButtonElement>('#add-entry')!
  const refresh = () => {
    Array.from(entries.children).forEach((row, index) => {
      row.querySelector('[data-index]')!.textContent = '種目 ' + (index + 1)
      row.querySelector<HTMLButtonElement>('[data-remove]')!.disabled = entries.childElementCount === 1
    })
    add.disabled = entries.childElementCount >= 30
  }
  function addEntry(initial?: Entry, newId?: number) {
    const row = template.firstElementChild!.cloneNode(true) as HTMLElement
    initRepeatedFields(row)
    const select = row.querySelector('select')!
    if (initial || newId) select.value = String(initial?.exercise_id ?? newId)
    else if (form!.dataset.training !== 'true') {
      select.value = select.querySelector<HTMLOptionElement>('[data-type=STEPS]')!.value
    }
    const sets = row.querySelector<HTMLElement>('[data-sets]')!
    const apply = (item?: Entry) => {
      const type = select.selectedOptions[0]!.dataset.type
      const weighted = type === 'WEIGHTED'
      const strength = weighted || type === 'BODYWEIGHT'
      selectMode(row, strength)
      field(row, 'minutes').value = String(item?.minutes ?? '')
      optional(row, 'distance', type === 'DISTANCE' || type === 'STEPS')
      optional(row, 'steps', type === 'STEPS')
      optional(row, 'calories', !strength)
      optional(row, 'source', !strength)
      field(row, 'distance').value = String(item?.distance_km ?? '')
      field(row, 'steps').value = String(item?.steps ?? '')
      field(row, 'calories').value = String(item?.calories ?? '')
      field(row, 'source').value = item?.calorie_source ?? ''
      row.querySelector('[data-load]')!.textContent = weighted ? '器具を含む合計重量を入力してください。' : '自重種目のため重量は不要です。'
      sets.replaceChildren()
      if (strength) {
        if (item?.sets.length) item.sets.forEach(value => addSet(sets, weighted, value))
        else addSet(sets, weighted)
        row.querySelector<HTMLButtonElement>('[data-add-set]')!.onclick = () => {
          addSet(sets, weighted, readSet(sets.lastElementChild!))
          sets.lastElementChild!.querySelector<HTMLInputElement>('input:enabled')!.focus()
        }
      }
      void showPrevious(row, select.value)
    }
    select.onchange = () => apply()
    row.querySelector<HTMLButtonElement>('[data-remove]')!.onclick = () => { row.remove(); refresh() }
    entries.append(row)
    apply(initial)
    refresh()
    return select
  }
  const initial: Entry[] = form.dataset.initial ? JSON.parse(form.dataset.initial).exercises : []
  if (initial.length) initial.forEach(entry => addEntry(entry))
  else addEntry()
  add.onclick = () => addEntry().focus()
  onSave(form, () => ({
    date: new FormData(form).get('date'), memo: field(form, 'memo').value || null,
    exercises: Array.from(entries.children, readEntry),
  }), id => window.location.assign('/workouts/' + id))

  const custom = document.querySelector<HTMLFormElement>('#exercise-form')!
  const category = field(custom, 'category')
  const isStrength = () => category.value === 'STRENGTH'
  category.onchange = () => {
    selectMode(custom, isStrength())
    field(custom, 'activityType').value = category.value === 'WALK' ? 'STEPS' : category.value === 'RUN' ? 'DISTANCE' : 'TIME'
  }
  selectMode(custom, isStrength())
  const definition = () => ({
    category: category.value, name: field(custom, 'exerciseName').value.trim(),
    record_type: field(custom, isStrength() ? 'strengthType' : 'activityType').value,
    body_part: isStrength() ? field(custom, 'part').value : null,
  })
  onSave(custom, definition, id => {
    const exercise = definition()
    const option = new Option(exercise.name, String(id))
    option.dataset.type = exercise.record_type
    template.querySelector('select')!.append(option)
    for (const select of entries.querySelectorAll('select[name=exercise]')) select.append(option.cloneNode(true))
    const first = entries.firstElementChild!
    if (entries.childElementCount === 1 && !Array.from(first.querySelectorAll<HTMLInputElement>('input:enabled')).some(input => input.value)) {
      const select = first.querySelector('select')!
      select.value = String(id)
      select.dispatchEvent(new Event('change'))
      select.focus()
    } else if (!add.disabled) addEntry(undefined, id).focus()
    document.querySelector<HTMLDetailsElement>('#custom-exercise')!.open = false
    field(custom, 'exerciseName').value = ''
  })
}
