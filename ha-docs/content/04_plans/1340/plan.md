# record への移行判断と計測（Issue #1340）

## 判断基準

[DB 規約](../../../../.agents/guidelines/database.md) に沿い、旧 entity.custom の10型を [dto](../../../../ha-db/src/main/java/jp/co/ha/db/dto/) と [condition](../../../../ha-db/src/main/java/jp/co/ha/db/condition/) に移した。取得後に値を書き戻す経路を調べ、テスト用の setter 呼び出しだけがある型はコンストラクタでデータを作成する形に変更した。

| 対象 | 判断理由 | 変更前の行数 | 変更後の行数 |
| --- | --- | ---: | ---: |
| CompositeHealthInfo | 健康情報と BMI 範囲の11列を一度に取得。キー継承を外して両 ID を record に保持 | 216 | 56 |
| CompositeHealthInfoKey | 健康情報と所有者の ID を両方要求する検索専用 record | 61 | 21 |
| CompositeInquiry | 状態と種別の外部結合に対応する record。名称や対応者の null を保持 | 257 | 55 |
| CompositeMonthlyRegData | ユーザ・健康情報で共用する日別登録件数と登録日の record | 64 | 21 |
| CompositeRootUserInfo | ログイン情報と権限1件を取得する record。編集時は別の更新用 Entity に転記 | 262 | 56 |
| CustomJobData | 実行履歴の record。管理 API 用の7引数と日次分析用の5引数で同じ型を使用 | 174 | 56 |
| CompositeUser | 通常クラスを維持。検索後のメールアドレス復号に setter が必要 | 365 | 370 |
| RecoveryAccount | 既存 record を移動。暗号化された登録先とバージョンを保持 | 16 | 24 |
| RecoveryMailRequest | 既存 record を移動。送信先の暗号文と試行回数を保持 | 16 | 24 |
| RecoveryToken | 既存 record を移動。アドレスの識別値、バージョン、有効期限を保持 | 23 | 31 |
| 合計 | 新規 record 6型、既存 record 3型、通常クラス1型 | 1,454 | 714 |

- HealthInfoPeriodCondition は両端の日時を必須とし、省略可能な利用者 ID と逆転期間の0件取得を維持した。HealthInfoCountCondition は ID の各組合せが有効なので任意指定のままにした。SortColumns は定数と許可列の検証を担当する enum のままとした。
- ページと上限は既存の SelectOption で検証する。今回の record は数値、文字列、日付・日時を保持し、コレクションを保持する型はない。
- テーブル対応 Entity 16型は既存のマッピングと利用方法を保つ。特に登録・更新では採番、日時設定、暗号化の書き戻しがある。マスタもテーブル対応の型をそのまま利用し、同一列の取得専用 DTO を追加しない。

## 参照と互換性

[MyBatis のコンストラクタマッピング](https://mybatis.org/mybatis-3/sqlmap-xml.html#constructor) に従い、各 SQL の取得列を idArg または arg で引数に対応付ける。外部結合の欠損列には参照型を使う。日次分析では起動パラメータを SELECT しないため、[BatchJobExecutionMapper.xml](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/BatchJobExecutionMapper.xml) に5列用の resultMap を分け、型と引数順を指定した。管理 API の履歴単位のページングは変更しない。

[BeanUtil](../../../../ha-common/src/main/java/jp/co/ha/common/util/BeanUtil.java) は record の読み取りに RecordComponent のアクセサを使う。コピー先は従来どおり setter を持つ応答・表示用のクラスとする。異なるパッケージの旧クラスを Java のオブジェクト直列化で復元する機能は追加していない。

検索結果が単体・リスト・Optional のいずれでも、従来の AOP と復号処理を使用する。CompositeUser のメールは復号後に書き戻す。回復用の暗号文は復号処理に渡さない。機微な値はフィールドのマスクに加え、record 自動生成の文字列表現でも露出しないようにした。

## 計測範囲

[#1337 完了時](../1337/plan.md) の e1af65376 と今回の作業ツリーで、空行とコメントを含む物理行を同じ方法で比較した。新規 record 6型は1,034行から265行に減少。移行対象10型では740行減少した。

| ha-db 本体 | 変更前 | 変更後 | 差 |
| --- | ---: | ---: | ---: |
| Java 52ファイル | 5,971 | 5,238 | −733 |
| XML 20ファイル（mybatis-config.xml を含む） | 1,432 | 1,455 | +23 |
| 合計 | 7,403 | 6,693 | −710 |

この集計に呼び出し元のモジュール、テスト、DDL、ドキュメントは含めていない。
