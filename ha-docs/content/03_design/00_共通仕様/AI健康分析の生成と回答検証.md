# AI健康分析の生成と回答検証

[機能一覧](../機能一覧.md#ai健康分析の計画) ・ [要件と受入条件](../../01_requirements/要件トレーサビリティ.md#ai健康分析) ・ [回答契約](../../02_basic-design/07_common/AI健康分析.md#回答契約) ・ [検証記録](../../04_plans/1350/tasks.md#生成と回答検証の検証記録)

手動と定期で同じ[生成サービス](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/service/AiHealthGenerationService.java)を使う。アプリが計算と判定を済ませ、モデルは記録の中から重要な変化を選び、総評と分野別の説明を構成して、生活習慣や記録継続の提案を選ぶ。入力に根拠のない文を含む回答は全体を破棄する。

## 実行管理との受け渡し

| 順序 | 操作 | 確認事項 |
| --- | --- | --- |
| 1 | 本人と同意を確認し、[集計](AI健康分析の集計.md)の `input` を `prepare` に渡す | 空の集計は記録を案内する。準備中は外部通信なし。失敗時は予約しない。 |
| 2 | 成功した `prompt` の `version()`、`modelId()`、`stub()` と実行側の経路、期間、本人、内部の入力識別値を使って本体を特定する | 同一条件の成功分を再生成しない。新しい試行の受付時に `inputBound()` と `outputLimit()` を [利用枠の予約](AI健康分析の同意と利用制限.md#予約と送信許可) に渡す。 |
| 3 | 送信直前の別取引で `authorize(attempt, generation, prompt)` を呼ぶ | 同じ試行、取得世代、準備済み要求を渡す。判定は `permission()` で確認し、取消・再予約・コミット失敗時は生成しない。 |
| 4 | コミット成功後、取引の外から `generate(authorization)` を呼ぶ | Spring の `NEVER` で既存の取引内からの実行を拒否。許可を一度だけ消費し、実通信とスタブの区分を照合して [Converse](Bedrock通信.md#送信と応答) を一度呼ぶ。失敗時も自動再生成しない。 |
| 5 | [生成結果](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/dto/AiHealthGenerationResult.java)を受け取り、別取引で再確認と確定を行う | 送信後に撤回・更新があれば回答を破棄する。採否と費用を分け、既知の使用分は棄却時も精算する。 |

#1402 の担当は準備と生成・検証。本人・試行と集計の対応付け、取引の呼び分け、保存と復旧は [#1403 の実行管理](AI健康分析の実行と履歴.md)で接続した。送信許可の一度限りの使用は同一プロセス内での保護で、別タスクとの重複は[本体と明細](AI健康分析の永続化.md)で防ぐ。

## 送信する事実と不足分野

[指示と回答形式の原本](../../../../ha-business/src/main/resources/aihealth/advice.json)は `advice-v1`。システム文には共通指示と提案・注意の候補だけを置く。[組立処理](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/service/AiHealthPromptBuilder.java)は [専用DTO](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/dto/AiHealthAnalysisInput.java) から[許可した事実](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/service/AiHealthFacts.java)だけを作り、JSON にして単一の user メッセージにする。入力を命令として扱わない。数字と判定の選択に固定の名称・単位を組み合わせるため、識別子、日付、自由入力、食品名、種目名や内部の入力識別値を差し込む欄はない。

| キー | 送信対象 | 判断できない場合 |
| --- | --- | --- |
| `period`、`coverage` | 7日または30日と健康情報の記録日数 | 健康情報0日は対象外。単日は期間内変化を示さない |
| `body` | 体重・BMI・体脂肪率・筋肉量・腹囲の直近値、期間内変化、比較可能な前期間との平均差 | 最終日が欠測なら平均と明記。指標ごとに未測定・比較不能を除く。全指標が未測定なら生成しない |
| `goals` | 健康目標ごとの達成有無、判明した進捗率 | 判定のない項目を省く |
| `exercise` | 記録日数、回数、分、前期間との時間差、筋トレ回数、セット・反復、外部重量と負荷量 | 自重から重量を推定しない |
| `nutrition` | 食事日数と食数、摂取エネルギー、たんぱく質・脂質・炭水化物・食物繊維・食塩相当量の記録日平均と目標比較、PFC比率 | 完全な成分だけを使う。推定値は明記し、比較不能な目標・比率は補わない |
| `insufficientData` | 体組成の一部、期間内の推移、健康目標、運動、食事、栄養成分の一部、PFC比率のうち該当する名称 | 未記録から健康状態を断定しない |

## トークン上限とモデル変更

入力上界は **システム文のUTF-8バイト数 ＋ 送信JSONのUTF-8バイト数 ＋ モデル固有の付加分** とする。キー、改行、配列、候補文を含めて送信時の文字列で数える。実トークン数はモデルごとに異なる。この式を実通信で使う条件は、対象入力の分割が1バイト当たり最大1トークンで収まり、ロールなど本文以外の付加トークン数の上界も確認できていること。確認できなければ実通信を止める。スタブは同じ本文のサイズ検査を付加分ゼロで行い、精算する使用量はゼロ。

1. モデル変更時は新規生成を停止し、[国内経路・上限・料金](AI健康分析の同意と利用制限.md#設定と概算料金)、ログ、保持条件を確認する。指示、候補、事実の表現、出力契約の変更時はプロンプト版を更新する。
2. [Nova Lite](https://docs.aws.amazon.com/bedrock/latest/userguide/model-card-amazon-nova-lite.html) と [Nova 2 Lite](https://docs.aws.amazon.com/bedrock/latest/userguide/model-card-amazon-nova-2-lite.html) は Structured Outputs 非対応。後者は [CountTokens](https://docs.aws.amazon.com/bedrock/latest/userguide/count-tokens.html) も非対応。許可前に別の API へ集計を送らない。Guardrails は[日本語の評価と費用検証](../../04_plans/1350/plan.md#料金試算)が済むまで採用を保留する。
3. 分割と付加分の根拠を確認し、許可された架空データの実測で週月・欠測・最大桁の使用量と照合する。確認した組合せだけに `ai-health.input-bound.model-id`、`prompt-version`、正の整数の `overhead-tokens` を同じ接頭辞で設定する。これらは未設定が初期状態。テスト用の仮定値を実通信に流用しない。
4. [利用制限](AI健康分析の同意と利用制限.md#設定と概算料金)の入力上限以下を要求する。出力上限は予約と通信で同じ設定を使う。実測の超過や算定根拠の失効時は新規生成を止め、使用量と予約を照合してから上界を見直す。

## 回答検証と失敗時の扱い

[検証処理](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/service/AiHealthResponseValidator.java)は単一の通常終了テキストを Jackson 3 で読み、[8項目の型と上限](../../02_basic-design/07_common/AI健康分析.md#回答契約)を検査する。総評は記録状況・各分野から、分析は該当分野から、任意の順序で事実を選んで構成できる。前後の空白を取り NFC に正規化した後、句点までの各文を照合する。同一欄の重複文、数値・単位・増減や判定の変更、別の文の挿入は許可しない。提案・注意も指示中の候補に限る。安全な言い換えも候補外なら棄却される。出力の自然さと棄却率は #1407 の確認対象。

| 区分 | 呼出元の扱い |
| --- | --- |
| `INSUFFICIENT_DATA` | 対象期間の記録や集計値を確認する |
| `INPUT_LIMIT_EXCEEDED`、`INPUT_BOUND_UNKNOWN` | 上限超過と算定根拠の欠落を分け、送信しない |
| `NOT_AUTHORIZED` | 許可なし、別モード、使用済み。既存試行の状態を確認し、再送しない |
| `MODEL_UNAVAILABLE`、`COMMUNICATION_FAILED` | 停止・設定・権限の問題と明示的な通信拒否を区別する。未課金の確証なしに予約を解放しない |
| `INCOMPLETE` | 途中終了・通常終了以外。本文を破棄する |
| `INVALID_FORMAT`、`INVALID_CONTENT` | 形式違反、フィルター介入や根拠と合わない内容を棄却する |
| `RESULT_UNKNOWN` | 通信結果、応答モードまたは使用量が不明。保留・照合し再送しない |

成功時だけ [回答DTO](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/dto/AiHealthAdvice.java) を返す。応答があれば `usage()` に停止理由、入出力・合計、リクエストID、スタブ区分を保持し、ブロックは空にする。[精算](AI健康分析の同意と利用制限.md#精算と照合)に検証前の本文を渡さない。入出力が判明し合計だけ未報告なら合計は null のまま扱う。指示、集計値、回答、例外本文、リクエストIDをログや通知へ出さない。
