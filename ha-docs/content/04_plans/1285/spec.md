# #1285 管理 API の JWT 認証

[Issue](https://github.com/kohei-okazaki/work-3g/issues/1285) と [ROOT-NFR-001 / 002](../../01_requirements/05_root/要件定義書.md) に従い、ha-root の受信 JWT の検証を Spring Security に移す。DB、公開範囲、画面の権限管理、発行済みトークンの失効方針は変更しない。

- AC-01 ログイン成功時は 200、本文なし、Authorization に Bearer JWT を返す。ログイン失敗時は 401 で発行しない。
- AC-02 従来の鍵と署名方式で発行した管理者 ID、発行時刻、期限を持つ JWT で保護 API を利用できる。有効期間は 8 時間。
- AC-03 保護 API は未指定、不正署名、期限切れ、必須クレーム不備、権限不足を 403 で拒否する。トークンから業務権限を追加しない。
- AC-04 ログイン、登録、ヘルスチェックの公開、CORS、ステートレス動作、鍵の遅延取得を維持する。秘密値は記録しない。
