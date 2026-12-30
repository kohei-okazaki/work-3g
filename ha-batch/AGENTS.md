# バッチ

- バッチ・JobSet・バッチ起動シェルの追加、変更、削除時は [バッチ開発規約](../.agents/guidelines/batch.md) を参照する。
- [対象ジョブ](README.md#バッチ一覧) の Step と同じ名前のテストを優先する。Reader の取得条件や Writer の外部送信を変更する場合は再開時の振る舞いも確認する。
- 健康情報の送信では [HealthInfoFileRegistWriterTest](src/test/java/jp/co/ha/batch/healthInfoFileRegist/HealthInfoFileRegistWriterTest.java) でリクエストの採番、利用者の照合、ログ、通知を確認する。
