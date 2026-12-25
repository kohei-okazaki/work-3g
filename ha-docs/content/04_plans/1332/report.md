# ha-db 最適化の成果報告（#1332）

[親 Issue](https://github.com/kohei-okazaki/work-3g/issues/1332) の対象は Phase 0〜5。2026-12-19 JST に `feature/version1.0.0` で 13 件のサブ Issue がクローズ済みであることと、各コミットが対象版の履歴にあることを照合した。

**本体は 39,565 行から 6,676 行へ 83.13% 減少した。** 19 組の Mapper と XML にある 92 操作すべてに本体の利用先がある。全 7 モジュールの品質ゲートに合格した。以降は [#1346](https://github.com/kohei-okazaki/work-3g/issues/1346) で各アプリと業務層の責務を扱える。

## 比較対象と明細

- 対応前は [#1345 の計測記録](../../../../ha-db/baseline-1345.md) と同じ `b871d3bad313ffc6db08d1b3171222642d85e055`。対応後は #1344 反映済みの `9c7726145e83c7ac93e533739eee54a4b5626427`。この報告と参照リンクの追加は集計外。
- [ファイル差分](files.tsv) は `git diff --no-renames --name-status b871d3bad 9c7726145` の全パス。変更 M 256、追加 A 62、削除 D 65。移動は旧パス削除と新パス追加に分けた。サブ Issue のコミットに同時に含まれた変更も含む。
- [廃止・移動したクラス、メソッド、SQL の一覧](changes.md) と [現行の全 SQL・利用先一覧](usage.tsv) は ha-db 本体が対象。利用先はコンパイル済み全モジュールの本体から Mapper の型とメソッド名を突合し、Reader が組み立てる queryId を補った。呼び出し箇所の有無を示すもので、実運用の呼び出し頻度は測定していない。

## サブ Issue と確認結果

| Phase | Issue | 反映コミット | 最終状態・検証根拠 |
| --- | --- | --- | --- |
| 0 | [#1345](../../../../ha-db/baseline-1345.md) | `ef0879970` | 規約・計測条件を確定。旧版の物理行数・宣言・SQL 件数を再集計し基準値と照合した。 |
| 1 | [#1333](../1333/tasks.md) | `50ed0ee34` | 空条件で全件に作用する汎用更新・削除を廃止。現行 UPDATE 14、DELETE 9 のすべてで動的要素の外に対象限定の WHERE がある。 |
| 1 | [#1334](../1334/tasks.md) | `5329e4834` | 外部入力の直接展開を廃止。残る式はすべて SortColumns 経由。 |
| 2 | [#1335](../1335/tasks.md) | `ade15e448` | 未使用 CRUD を削除。現在の SQL ID と Java 宣言は一対一で、参照のない resultMap は 0 件。 |
| 2 | [#1336](../1336/tasks.md) | `1595f9d46` | 16 表で単一主キーを Entity に移した。カラムの型、主キーの受け渡しと書き戻しを維持。 |
| 2 | [#1339](../1339/tasks.md) | `0e116764e` | RowBounds を廃止。画面・API 8 件、Batch 4 件のページ検索を MySQL の LIMIT に統一。 |
| 3 | [#1338](../1338/tasks.md) | `a7b1da63b` | 結合・回復・パージ・ジョブを主テーブルに集約。[呼び出し元と統合先](../1338/plan.md) を照合。 |
| 3 | [#1337](../1337/tasks.md) | `e1af65376` | 汎用の条件生成と SQL フラグメントを廃止。用途ごとに限定した検索とバインドを検証。 |
| 3 | [#1340](../1340/tasks.md) | `1a4742c7f` | 検索条件と取得専用 DTO を分離し、record の引数順、NULL、暗号化対象を確認。 |
| 4 | [#1341](../1341/tasks.md) | `4cefb0bac` | JDBC 生成キーの取得を 6 件に統一。並行登録・ロールバックを専用 MySQL で検証。 |
| 4 | [#1342](../1342/tasks.md) | `8d149641e` | Starter によるセッション構成と同名 XML 読み込みを local・dev で確認。 |
| 4 | [#1343](../1343/tasks.md) | `667b85a2f` | 親 POM の Starter に依存を集約。4 アプリの起動を確認。 |
| 5 | [#1344](../../../../.agents/guidelines/database.md) | `9c7726145` | [共通指示](../../../../AGENTS.md)、[モジュール指示](../../../../ha-db/AGENTS.md)、[検証 Skill](../../../../.agents/skills/code-change-verification/SKILL.md)、[構成](../../../../ARCHITECTURE.md)、[README](../../../../ha-db/README.md)、[検証手順](../../../../ha-db/coverage.md) と Wiki を整備。Flyway の操作制限を維持。 |

#1338 と #1337 の個別検証は依頼により JUnit に限定した。今回の最終検証はこの 2 件を含む統合後の全変更が対象。#1344 で実行した ha-docs のテスト 13 件と静的生成は Java の集計外。

## コード量

両コミットの `ha-db/src` で空行・コメントと末尾改行のない最終行を含む物理行を数えた。本体は main の Java と XML、テストは test の Java（XML は両版とも 0）。POM、properties、Flyway SQL、生成物を除外した。型の分類は重複するため合算しない。

| 項目 | 前 | 後 | 増減 | 理由・範囲 |
| --- | ---: | ---: | ---: | --- |
| Java ファイル | 86 | 52 | −34 | 本体。テストは別に 9 → 9 |
| XML ファイル | 24 | 19 | −5 | 設定 XML を含む |
| Entity | 16 | 16 | 0 | テーブルに対応する可変 class |
| Key | 17 | 1 | −16 | 所有者を含む検索条件だけを維持 |
| Example | 17 | 0 | −17 | BaseExample を含む |
| GeneratedCriteria | 16 | 0 | −16 | 比較条件を用途別 SQL に移した |
| Criteria・Criterion | 32 | 0 | −32 | 各 16 型を廃止 |
| condition 直下の型 | 0 | 4 | +4 | 検索条件 3 record と許可列の enum |
| dto 直下の型 | 0 | 9 | +9 | 取得結果 8 record と 1 class |
| entity.custom 直下の型 | 10 | 0 | −10 | condition と dto へ移動 |
| mapper.custom 直下の Mapper | 8 | 0 | −8 | 既存 16 件と新設 3 件のテーブル別 Mapper に集約 |
| Mapper インターフェース | 24 | 19 | −5 | ジョブ履歴・メール要求・試行制限を独立した表として扱う |
| Mapper 宣言メソッド | 230 | 92 | −138 | Provider 内部の実装メソッドを除く |
| Mapper XML | 23 | 19 | −4 | 全 Mapper と同名で対応 |
| XML ステートメント | 229 | 92 | −137 | SELECT 88→54、INSERT 35→15、UPDATE 69→14、DELETE 37→9 |
| Provider 込みの SQL | 230 | 92 | −138 | パージの振り分けを Tasklet に移した |
| RowBounds 引数 | 16 | 0 | −16 | アプリ側での読み飛ばしを廃止 |
| useGeneratedKeys の INSERT | 4 | 6 | +2 | 採番値の利用先がある登録で指定 |
| resultMap | 26 | 24 | −2 | 結合結果・record の constructor を含む |
| SQL フラグメント / include | 51 / 152 | 0 / 0 | −51 / −152 | SQL ID ごとに条件と列を明示 |
| MyBatis 設定ファイル | 2 | 0 | −2 | mybatis-config.xml と mybatis.properties を廃止 |
| MyBatis 関連の直接依存 | 3 | 1 | −2 | 親 POM で Starter だけを宣言 |
| Java 行数 | 34,684 | 5,236 | −29,448 | 本体 |
| XML 行数 | 4,881 | 1,440 | −3,441 | 本体 |
| **本体合計** | **39,565** | **6,676** | **−32,889** | **83.13% 減** |
| テスト行数 | 1,418 | 1,963 | +545 | 契約・結合・構成テストを拡充 |
| **総行数** | **40,983** | **8,639** | **−32,344** | **78.92% 減** |

Codex のトークン消費量は未計測。用途別メソッドから同名 XML の 1 ステートメントにたどれ、汎用条件クラスと入れ子のフラグメントを横断する必要がなくなった。行数からトークン削減率は算出していない。

## 残した処理と影響範囲

現行の本体 52 型と明示宣言 387 件を次の単位で確認した。呼び出し元の調査には本体の class ファイルに加え、XML、OGNL、DI、AOP も使った。

| 対象 | 型 | 明示宣言 | 確認方法 |
| --- | ---: | ---: | --- |
| Mapper | 19 | 92 | Java のメソッド参照と Batch の queryId を SQL ID に突合。 |
| Entity・DTO | 25 | 278 | getter・setter 270 件中 121 件に本体からの直接参照あり。残り 149 件は対応する resultMap のプロパティまたは SQL バインド名と照合。ほかに機微情報を出さない toString 7 件と分析用コンストラクタ 1 件。 |
| condition | 4 | 7 | 必須値を検査するコンストラクタ、列の許可リストと OGNL が使う並び順の組み立て。 |
| 設定・Aspect・BatchPaging | 4 | 10 | Bean 2 件、Aspect の注入・4 種の処理・型判定、ページ位置の検査とインスタンス化防止。 |

プロパティ単位の照合は、個々の getter・setter がともに実行されたことまでは示さない。MyBatis、BeanUtil、暗号化処理からも参照されるため、Java の直接参照の有無だけでは削除しなかった。

### Entity・条件・結果型

- [単一キーの統合](../1336/plan.md) 後、16 Entity は主キーを直接保持する。採番、登録・更新日時、暗号化の書き戻しに必要な getter・setter、`@Entity`、マスキング用の注釈を維持した。テーブル外の結果列は DTO に置いた。
- `CompositeHealthInfoKey` は健康情報 ID と所有者 ID の両方を要求する record。片方の ID だけで他人の行を取得しない。残りの条件は `HealthInfoPeriodCondition` と `HealthInfoCountCondition`。件数の任意条件を本人確認に流用しない。
- [record への移行](../1340/plan.md) は上記の所有者確認キーに加え、`CompositeHealthInfo`、`CompositeInquiry`、`CompositeMonthlyRegData`、`CompositeRootUserInfo`、`CustomJobData`。後者は 7 列の画面用と 5 列の分析用の 2 経路がある。回復用の `RecoveryAccount`、`RecoveryToken`、`RecoveryMailRequest` は既存 record を移した。取得後にメールアドレスを復号する `CompositeUser` は可変 class のまま。
- 直列化可能な 16 Entity は [MapperContractTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperContractTest.java) が `ObjectStreamClass` で主キーフィールドを検証する。元から直列化可能だった結合・集計 DTO 5 型も公開契約を維持した。旧版の保存済みオブジェクトを新パッケージで復元する互換性は保証しない。Caffeine はプロセス内で再読込でき、旧オブジェクトを永続化して再利用する経路は見つからなかった。
- [DataBaseCommonAspect](../../../../ha-db/src/main/java/jp/co/ha/db/aspect/DataBaseCommonAspect.java) は注釈経由で挿入・更新日時と暗号化、単体・一覧・Optional の復号、削除時のログ処理を担当する。[DbCacheConfig](../../../../ha-db/src/main/java/jp/co/ha/db/config/DbCacheConfig.java) と [db-cache.properties](../../../../ha-db/src/main/resources/db-cache.properties) は BMI 範囲 30 分、管理者権限 90 分という異なる有効期間のために必要。いずれも変更なし。

### Mapper と SQL

- Java の直接参照 88 件は ha-business 86 件、ha-batch のパージ 2 件。残る 4 件は [Batch の Reader](../../../../ha-batch/src/main/java/jp/co/ha/batch/) 6 クラスが queryId で読み取る。うち健康情報の期間抽出は月次・外部連携・分析で共用。Mapper の直接呼び出しを Controller に追加していない。
- [残した汎用 CRUD](../1335/plan.md) のうち現在も同名の 23 件は、登録 12 件、全列更新 3 件、部分更新 6 件、ユーザ別ファイル設定の主キー検索 1 件、お知らせの物理削除 1 件。全列書き込みでは明示した NULL を渡し、部分更新では未指定列を変更しない。回復用の `insertToken` はダイジェストと世代を扱うため従来の `insert` と用途が異なる。権限明細の一括削除は権限管理 ID で限定し、パージは論理削除済みかつ期限以前に限定する。
- [SortColumns](../../../../ha-db/src/main/java/jp/co/ha/db/condition/SortColumns.java) は識別子と方向を列挙値から検証する。Mapper XML の `${...}` は 167 → 11 箇所。健康情報に 4 箇所、通信ログ、問い合わせ、状態、種別、お知らせ、管理者メモ、ユーザに各 1 箇所。すべて ORDER BY の検証済み式で、比較値・件数・オフセットはバインドする。[各 SQL の該当列](usage.tsv) を参照。
- [物理ページング](../1339/plan.md) の順序は主キー等で同順位を解消する。Batch の `BatchPaging.offset` は OGNL から参照され、ページ番号との不一致やオーバーフローを検出する。管理 API 5.11 は利用者が選択した実行履歴単位でページを確定し、引数を後から結合する。同じ実行の引数を分断せず、総件数とページの単位を揃えた。
- [自動採番](../1341/plan.md) は健康情報、ユーザ、管理者、権限管理、お知らせ、管理者メモの 6 件。登録件数と生成キーを区別し、`keyProperty` で書き戻す。旧 `selectKey` と `@@IDENTITY` は 0 件。DB の採番方式・主キー型・Flyway SQL に差分なし。
- [DbConfig](../../../../ha-db/src/main/java/jp/co/ha/db/config/DbConfig.java) は MapperScan とユーザ書き込み用のトランザクション設定を担当する。共通 YAML に追加が必要な MyBatis の上書きはない。[依存関係](../1343/plan.md) は Spring Boot 4.2.0 の BOM が MyBatis を管理しないため、親 POM の Starter 4.1.0 に従う。MyBatis 本体は 3.6.0 → 3.5.19、MyBatis-Spring は 4.1.0 のまま。ライブラリの追加・アップグレードなし。

### 利用側と開発規約

| 対象 | 影響と確認範囲 |
| --- | --- |
| ha-common | SelectOption のページ・上限検証、BeanUtil の record アクセサ読み取り。 |
| ha-business | CRUD サービスから用途別 SQL に接続。所有者・論理削除・期限、回復トークンの消費、送信キューのロックと再試行を確認。 |
| ha-api | 本体の差分なし。健康情報 API の既存 OpenAPI 契約を結合テストで確認。 |
| ha-dashboard・ha-root | ユーザ情報・健康情報・問い合わせ・ジョブ履歴の結果参照を更新。画面側の認証と API の応答・ページ境界を確認。 |
| ha-batch | 分析用 Reader・Processor の型、queryId、パージ先を更新。Step と再開時の読み取り範囲を確認。 |
| ha-tools・ha-pom | [#1341 の検証記録](../1341/tasks.md) の期間に依頼された JUnit 用 static import の規約変更と既知指摘一覧の整理を含む。解析条件の差を考慮し、今回の検証では設定を変更していない。 |
| ha-docs・開発規約 | [検索仕様](../../03_design/00_共通仕様/共通データ検索仕様.md) と DB 開発規約を照合。親 Issue の構成例にある mapper.custom は独立した責務が残らないため新設せず、#1345・#1344 の配置方針に統一。 |

## 品質検証

### 条件と実行コマンド

Windows 11 amd64、UTF-8、Amazon Corretto 25.0.2、Maven 3.9.11、Spring Boot 4.2.0、JaCoCo 0.8.14。Testcontainers 2.0.5 で専用 MySQL 9.7.4 を起動し、Flyway 12.11.0 を適用した。開発用 DB と本番 DB は使用していない。

対象コミットから `git archive` で対象外の ha-infra を除く追跡ファイルを展開し、標準検証と結合テストの作業ディレクトリを分けた。それぞれのルートから実行し、コマンド起動から終了までを測った。標準検証は Git Bash、結合テストは Windows の Maven を使用した。

```bash
bash ha-tools/scripts/verification/java.sh --all
mvn -f ha-pom/pom.xml -pl :ha-db -am clean test -P local -Dgroups=integration
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-api -am test -P local -Dgroups=integration -Dha.mysql.integration=true -Dtest=MySqlPersistenceIntegrationTest,AccountRecoveryPersistenceTest,HealthInfoOpenApiIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false
```

| 検証 | 前 | 後 | 増減 |
| --- | ---: | ---: | ---: |
| 標準検証（integration 除外） | 354.69 秒 | 321.02 秒 | −33.67 秒 |
| ha-db 専用 MySQL | 37.55 秒 | 35.84 秒 | −1.71 秒 |
| 同範囲の合計 | 392.24 秒 | 356.86 秒 | −35.38 秒 |
| 同範囲の JUnit 実行 / 成功 | 889 / 889 | 918 / 918 | +29 / +29 |
| 同範囲の失敗 / エラー / スキップ | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 |

時間は各 1 回の実測で、環境負荷やキャッシュの影響もある。SQL の応答速度は計測していない。3 番目のコマンドは #1345 の範囲外で、業務層 11 件と一般 API 2 件を追加で確認した（69.78 秒）。対象 3 クラスがない依存モジュールを通す指定を使い、Surefire XML で対象 3 クラスが実行されたことを確認した。別途実行済みの MapperMySqlTest と合わせて integration タグの全 4 クラスを網羅した。**今回の合計は 931 件成功、失敗・エラー・スキップ 0 件**。3 コマンドとも終了コードは 0。

### カバレッジと静的解析

標準検証の Surefire、JaCoCo XML、Checkstyle、SpotBugs XML を集計した。結合テスト分はカバレッジに加算していない。全体の率は各モジュールの実行数の合計を対象数の合計で割った値。差は丸め前の比率から計算したポイント差。

| 指標 | ha-db 前 → 後 | 増減 | 7 モジュール 前 → 後 | 増減 |
| --- | ---: | ---: | ---: | ---: |
| JUnit 実行 | 53 → 60 | +7 | 883 → 903 | +20 |
| JUnit 成功 | 53 → 60 | +7 | 883 → 903 | +20 |
| 失敗・エラー・スキップ（各） | 0 → 0 | 0 | 0 → 0 | 0 |
| 計測対象行 | 4,843 → 555 | -4,288 | 12,451 → 8,009 | -4,442 |
| 実行済み行 | 843 → 256 | -587 | 7,960 → 7,229 | -731 |
| 未実行行 | 4,000 → 299 | -3,701 | 4,491 → 780 | -3,711 |
| Checkstyle | 0 → 0 | 0 | 0 → 0 | 0 |
| SpotBugs | 0 → 0 | 0 | 115 → 113 | -2 |
| 行カバレッジ | 17.41% → 46.13% | +28.72 pt | 63.93% → 90.26% | +26.33 pt |
| 分岐カバレッジ | 39.46% → 87.18% | +47.72 pt | 79.36% → 87.89% | +8.53 pt |
| メソッドカバレッジ | 17.68% → 45.26% | +27.58 pt | 54.48% → 85.64% | +31.15 pt |
| クラスカバレッジ | 97.30% → 96.97% | -0.33 pt | 97.60% → 97.62% | +0.03 pt |

#### モジュール別の件数

| モジュール | JUnit 成功 | 対象行 | 実行済み行 | 未実行行 | Checkstyle | SpotBugs |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| ha-common | 208 → 209 | 1,869 → 1,881 | 1,704 → 1,710 | 165 → 171 | 0 → 0 | 8 → 8 |
| ha-db | 53 → 60 | 4,843 → 555 | 843 → 256 | 4,000 → 299 | 0 → 0 | 0 → 0 |
| ha-business | 263 → 269 | 2,149 → 1,987 | 1,983 → 1,822 | 166 → 165 | 0 → 0 | 32 → 32 |
| ha-root | 145 → 146 | 1,361 → 1,353 | 1,324 → 1,316 | 37 → 37 | 0 → 0 | 46 → 46 |
| ha-api | 28 → 28 | 71 → 71 | 71 → 71 | 0 → 0 | 0 → 0 | 0 → 0 |
| ha-dashboard | 127 → 127 | 1,318 → 1,318 | 1,286 → 1,286 | 32 → 32 | 0 → 0 | 1 → 1 |
| ha-batch | 59 → 64 | 840 → 844 | 749 → 768 | 91 → 76 | 0 → 0 | 28 → 26 |

#### モジュール別の JaCoCo カバレッジ（%）

| モジュール | 行 | 分岐 | メソッド | クラス |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 91.17 → 90.91 | 85.57 → 85.25 | 92.94 → 92.76 | 100.00 → 100.00 |
| ha-db | 17.41 → 46.13 | 39.46 → 87.18 | 17.68 → 45.26 | 97.30 → 96.97 |
| ha-business | 92.28 → 91.70 | 96.18 → 96.54 | 85.99 → 85.94 | 98.11 → 98.11 |
| ha-root | 97.28 → 97.27 | 83.78 → 84.25 | 95.62 → 95.63 | 100.00 → 100.00 |
| ha-api | 100.00 → 100.00 | 100.00 → 100.00 | 100.00 → 100.00 | 100.00 → 100.00 |
| ha-dashboard | 97.57 → 97.57 | 85.92 → 85.92 | 96.09 → 96.09 | 100.00 → 100.00 |
| ha-batch | 89.17 → 91.00 | 85.42 → 87.88 | 86.11 → 87.96 | 86.21 → 86.21 |

### 数値の読み方と回帰確認

- ha-db の計測対象は 4,288 行減り、実行済みも 587 行減った。未実行行が 3,701 行減ったことが行カバレッジ上昇の主因である。実装とテストを同時に変更しているため、最終的な上昇幅のうちテスト追加だけの寄与は算出できない。
- テストによる確認範囲は通常 53 → 60 件、専用 MySQL 6 → 15 件。個別の効果として [#1335](../1335/tasks.md) では同じ 4,887 行に対して NULL・バインド順の 2 テストを追加し、実行済みが 800 → 811 行に増えた。現在の ha-db の通常テストで未実行の 1 クラスは `HealthInfoCountCondition`。専用 MySQL の `distinguishesOptionalFiltersFromRequiredOwnership` が ID の組み合わせ 5 通りを検証する。
- ha-common、ha-business、ha-root は行カバレッジがわずかに低下した。すべてのモジュールで既存 POM の下限を満たし、新たな除外はない。SpotBugs の検出数は ha-batch の 2 件減少により全体で 115 → 113 件。新規指摘は 0 件。
- [SQL 契約テスト](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/) 54 件で公開操作・動的条件・列・バインド順・生成キー・ソートの許可列を確認。構成 2 件と Aspect 4 件を合わせて ha-db の標準 60 件。テストコードだけが参照する SQL は検出されなかった。
- [専用 MySQL](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java) では CRUD、空条件、所有者、論理・物理削除、同順位とページ境界、外部結合、集計、採番値を確認した。[業務層の永続化](../../../../ha-business/src/test/java/jp/co/ha/business/component/MySqlPersistenceIntegrationTest.java) と [回復処理](../../../../ha-business/src/test/java/jp/co/ha/business/recovery/DashboardUserRecoveryPersistenceTest.java) でマイグレーション、ロック、トランザクションを確認した。
- 4 アプリの ApplicationStartupTest、管理 API の RootPagedApiTest、認証・認可と回復処理、ha-batch の 64 件（HealthInfoReaderTest 7 件を含む）が成功。[一般 API 契約テスト](../../../../ha-api/src/test/java/jp/co/ha/api/healthinfo/controller/HealthInfoOpenApiIntegrationTest.java) も成功。既存 OpenAPI 定義・Flyway マイグレーションに差分なし。

## 完了判定と引き継ぎ

対象の 13 件、DB アクセス層、安全性、全体回帰、品質比較、規約の各項目を確認した。#1332 の指定範囲で検証の未実行や追加実装を要する項目は見つからなかった。既存テストと静的照合が検証範囲であり、全 SQL の本番データでの再現や全画面の手動操作は行っていない。

[#1346](https://github.com/kohei-okazaki/work-3g/issues/1346) には ha-business の CRUD サービスの統合、各アプリの Service 配置、業務ロジックとトランザクション境界、依存方向の整理と ArchUnit 検証を引き継ぐ。[利用先一覧](usage.tsv) の直接呼び出しと Batch の queryId を区別し、所有者・期限条件、復号、キャッシュ、ロック、実行履歴単位のページングを回帰確認に使う。
