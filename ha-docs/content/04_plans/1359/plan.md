# Dashboard E2E の実行構成

1. 管理画面と同じ Playwright Test を Dashboard の開発依存に固定する。TypeScript、ESLint、Docker の資材ビルドに設定とシナリオを含める。配布 JAR にテストやブラウザーは含めない。
2. 既存の DashboardMySqlTest と Flyway を再利用する。JUnit で loopback のランダムポートを確保し、Playwright を子プロセスで実行する。各ケースで新規アカウントを作り、登録 API の通信を業務サービスに接続する。外部計算と AWS はテスト用の応答に置き換える。
3. [シナリオ](../../../../ha-dashboard/e2e/dashboard.spec.ts) をブラウザーと画面幅の全組み合わせで実行する。画面表示、保存後の再照会、ファイルの受信を検証する。
4. Java CI の既存ゲート後に専用テストを実行し、JUnit XML と終了コードを確認する。[実行・調査手順](../../../../ha-dashboard/README.md#ブラウザー回帰テスト) と [結果](tasks.md) を参照する。
