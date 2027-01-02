export type WorkoutSet = {
  weight_kg: number | null
  repetitions: number | null
  rest_seconds: number | null
}

export type WorkoutEntry = {
  exercise_id: number
  minutes: number | null
  distance_km: number | null
  steps: number | null
  calories: number | null
  calorie_source: string | null
  sets: WorkoutSet[]
}

export type WorkoutRequest = {
  date: string
  memo: string | null
  exercises: WorkoutEntry[]
}

export type ExerciseRequest = {
  category: string
  name: string
  record_type: string
  body_part: string | null
}

// 前回実績がないときは空のオブジェクトが返る。
export type PreviousWorkout = { date?: string, exercises?: WorkoutEntry[] }
export type SaveResult = { id: number } | { redirected: true } | { message: string }
