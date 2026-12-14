# Issue #1289 の作業と検証

- [x] AC-01 変更前を計測し、ha-db の生成用依存・設定・プラグインと規約・Wiki の専用手順を撤去した。
- [x] AC-02 Mapper の Java と XML、検索サービス、Reader、設計書を更新した。
- [x] AC-03 契約テスト、Reader と専用 MySQL の回帰テストを実施した。
- [x] AC-04 ha-tools の解析除外を解除し、全 Java モジュールの品質検証とカバレッジ比較を行った。

## 統合後の参照先

| 処理 | Mapper と SQL ID | 呼び出し元 |
| --- | --- | --- |
| 通信ログ明細 | `ApiLogMapper.selectByRegDate` | DailyApiLogReader |
| 健康情報明細 | `HealthInfoMapper.selectByHealthInfoRegDate` | DailyHealthInfoReader、HealthInfoMigrateReader、MonthlyHealthInfoSummaryReader |
| 健康情報の日別件数 | `HealthInfoMapper.selectDailyHealthInfoCounts` | HealthInfoSearchServiceImpl.findMonthly |
| ユーザの日別件数 | `UserMapper.selectUserByRegDate` | UserSearchServiceImpl.findMonthly |

健康情報の日別集計は明細と従来の SQL ID が重なるため、集計側を改名した。明細は既存の BaseResultMap、集計は DailyCountResultMap を使う。変更前のテーブル別 XML 256 定義と移動した4件の SQL・列対応を照合した。維持した8つの custom Mapper の責務は [ha-db の README](../../../../ha-db/README.md#mybatis) に記載した。

## 品質検証

JDK 25、Maven 3.9.11 と Git Bash で `bash ha-tools/scripts/verification/java.sh --all` を実行した。初回は ha-common の StringUtilTest のクラスファイルにコンパイルエラーが埋め込まれていたため、ビルド出力を分離して再検証した。全7モジュールの JAR、テストと解析レポートを確認し、検証対象の968ファイルが作業ツリーと一致することを照合した。

| モジュール | JUnit 成功 | 変更前の行 | 変更後の行 | 下限 | 変更後の分岐 |
| --- | ---: | ---: | ---: | ---: | ---: |
| ha-common | 205 | 91.06% | 91.06% | 73% | 84.88% |
| ha-db | 53 | 18.18% | 17.41% | 16% | 39.46% |
| ha-business | 249 | 92.58% | 92.62% | 80% | 89.52% |
| ha-root | 144 | — | 97.27% | 89% | 83.33% |
| ha-api | 27 | — | 100.00% | 90% | 100.00% |
| ha-dashboard | 127 | — | 97.17% | 75% | 85.92% |
| ha-batch | 58 | 88.11% | 88.68% | 62% | 85.42% |

変更前は ha-batch とその依存先を計測した。横線の3モジュールは今回 Java の変更がなく、変更前の再計測は行っていない。[ha-db の計測内訳](../../../../ha-db/coverage.md) に専用テストとプラグインの削除による影響を記録した。

- 標準検証は863件、[結合テスト](../1275-phase2/plan.md)は MySQL 9.7.4 で Mapper 6件、業務層4件、アカウント回復7件、別途 OpenAPI 2件。合計882件が成功し、失敗・エラー・スキップは各0件。
- Checkstyle の改行不足61件を修正し、Example の条件リストを読み取り専用にして SpotBugs の内部状態公開48件を解消した。最終結果は Checkstyle 0件、SpotBugs 既知121件、新規0件。既知指摘一覧と下限の変更はない。
- 実行可能な4つの JAR に MyBatis 3.6.0、MyBatis-Spring と Starter 4.1.0、Flyway 12.11.0、MySQL Connector/J 26.10.0 が含まれる。生成ツールは JAR とテストのクラスパスから除去された。適用済みマイグレーションに差分はない。
- ha-docs のテスト12件がすべて成功し、Nuxt ビルドが完了した。
