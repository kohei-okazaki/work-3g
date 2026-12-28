# 検証記録

- [x] AC-01 利用箇所と親 POM、ログおよび公開設定の調査
- [x] AC-01・02 共通処理と単体テストの移行
- [x] AC-03 自動構成と HTTP 公開範囲の検証
- [x] AC-04 Java 全体の品質検証と結合テスト
- [x] 計測仕様と運用上の注意点を[詳細設計](../../03_design/00_共通仕様/JVMヒープ監視.md)に反映

[RequestInterceptorBoundaryTest](../../../../ha-common/src/test/java/jp/co/ha/common/web/interceptor/RequestInterceptorBoundaryTest.java) ではゲージ登録前にインターセプターを構築し、初回ログでの解決と終了時の値の再取得を確認した。未登録・負値・非有限値・ゼロ・非ヒープ・INFO 無効時・静的リソース・メソッド以外のハンドラーを含め、インターセプターの行と分岐をすべて通過した。

[API 起動テスト](../../../../ha-api/src/test/java/jp/co/ha/api/ApplicationStartupTest.java) で API キー不足時の 400 応答と開始・終了の数値ログを確認した。[Actuator テスト](../../../../ha-api/src/test/java/jp/co/ha/api/healthcheck/ActuatorHealthTest.java) で JVM と CPU のゲージ、GC バインダー、DB 障害時の health と liveness の応答を検証した。metrics は健康管理 API と Dashboard で 404、管理 API で未認証時 403、認証後 404 を確認した。

2026-12-14 に JDK 25.0.2、Spring Boot 4.2.0、Micrometer 1.18.0 で実行した。

| 検証 | 結果 |
| --- | --- |
| `bash ha-tools/scripts/verification/java.sh --all` | 7 モジュールで 867 件成功、失敗・スキップなし。全 JaCoCo 下限を満たし、Checkstyle 0 件、SpotBugs は既知 121 件のみ。 |
| [結合テスト手順](../1275-phase2/plan.md) | 専用 MySQL 17 件、OpenAPI 2 件が成功。失敗・スキップなし。 |

AWS はリポジトリの ECS 定義と公式仕様を照合した。実環境への反映や外部のログ検索・アラームの確認、負荷試験は実施していない。
