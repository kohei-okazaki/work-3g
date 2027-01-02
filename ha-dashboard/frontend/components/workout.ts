import { workoutData } from './workout/workout-data.ts'
import { initEntries, readEntry } from './workout/workout-entry.ts'
import { initExerciseForm, onSave } from './workout/workout-form.ts'

export function initWorkout(form: HTMLFormElement) {
  const entries = form.querySelector<HTMLElement>('#entries')!
  const useExercise = initEntries(form, entries)
  initExerciseForm(useExercise)
  // 共通の日付欄が formdata イベントで実施日を yyyy-MM-dd に変換する。
  onSave(form, () => workoutData(new FormData(form), Array.from(entries.children, readEntry)),
    id => window.location.assign('/workouts/' + id))
}
