# 一般ユーザ管理テーブルの移行と切り戻し

## 実装と検証

[V1.0.6](../../../../ha-db/src/main/resources/db/migration/V1.0.6__rename_user_to_dashboard_user_info.sql) の `RENAME TABLE` で `USER` を `DASHBOARD_USER_INFO` に変更する。過去の DDL は維持する。MyBatis の namespace、型、ソート列の指定と Batch の `queryId` を合わせ、SQL ID、ロック、更新条件、トランザクション境界は維持する。専用 MySQL で新規構築と既存行の移行を検証し、[全 Java モジュールの検証](../../../verification.md)を行う。

## リリース手順

旧版と新版は同じ DB で同時に動作できない。停止時間を確保し、以下を実施する。実環境の操作には事前承認が必要。

1. Dashboard、健康情報 API、管理 API、Batch の新旧イメージと設定を記録する。DB が V1.0.5 まで適用済みで、新名の表が未作成であることを確認する。リポジトリの権限例は `work3g.*` 単位。実際の移行用アカウントには旧表の ALTER・DROP と新表の CREATE・INSERT が必要。表単位の権限は引き継がれないため、個別付与があれば新名への付与と旧名の権限整理を準備する。[MySQL の改名仕様](https://dev.mysql.com/doc/refman/9.7/en/rename-table.html)
2. 定期起動と自動配布を止め、実行中のジョブを完了させる。外部からの受付を閉じ、Dashboard のメール送信処理も含め、旧版の全タスクの停止を確認する。通常の [ECS ローリング更新](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/deployment-type-ecs.html) ではサービス間の切替順序を保証できない。旧タスクが自動で再起動しない状態を維持する。
3. 書き込み停止後に DB 全体を Flyway 履歴とともにバックアップし、復元可能なことを確認する。利用者件数、次の採番値、関連表との結合件数を控える。定義上、利用者への物理外部キーはなく、健康目標などは `SEQ_USER_ID` で紐づく。環境固有の外部キー、ビューやトリガーも事前に確認する。
4. [dev の設定](../../../../ha-infra/terraform/01_applications/modules/locals.tf)では新版 Dashboard だけを先に 1 タスク起動し、起動時 Flyway で移行する。[ローカル Compose](../../../../ha-build/docker/docker-compose.yml) では Java 4 サービスすべてで Flyway が有効なため、同様に起動順を制御する。V1.0.6 の成功履歴、validate、新旧表の有無、権限、件数、採番値、関連行を確認する。
5. 新版の健康情報 API、管理 API を起動し、Dashboard の台数と Batch の起動定義を新版に揃える。認証情報は [DashboardAuthInfo](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/security/DashboardAuthInfo.java) に必要項目のみ転記し、業務キャッシュは BMI 区分・権限マスタを扱う。再起動後は再ログインを案内する。環境独自に旧 Entity を直列化したセッションやキャッシュがあれば、旧データを復元せず保存先を世代で分ける。
6. 外部受付の再開前に起動・ログイン・一覧・照会を確認する。管理されたテスト用アカウントで登録、変更、健康情報、回復、管理者検索、日次抽出を確認し、エラーがなければ受付と定期起動を再開する。

## 切り戻し

- 移行前に中止した場合は、旧表と V1.0.5 の履歴が一致することを確認して旧版を再開する。
- 移行中または移行後は再び受付と全ジョブ、全アプリを止める。DDL と履歴の片方だけを戻さず、手動の逆改名、履歴編集、Flyway clean・repair は行わない。バックアップ以降の書き込みがあれば現状を保全し、差分の保全・再反映方法を決定するまで切替を保留する。必要に応じて新版の修正版で復旧する。
- 移行直前のバックアップから DB と履歴を一緒に別環境へ復元する。[RDS のスナップショット復元](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_RestoreFromSnapshot.html) は新しいインスタンスになる。V1.0.5、旧表、権限、件数、採番、関連行と差分反映を確認する。全接続先と Batch の起動定義を旧版用に揃え、旧版の API、Dashboard の順で起動し、疎通と認証を確認後に受付と定期起動を戻す。
