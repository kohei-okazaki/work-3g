# Issue #1280 入力検証の標準化

[Issue #1280](https://github.com/kohei-okazaki/work-3g/issues/1280) の調査 No.14〜16 を対象に、共通の入力検証を Jakarta Validation に移行する。対象は `ha-common` と、入力モデルや検証結果を利用する `ha-business`、`ha-api`、`ha-dashboard`、`ha-batch`、`ha-root`。

| 受入条件 | 確認内容 |
| --- | --- |
| AC-01 | Spring Boot が構成する Jakarta Validator が標準制約と独自制約を評価する。文字列の必須入力では null・空文字・空白のみを、コレクションでは null・空を拒否する。 |
| AC-02 | 健康管理 API、CSV 取込、バッチで、既存のエラーコード・メッセージ・フィールド名・値の表現と先頭エラーの優先順を維持する。 |
| AC-03 | 恒久的な `@ValidateIgnore` と呼び出し時の項目名指定を検証前に適用する。健康情報登録バッチは API キーを後続処理で設定できる。 |
| AC-04 | 画面と管理者 API の文字数、UTF-8 バイト数、日付、数値、入力形式の検証結果を維持する。 |
| AC-05 | 旧必須制約と未使用になった数値制約を削除し、関連テスト、Checkstyle、SpotBugs、設計書を確認する。 |
