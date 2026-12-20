# 設計と検証の方針

既存の DashboardAuthInfo は DB エンティティの継承を解消済み。認証完了後の属性をさらに絞り、Spring Security のセッション ID 変更と Servlet の無操作期限に加え、RecoveryVersionInterceptor で絶対期限を検証する。

回復処理の RECOVERY_VERSION を共用し、DashboardUserInfoMapper の更新 SQL で変更と同時に加算する。認証時の再照合にはメールも含める。旧世代の回復リンクも無効となる。本人の設定確定後はログイン画面に戻し、退会と回復を含めてセッションを破棄する。

DDL、外部 API、追加サービスや費用の変更はない。Dashboard と管理 API に共通 Mapper の更新を同時に反映し、切替時は再ログインを前提とする。切り戻す場合も両方を戻し、世代値は巻き戻さない。旧版では回復以外の変更に連動した失効が行われなくなる。

単体・MockMvc で境界と拒否動作、専用 MySQL で世代遷移、Playwright で設定後の再認証と回復を確認する。Java 全体の品質検証も実施する。
