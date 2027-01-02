import type { ExerciseRequest, PreviousWorkout, SaveResult, WorkoutRequest } from './workout-types.ts'

const json = 'application/json'

export async function fetchPrevious(exerciseId: string): Promise<PreviousWorkout> {
  const response = await fetch('/workouts/previous?exerciseId=' + encodeURIComponent(exerciseId), {
    headers: { Accept: json },
  })
  if (!response.ok || response.redirected) throw new Error('前回実績を取得できませんでした。')
  return response.json()
}

export async function save(url: string, csrf: string, request: WorkoutRequest | ExerciseRequest): Promise<SaveResult> {
  try {
    const response = await fetch(url, {
      method: 'POST', body: JSON.stringify(request),
      headers: { 'Content-Type': json, Accept: json, 'X-CSRF-TOKEN': csrf },
    })
    if (response.redirected) return { redirected: true }
    const result: unknown = await response.json()
    if (response.ok && typeof result === 'number' && Number.isSafeInteger(result)) return { id: result }
    if (response.status === 400 && result && typeof result === 'object' && 'message' in result
        && typeof result.message === 'string' && result.message) {
      return { message: result.message }
    }
    return { message: '保存結果を確認できませんでした。ログイン状態と運動履歴をご確認ください。' }
  } catch {
    return { message: '通信に失敗しました。再送信する前に保存結果をご確認ください。' }
  }
}
