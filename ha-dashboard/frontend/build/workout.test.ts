import assert from 'node:assert/strict'
import test from 'node:test'
import { save } from '../components/workout/workout-api.ts'
import { entryData, exerciseData, previousText, setData, workoutData } from '../components/workout/workout-data.ts'

function fields(values: Record<string, string>, disabled: string[] = []) {
  return (name: string) => ({ value: values[name] ?? '', disabled: disabled.includes(name) })
}

test('セットの小数重量・休憩0秒を保ち、自重の無効な重量と空欄は null にする', () => {
  assert.deepEqual(setData(fields({ weight: '12.25', reps: '8', rest: '0' })), {
    weight_kg: 12.25, repetitions: 8, rest_seconds: 0,
  })
  assert.deepEqual(setData(fields({ weight: '12.25', reps: '10' }, ['weight'])), {
    weight_kg: null, repetitions: 10, rest_seconds: null,
  })
  assert.deepEqual(setData(fields({})), { weight_kg: null, repetitions: null, rest_seconds: null })
})

test('時間・距離・歩数の有効な値とカロリー区分だけを送信する', () => {
  const values = { exercise: '11', minutes: '15', distance: '0.125', steps: '0', calories: '0', source: 'MEASURED' }
  const walk = {
    exercise_id: 11, minutes: 15, distance_km: 0.125, steps: 0, calories: 0, calorie_source: 'MEASURED', sets: [],
  }
  assert.deepEqual(entryData(fields(values), []), walk)
  assert.deepEqual(entryData(fields(values, ['steps']), []), { ...walk, steps: null })
  assert.deepEqual(entryData(fields({ ...values, calories: '', source: '' }, ['steps', 'distance']), []), {
    ...walk, steps: null, distance_km: null, calories: null, calorie_source: null,
  })
})

test('送信本文は種目・セットの順序を保ち、非表示の値やフォームの他項目を含めない', () => {
  const form = new FormData()
  form.set('date', '2024-02-29')
  form.set('memo', '')
  form.set('extra', 'unused')
  const first = setData(fields({ weight: '40', reps: '5' }))
  const second = setData(fields({ weight: '35', reps: '8' }))
  const strength = entryData(fields({
    exercise: '1', minutes: '20', distance: '1', steps: '50', calories: '10', source: 'ESTIMATED',
  }, ['distance', 'steps', 'calories', 'source']), [first, second])
  const time = entryData(fields({ exercise: '12', minutes: '10' }), [])
  assert.deepEqual(workoutData(form, [strength, time]), {
    date: '2024-02-29', memo: null, exercises: [{
      exercise_id: 1, minutes: 20, distance_km: null, steps: null, calories: null, calorie_source: null,
      sets: [first, second],
    }, time],
  })
  form.set('memo', '  メモ  ')
  assert.equal(workoutData(form, [time]).memo, '  メモ  ')
})

test('独自種目は名前の前後の空白を除き、分類に対応する記録方法と対象部位を選ぶ', () => {
  const values = { exerciseName: '  種目A  ', part: '胸', strengthType: 'BODYWEIGHT', activityType: 'DISTANCE' }
  assert.deepEqual(exerciseData(fields({ ...values, category: 'STRENGTH' })), {
    name: '種目A', category: 'STRENGTH', record_type: 'BODYWEIGHT', body_part: '胸',
  })
  assert.deepEqual(exerciseData(fields({ ...values, category: 'RUN' })), {
    name: '種目A', category: 'RUN', record_type: 'DISTANCE', body_part: null,
  })
})

test('前回実績がない場合と、複数明細の自重・距離・歩数ゼロを区別する', () => {
  assert.equal(previousText({}), 'この種目は初めての記録です。')
  const strength = entryData(fields({ exercise: '5', minutes: '10' }), [setData(fields({ reps: '8' }))])
  const walk = entryData(fields({ exercise: '11', minutes: '5', distance: '0.125', steps: '0' }), [])
  assert.equal(previousText({ date: '2024-02-29', exercises: [strength, strength] }),
    '前回 2024-02-29　10 分 / 自重 × 8 回、10 分 / 自重 × 8 回')
  assert.equal(previousText({ date: '2024-03-01', exercises: [walk] }), '前回 2024-03-01　5 分 / 0.125 km / 0 歩')
})

test('編集先・JSON・CSRFヘッダーを維持し、保存成功時は整数IDを返す', async t => {
  const url = '/workouts?editId=21'
  const request = { date: '2024-02-29', memo: null, exercises: [entryData(fields({ exercise: '12', minutes: '5' }), [])] }
  const post = t.mock.method(globalThis, 'fetch', async () => Response.json(21))
  assert.deepEqual(await save(url, 'test-only', request), { id: 21 })
  assert.equal(post.mock.callCount(), 1)
  assert.deepEqual(post.mock.calls[0]!.arguments, [url, {
    method: 'POST', body: JSON.stringify(request),
    headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': 'test-only' },
  }])
})

test('保存結果のリダイレクト・入力違反・不正なID・JSON以外の応答を区別して再送しない', async t => {
  const request = { name: '種目A', category: 'WALK', record_type: 'STEPS', body_part: null }
  const submit = () => save('/workouts/exercises', 'test-only', request)
  let response = Object.defineProperty(new Response(), 'redirected', { value: true })
  const post = t.mock.method(globalThis, 'fetch', async () => response)
  assert.deepEqual(await submit(), { redirected: true })
  response = Response.json({ message: '入力エラー' }, { status: 400 })
  assert.deepEqual(await submit(), { message: '入力エラー' })
  const unknown = { message: '保存結果を確認できませんでした。ログイン状態と運動履歴をご確認ください。' }
  response = Response.json({ message: '内部エラー' }, { status: 500 })
  assert.deepEqual(await submit(), unknown)
  response = Response.json(Number.MAX_SAFE_INTEGER + 1)
  assert.deepEqual(await submit(), unknown)
  response = new Response('invalid')
  assert.deepEqual(await submit(), { message: '通信に失敗しました。再送信する前に保存結果をご確認ください。' })
  assert.equal(post.mock.callCount(), 5)
})
