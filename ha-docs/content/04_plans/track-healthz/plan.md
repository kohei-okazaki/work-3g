# 実装・検証方針

1. 管理側の3件は既存の画面と API の実装を読み、対応する Vitest と JUnit を実行する。画面操作のための API は追加しない。
2. Track では CommonMiddleware が URL 解決前に Host を検査する。Django のテストクライアントで未実装時の失敗を確認し、SecurityMiddleware の直後で /healthz だけを処理する。固定応答には要求内容や環境情報を含めず、外部サービスに接続しない。
3. Track の標準検証、OpenAPI の構文と既存の POST 契約、追跡表のリンクと集計を確認する。既存の Cloud Map 経路、許可ホスト、データに変更はない。撤回時はミドルウェアの登録と本体を戻す。
