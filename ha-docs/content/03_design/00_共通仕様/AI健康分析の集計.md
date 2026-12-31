# AI健康分析の集計

[機能一覧](../機能一覧.md#ai健康分析の計画) ・ [要件 AI-FR-002〜005](../../01_requirements/00_system/AI健康分析.md) ・ [基本設計](../../02_basic-design/07_common/AI健康分析.md#期間と集計) ・ [永続化](AI健康分析の永続化.md) ・ [試験の対応](../../04_plans/1350/tasks.md#集計の検証記録)

## 呼び出しと期間

[共通集計サービス](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/service/AiHealthAggregationService.java) は、本人確認と同意確認を済ませた一般利用者IDと [分析期間](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/dto/AiHealthAnalysisPeriod.java) を受け取る。Dashboard と Batch の実行処理への接続は後続で行う。集計中に推論、利用枠の予約、結果の保存は行わない。

1. 手動の `manual` は受付時の時計を Asia/Tokyo に変換し、その日を末日とする。定期の `scheduled` は初回・再実行とも当初の予定日の前日を末日とする。未来の予定日、7・30以外の日数、前期間が1001年より前になる日付は拒否する。
2. 末日を E、日数を N とし、対象を E−(N−1) から E、前期間を E−(2N−1) から E−N とする。日付列は両端を含む。測定日時は前期間初日0時以上、E の翌日0時未満で検索する。
3. `aggregate` を Spring の Bean 経由で呼び、両期間を同じ読取専用の REPEATABLE READ で取得する。既存取引に参加するときは外側の分離レベルが適用される。生成処理は集計の取引終了後に行う。
4. 今回の有効な健康情報が0日なら `Optional.empty()` を返す。前期間のみ、目標のみ、運動・食事のみの利用者も同じ扱い。本人の同意や利用制限の判定は集計の責務に含めない。

## 集計と欠測

[入力 DTO](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/dto/AiHealthAnalysisInput.java) の `period` は日数だけを表す。`coverage` は健康・運動・食事の記録日数、記録率（記録日数 × 100 ÷ N、%・小数1桁）、前期間の記録日数と両方に記録があるときの日数差を返す。差分の向きは健康目標を除いて今回から前回、実績から目標を引く。丸めは進捗率を除き最後に HALF_UP で行う。

### 健康・体組成と目標

[測定値の統計と目標判定](../../../../ha-business/src/main/java/jp/co/ha/business/measurement/calculator/MeasurementCalculator.java)はTOPとAI健康分析で共用する。

[日別最終値の SQL](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/HealthInfoMapper.xml) の `findAnalysisMeasurements` は本人の未削除行に限り、測定日ごとに測定日時の降順、同時刻なら健康情報IDの降順で先頭1行を採る。腹囲も同じ行から取り、古い行の値を混ぜない。TOP の全期間の最新値、移動平均用の延長期間や暦週・暦月は参照しない。

| 項目 | [集計方法](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/calculator/AiHealthCalculator.java) |
| --- | --- |
| `body` | 体重 kg、BMI kg/m²、体脂肪率 %、筋肉量 kg、腹囲 cm は小数3桁。体重のみ最大・最小も返す。体脂肪率の差はポイント。 |
| 各指標 | 今回と前期間で値のある日数を別々に持つ。平均はその日数で割る。変化量は有効日が2日以上のとき最後と最初の有効値の差。両期間に値があるときだけ未丸め平均の差を返す。 |
| 測定状況 | `NO_RECORD` は有効日なし、`MISSING_LATEST` は最終記録日だけを見たとき欠測、`SINGLE_DAY` は最終日のみ、`AVAILABLE` は最終日を含む複数日。最終日が欠測でも有効日の平均や変化量は計算できる。 |
| `goals` | 現在有効な行の登録・更新が期間内かそれ以前の場合だけ、[体組成の規則](体組成管理.md#永続化と目標判定)に従って目標、基準、目標−最新、達成有無を返す。最新値か目標がなければ判定しない。基準と目標が異なるときの進捗率は（最新−基準）×100÷（目標−基準）を小数1桁でゼロ方向に切り捨て、0〜100%に収める。 |
| `goalTiming` | 未設定は `NOT_SET`、期間後の設定・時点不明は `AFTER_PERIOD` で目標を渡さない。期間末までの設定は最終測定後なら `AFTER_MEASUREMENT`、それ以外は `ACTIVE`。削除済みの設定を復元しない。 |

### 運動と筋トレ

[運動の明細](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/WorkoutMapper.xml) を本人・未削除・実施日で取得する。[運動計算](../../../../ha-business/src/main/java/jp/co/ha/business/workout/calculator/WorkoutCalculator.java) の `summarize` は実績ID単位で運動回数と筋トレを含む実績数を数える。時間は種目明細につき1回、セット番号なしまたは1の行で加算する。

- `exercise.totals` は回数、分、筋トレ回数、セット数と総反復数、外部重量の最大 kg、重量 × 反復数の合計 kg・回を返す。重量・負荷量は小数2桁。自重はセット・反復数だけに含める。
- 未記録なら `exercise` は空。両期間に記録があれば `change` を返す。片方に外部重量がなければ重量・負荷量の差は空。未記録から運動不足を推定しない。

### 食事と栄養

[食数の SQL](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/MealMapper.xml) の `findAnalysisMeals` は未削除の食事を親1行につき1食と数える。食事の登録・編集で明細が必須なので、記録日数は明細が存在する食事の日付数と一致する。

[期間指定集計](../../../../ha-business/src/main/java/jp/co/ha/business/food/service/NutritionService.java) の `summaryBetween` は両端を含む。既存の暦日・暦週・暦月と同じ[成分集計](栄養成分の換算と集計.md)を使い、表示用の出典は取得しない。現在の食品マスタや運動の消費量は参照しない。

| `nutrition` の項目 | [送信用の選択と計算](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/calculator/AiNutritionCalculator.java) |
| --- | --- |
| 食数と摂取量 | 食数差は両期間に食事があるときだけ算出。摂取エネルギー kcal、たんぱく質・脂質・炭水化物・食物繊維・食塩相当量 g をコードと単位で選ぶ。合計、食事記録日平均と前期間平均との差は保存した表示桁（基本は kcal が整数、g が小数1桁）に丸める。 |
| 数値の充足状況 | 全明細数と数値ありの件数、今回と前期間の状態を返す。未登録は `NO_RECORD`、数値なしは `UNKNOWN`、一部のみは `PARTIAL`。合計・平均は `COMPLETE` のみ、平均差は両方が完全な場合だけ。微量・未測定・欠損をゼロにせず、推定値の区分を残す。 |
| PFC | 4P、9F、4C をその合計で割った比率（%・小数1桁）。未登録・成分不完全・分母ゼロなら値は空で理由を返す。 |
| 目標 | 各日に適用する最新の設定を使い、解除を反映する。設定日数、うち食事のある日数、末日の日目標と、全記録日に設定がある場合の目標合計を区別する。完全な実績と正の目標合計があるとき、差、達成率（%・小数1桁、上限なし）、丸め前の未達・一致・超過を返す。 |

## 送信対象と内部情報

[集計結果](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/dto/AiHealthAggregation.java) の `input` だけが送信候補。実日付、時刻、所有者や元行のID、認証情報、種目名、食品名、メモ、出典は入れない。集計結果や送信 DTO は文字列化しても値を表示しない。[共通設定](../../../../ha-common/src/main/resources/common.yml)で対象 SQL の引数と結果のログも抑止する。

[入力識別値](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/calculator/AiHealthInputDigest.java) は集計版、期間、順位確定後の計測、健康目標、運動明細、食事の更新世代、日別の適用目標と未丸めの栄養集計を固定順で照合する64桁の内部値。手動と翌日定期は同じ期間・同じ記録なら一致する。起動元を含めず、画面・送信・ログには渡さない。モデル、経路、回答定義を含むプロンプト版、実通信とスタブの区別は実行管理側が[一意条件](AI健康分析の永続化.md)に加える。

[期間](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/dto/AiHealthAnalysisPeriodTest.java) ・ [集計と JSON](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthAggregationServiceTest.java) ・ [栄養](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/calculator/AiNutritionCalculatorTest.java) ・ [専用 MySQL と食品の洗い替え](../../../../ha-business/src/test/java/jp/co/ha/business/component/MealMySqlTest.java)
