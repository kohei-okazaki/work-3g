# 一般利用者 ID の検証記録

[受入条件](spec.md) ・ [対象と手順](plan.md)

- [x] AC-01　一般利用者の主キーに関係する Java、Mapper、XML、画面・メール、Python と設計を規約に合わせた。
- [x] AC-02　Java 全体 1,284 件、専用 MySQL 45 件、Dashboard のブラウザ試験 180 件、Track 33 件と DynamoDB Local 4 件が成功。Checkstyle と SpotBugs に新規指摘なし。
- [x] AC-03　管理者・食事・運動の主キー、過去の移行 SQL と Batch の queryId を維持した。従来の短い名前は、不正な入力を拒否する試験の中だけに残した。

## 確認範囲

Java 25 の7モジュールと MySQL 9.7.4 の専用環境で照合した。ブラウザは Chromium、Firefox、WebKit の3種類で各3画面幅。Track は Python 3.14 で行カバレッジ 91 %。実環境のセッションを使った移行試験とデプロイは行っていない。切替時のログイン、下書き、回復手続きは[対象と手順](plan.md)を参照。

| 検証 | ローカルの結果 |
| --- | --- |
| Java 全体、ArchUnit、静的解析 | `target/q1410/target/verification/java.AIQcq9` |
| 管理 API のパス変数を揃えた後の追加検証 | `target/h1410/target/verification/java.DoluZ3`（管理 API 184件と依存3モジュールを含む869件。集計機能の試験も含む） |
| MySQL 結合試験 | `target/i1410/target/verification/integration.Xez2iw` |
| Dashboard の画面 | `target/p1410/ha-dashboard/target/playwright.xml` |
| Track のテストとカバレッジ | `target/verification/ha_track-tests.qDReHJ`、`target/verification/ha_track-coverage.LeR1MM` |
