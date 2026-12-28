# 食品と栄養管理APIの共通仕様

**食品の照会・換算、食事・よく利用する食品の管理、期間集計と目標管理を実装済み。** ・ [要件 API-FR-007〜009](../../01_requirements/02_api/要件定義書.md) ・ [全操作](../機能一覧.md#食品と栄養管理の一般api) ・ [画面との共通業務](../../02_basic-design/07_common/食品と栄養管理.md)

[OpenAPI](../02_api/openapi.yaml) は [食品の契約テスト](../../../../ha-api/src/test/java/jp/co/ha/api/food/controller/FoodApiControllerTest.java)の5操作と[食事の契約テスト](../../../../ha-api/src/test/java/jp/co/ha/api/food/controller/MealApiControllerTest.java)の9操作、[期間集計・目標の契約テスト](../../../../ha-api/src/test/java/jp/co/ha/api/food/controller/NutritionApiControllerTest.java)の3操作を対象とする。各操作の API Service は [FoodApiSupport](../../../../ha-api/src/main/java/jp/co/ha/api/food/service/FoodApiSupport.java) で認可後に入力項目を検証し、操作に対応する共通業務を呼び出す。未定義・重複項目、文字列で渡した重量、余分な JSON は受け付けない。`ha-dashboard` のログインセッションを一般 API の認証には使わない。

## 受付と認可

[運動記録 API の処理順](./運動記録APIの共通仕様.md)に合わせる。全操作で次を確認する。

1. 必須ヘッダー `Api-Key` とパス `/api/{seq_user_id}` を受け付ける。ヘッダー欠落とパスの整数変換失敗は利用判定前に拒否する。[BaseAppApiController](../../../../ha-api/src/main/java/jp/co/ha/api/common/BaseAppApiController.java) は操作別の [リクエスト](../../../../ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/request/) にパスの利用者IDと API キーを設定し、キーの必須・長さを検証する。利用者 ID、食事 ID、明細 ID は正の符号付き64ビット整数。
2. パスの一般利用者が未削除で、パスワード期限が日本時間の当日以降であることを確認する。キーは小文字16進64桁。本人の `HEALTH_API_KEY` の外部キーに限り、認証世代、一致するダイジェスト、DB の UTC 現在時刻より後の期限、`NUTRITION_ALLOWED = TRUE` を要求する。
3. 許可は[外部キーの発行時](../01_dashboard/設計書_1.4.2.健康情報APIキー管理画面.md)に本人が選ぶ。[#1375](https://github.com/kohei-okazaki/work-3g/issues/1375) で既存キーの既定値を FALSE とし、外部キーだけ許可可能にする。運動の許可とは独立。登録用一時キーは消費せず拒否する。
4. 各 Service の `checkRequest` で利用を許可した後、`validateInput` でクエリ・JSON 本文を検証し、操作別のリクエストに値を設定する。本文ありは `application/json`。項目名はスネークケース、食品番号と分類は文字列、量は JSON 数値、日付は `yyyy-MM-dd`。未定義項目、所有者 ID、計算結果の指定を拒否する。
5. `ha-business` が本人の未削除の食事を検索し、明細 ID はその食事に属するものだけを許可する。お気に入り・目標にも本人条件を必須とし、更新時にも照合する。別の所有者と不存在を応答から区別できなくする。

## 応答と検索

`execute` は操作別のリクエストで業務処理を呼び出し、専用の [レスポンス](../../../../ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/response/) を返す。Controller が HTTP ステータスと本文を返し、Spring MVC が JSON に変換する。

| 条件 | 応答 |
| --- | --- |
| 正常 | HTTP 200、`{"result":"0","data":{}}` の `data` に各設計書の結果を格納。食事削除・よく利用する食品の解除は `{"result":"0"}`。摂取目標の全解除は適用開始日と解除後の4項目を返す。 |
| 認証・許可・入力違反、対象なし、他人、削除済み | HTTP 400、`{"result":"1","error":{"code":"CW0017","detail":"利用権限または入力内容を確認してください。"}}`。副作用なし。 |
| マスタ未登録 | 認証成功後、現在のマスタを必要とする操作だけ HTTP 400 と上記形式で `error.reason = NO_MASTER`。履歴・集計は保存値を使える。 |
| 選択した食品の内容変更・本人の更新競合 | HTTP 400、同じ形式に `error.reason = FOOD_CHANGED` または `STALE_MEAL` を追加。再取得し、確認するまで書き込まない。 |
| 予期しない障害 | 更新をロールバックし、既存の共通例外処理で HTTP 400、`CE0002` を返す。[食事の障害通知](../../../../ha-api/src/main/java/jp/co/ha/api/food/controller/MealApiExceptionHandler.java)では例外の種類と発生箇所だけを引き渡す。キー、メモ、栄養記録、例外本文を応答・ログ・通知に含めない。 |

一覧の `page` は0始まりの整数（0〜2,147,483,647、省略時0）、1ページ20件固定。DB で親単位に取得し、`items`、`page`、`has_next` を返す。結果なしや末尾超過は空配列と `false`。分類・成分の全件一覧はページングしない。

## データ項目

| 項目 | 内容 |
| --- | --- |
| `source` | `edition, updated_on, correction_date, correction_no, citation, url`。換算・集計時は `calculated = true`。`sources` は関係する版の配列。 |
| `food` | `food_no`（5桁）、`food_name`、`category_code`（2桁）、`category_name, cooking_state, base_weight_g`。状態が抽出できなければ NULL。 |
| `nutrients[]` | 各成分の `code, name, unit, scale, value, status, note_mark, energy_used`。`value` は指定した基準または重量での未丸め値、数値なしは NULL。[状態と採用列](./食品成分表の取込仕様.md#数値と記号)を維持する。 |
| `meal` | `meal_id, revision, date, meal_type, memo, items[], totals[], sources[]`。明細は `detail_id, food, weight_g, nutrients[]`。`revision` は保存ごとに増える正整数。 |
| `totals[]` | 成分別の `code, name, unit, scale, total, status, known_count, item_count, flags[]`。`status` は [集計状態](./栄養成分の換算と集計.md#不明な成分を含む場合)。`flags` に推定・微量・欠損等の元の状態を重複なく返す。`total` は未丸めの合計または既知分、数値なしは NULL。 |
| 期間・日別の `totals[]` | 上記に `average, goal, difference, achievement_rate` を追加。[記録日と有効目標](./栄養成分の換算と集計.md#日付と目標)に従い、差分は摂取量から目標を引く。 |
| `pfc` | 期間・日別の `protein_pct, fat_pct, carbohydrate_pct, reason`。[算出不可の理由](./栄養成分の換算と集計.md#pfcと摂取カロリー)を区別する。 |
| `goals` | `energy_kcal, protein_g, fat_g, carbohydrate_g`。[目標の単位と範囲](./栄養成分の換算と集計.md#日付と目標)を適用。未設定は NULL。 |

`value` と `total` は再検算用の未丸め値を返し、`scale` で画面表示の桁を伝える。期間集計の平均・差分は成分の表示桁、達成率・PFC 比率は小数1桁で確定する。画面の表示値も共通業務で求める。

## 食事の入力

- `date` は 1001-01-01 から日本時間の当日までの実在日、`meal_type` は `BREAKFAST / LUNCH / DINNER / SNACK`（朝食・昼食・夕食・間食）。同日同区分に複数食を許す。`memo` は任意で500文字以内、未指定は NULL。
- `items` は入力順に1〜30件。各行に `food_no` と `weight_g`（0.1〜9,999.9 g、小数1桁以内）を指定する。同じ食品を別明細にできる。追加は `selection_hash`、既存行は `detail_id` の一方だけを付ける。既存行の食品は変更できない。
- [保存・再利用時の照合](../../02_basic-design/07_common/食品と栄養管理.md#食事の保存と再利用)に従い、本人・全明細を検証してから保存する。日付、上限、桁数、認可、選択後の変更、部分的な保存失敗を画面と API の両方で検証する。

## クライアントの切替

#1418 で食品検索・詳細・換算・栄養素・食事・お気に入りから `version_id` を、再利用から `previous_version_id` を削除した。旧パラメータは HTTP 400。旧クライアントの書込みを止め、[OpenAPI](../02_api/openapi.yaml) と同時に切り替える。検索はページごとに現在の内容を返すため、更新をまたぐ場合は先頭から再検索する。

詳細・換算または再利用の利用可能な `food.selection_hash` を新規明細に渡す。食品の名称・分類・成分・出典等から算出する64桁の小文字16進数で、DB に保存せず、マスタの検索にも使わない。保存時に再照合し、変更・廃止時は `FOOD_CHANGED` として全体を戻す。再取得後に利用者が確認するまで再送しない。同じ内容の再取込ならそのまま登録できる。旧 `NOT_PUBLISHED` に代わり未取込は `NO_MASTER`、食事の更新競合は引き続き `STALE_MEAL` を返す。
