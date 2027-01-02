import type { ExerciseRequest, PreviousWorkout, WorkoutEntry, WorkoutRequest, WorkoutSet } from './workout-types.ts'

type Field = { value: string, disabled: boolean }
type Fields = (name: string) => Field

function value(control: Field) {
  return control.disabled || !control.value ? null : control.value
}

function numeric(control: Field) {
  const text = value(control)
  return text === null ? null : Number(text)
}

export function setData(field: Fields): WorkoutSet {
  return {
    weight_kg: numeric(field('weight')),
    repetitions: numeric(field('reps')),
    rest_seconds: numeric(field('rest')),
  }
}

export function entryData(field: Fields, sets: WorkoutSet[]): WorkoutEntry {
  return {
    exercise_id: Number(field('exercise').value),
    minutes: numeric(field('minutes')),
    distance_km: numeric(field('distance')),
    steps: numeric(field('steps')),
    calories: numeric(field('calories')),
    calorie_source: value(field('source')),
    sets,
  }
}

export function workoutData(form: FormData, exercises: WorkoutEntry[]): WorkoutRequest {
  return { date: form.get('date')?.toString() ?? '', memo: form.get('memo')?.toString() || null, exercises }
}

export function exerciseData(field: Fields): ExerciseRequest {
  const category = field('category').value
  const strength = category === 'STRENGTH'
  return {
    category,
    name: field('exerciseName').value.trim(),
    record_type: field(strength ? 'strengthType' : 'activityType').value,
    body_part: strength ? field('part').value : null,
  }
}

export function previousText(previous: PreviousWorkout) {
  if (!previous.date) return 'この種目は初めての記録です。'
  const details = previous.exercises?.map(item => [
    item.minutes + ' 分', item.distance_km == null ? '' : item.distance_km + ' km',
    item.steps == null ? '' : item.steps + ' 歩',
    ...item.sets.map(set => (set.weight_kg == null ? '自重' : set.weight_kg + ' kg') + ' × ' + set.repetitions + ' 回'),
  ].filter(Boolean).join(' / ')).join('、')
  return '前回 ' + previous.date + '　' + details
}
