# 一般利用者 ID の命名

[#1410](https://github.com/kohei-okazaki/work-3g/issues/1410) の基準は `DASHBOARD_USER_INFO.SEQ_USER_ID`。認証本人、登録先、所有者、回復対象を同じキーで追えるようにする。

- AC-01　Java、MyBatis の引数と XML、表示・メールの変数、テストが [命名規約](../../../../.agents/guidelines/glossary.md) と一致する。
- AC-02　Python と API の名前は `seq_user_id`。外部のパスとデータ、SQL の抽出条件、更新対象、ログイン・回復時の本人照合が変わらない。
- AC-03　管理者、食事、運動など別の主キーは変更しない。旧名を不正な入力として拒否する試験を維持する。
