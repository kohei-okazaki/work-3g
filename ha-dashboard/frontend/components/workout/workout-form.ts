import { save } from './workout-api.ts'
import { exerciseData } from './workout-data.ts'
import { fields, showMode } from './workout-dom.ts'
import type { ExerciseRequest, WorkoutRequest } from './workout-types.ts'

export function onSave<T extends WorkoutRequest | ExerciseRequest>(
  form: HTMLFormElement, payload: () => T, success: (id: number, request: T) => void,
) {
  const button = form.querySelector<HTMLButtonElement>('button[type=submit]')!
  const alert = form.querySelector<HTMLElement>('[role=alert][tabindex]')!
  const csrf = fields(form)('_csrf')
  form.addEventListener('submit', async event => {
    if (event.defaultPrevented) return
    event.preventDefault()
    if (button.disabled) return
    button.disabled = true
    alert.hidden = true
    try {
      const request = payload()
      const result = await save(form.action, csrf.value, request)
      if ('redirected' in result) {
        window.location.assign('/login')
      } else if ('id' in result) {
        success(result.id, request)
      } else {
        alert.textContent = result.message
        alert.hidden = false
        alert.focus()
      }
    } finally {
      button.disabled = false
    }
  })
}

export function initExerciseForm(useExercise: (id: number, exercise: ExerciseRequest) => void) {
  const form = document.querySelector<HTMLFormElement>('#exercise-form')!
  const field = fields(form)
  const category = field('category')
  const updateMode = () => showMode(form, category.value === 'STRENGTH')
  category.onchange = () => {
    updateMode()
    field('activityType').value = category.value === 'WALK' ? 'STEPS' : category.value === 'RUN' ? 'DISTANCE' : 'TIME'
  }
  updateMode()
  onSave(form, () => exerciseData(field), (id, exercise) => {
    useExercise(id, exercise)
    document.querySelector<HTMLDetailsElement>('#custom-exercise')!.open = false
    field('exerciseName').value = ''
  })
}
