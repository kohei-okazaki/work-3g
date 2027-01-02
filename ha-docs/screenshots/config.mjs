// 画面単位の定義。URL は画面遷移後のパス。可変部分は {id} 等で指定する。
export const devices = {
  pc: { viewport: { width: 1440, height: 900 }, hasTouch: false },
  sp: { viewport: { width: 390, height: 844 }, hasTouch: true },
};
export const folders = { dashboard: "01_dashboard", rootfront: "07_rootfront" };
// SP 表示領域で観測した入力欄の縁の描画差（最大4ピクセル）を許容し、差分自体は記録する。
export const threshold = 0.000015; // 差分ピクセルの割合（0〜1）
export const channelTolerance = 1; // Chromium の角丸などで生じる各色の丸め誤差（0〜255）

function screen(featureId, outputName, screenName, path, scenario, authentication, readySelector, options = {}) {
  return {
    featureId, screenId: featureId + "/" + outputName, screenName, path,
    authentication, devices: ["pc", "sp"], outputName, scenario, readySelector,
    enabled: true, ...options,
  };
}

export const dashboard = [
  // 1.0
  screen("1.0", "login", "ログイン画面", "/login", "signup", false, "#loginForm"),
  screen("1.0", "help", "ログインのヘルプ", "/login", "signup", false, "#login-help[open]", { overlay: true }),
  screen("1.0", "login-error", "ログイン失敗時の表示", "/login?error=true", "signup", false, "[role=alert]"),
  screen("1.0", "top-empty", "TOP画面（初回ログイン）", "/top", "overview", true, "h1"),
  screen("1.0", "top", "TOP画面（記録あり）", "/top", "overview", true, "#chart"),
  screen("1.0", "menu", "機能メニュー", "/top", "overview", true, "#menu[open]", { overlay: true }),
  screen("1.0", "bmi", "BMIの説明", "/top", "overview", true, "#bmi[open]", { overlay: true }),
  screen("1.0", "standard-weight", "標準体重の説明", "/top", "overview", true, "#standardWeight[open]", { overlay: true }),
  screen("1.0", "base-metabolism", "基礎代謝量の説明", "/top", "overview", true, "#baseMetabolism[open]", { overlay: true }),
  screen("1.0", "dark", "TOP画面（ダークモード）", "/top", "overview", true, "#chart"),
  // 1.1
  screen("1.1", "input", "健康情報入力画面", "/healthinfo/input", "health", true, "#height"),
  screen("1.1", "input-error", "身長の入力エラー", "/healthinfo/confirm", "health", true, "text=身長が不正な値です"),
  screen("1.1", "composition-error", "筋肉量の相関エラー", "/healthinfo/confirm", "health", true, "#muscleMass-error"),
  screen("1.1", "confirm", "健康情報入力確認画面", "/healthinfo/confirm", "health", true, "main table"),
  screen("1.1", "complete", "健康情報入力完了画面", "/healthinfo/complete", "health", true, "h1:has-text(\"完了\")"),
  // 1.2
  screen("1.2", "index", "健康情報照会画面", "/healthinforeference/index", "batch", true, "#fromHealthInfoRegDate"),
  screen("1.2", "result", "健康情報の検索結果", "/healthinforeference/refer", "batch", true, "main a:has-text(\"詳細\")"),
  screen("1.2", "detail", "健康情報詳細画面", "/healthinforeference/detail?seqHealthInfoId={id}", "batch", true, "main table"),
  screen("1.2", "search-empty", "健康情報の検索結果（0件）", "/healthinforeference/refer", "batch", true, "text=健康情報の登録がありません"),
  screen("1.2", "detail-empty", "対象のない健康情報詳細画面", "/healthinforeference/detail?seqHealthInfoId={id}", "batch", true, "main [role=alert]"),
  // 1.3
  screen("1.3", "input", "健康情報一括登録画面", "/healthinfofile/input", "batch", true, "input[type=file]"),
  screen("1.3", "confirm", "健康情報一括登録確認画面", "/healthinfofile/confirm", "batch", true, "text=登録件数"),
  screen("1.3", "complete", "健康情報一括登録完了画面", "/healthinfofile/complete", "batch", true, "h1:has-text(\"完了\")"),
  // 1.4
  screen("1.4", "input", "一般利用者登録画面", "/accountregist/input", "signup", false, "#mailAddress"),
  screen("1.4", "confirm", "一般利用者登録確認画面", "/accountregist/confirm", "signup", false, "text=確認コード"),
  screen("1.4", "complete", "一般利用者登録完了画面", "/accountregist/complete", "signup", false, "h1:has-text(\"完了\")"),
  // 1.4.1
  screen("1.4.1", "input", "一般利用者設定変更画面", "/accountsetting/input", "settings", true, "#goalWeight"),
  screen("1.4.1", "confirm", "設定変更の確認", "/accountsetting/confirm", "settings", true, "h1:has-text(\"設定変更確認\")"),
  screen("1.4.1", "complete", "設定変更完了後のログイン画面", "/login?updated=true", "settings", false, "#loginForm"),
  screen("1.4.1", "withdraw-confirm", "退会の確認", "/accountsetting/confirm", "withdraw", true, "text=利用者登録の削除が選択されています"),
  // 1.4.2
  screen("1.4.2", "index", "健康情報APIキー管理画面", "/accountsetting/api-key", "key", true, "#currentPassword"),
  screen("1.4.2", "revoked", "失効処理の完了", "/accountsetting/api-key", "key", true, "text=APIキーを失効させました"),
  // 1.5
  screen("1.5", "input", "カロリー計算画面", "/caloriecalc/index", "calorie", true, "#calorieCalcForm"),
  screen("1.5", "activity", "生活活動代謝の説明", "/caloriecalc/index", "calorie", true, "#lifeWorkMetabolismModal[open]", { overlay: true }),
  screen("1.5", "result", "カロリー計算結果", "/caloriecalc/index", "calorie", true, "h2:has-text(\"計算結果\")"),
  screen("1.5", "method", "カロリー計算方法の説明", "/caloriecalc/index", "calorie", true, "#calorieCalcMethodModal[open]", { overlay: true }),
  // 1.6
  screen("1.6", "list", "お知らせ一覧画面", "/news/list", "news", true, "article button"),
  screen("1.6", "detail", "お知らせ本文の展開", "/news/list", "news", true, "text=詳細本文"),
  // 1.7
  screen("1.7", "request", "パスワード再設定の申請画面", "/accountrecovery/index", "recovery", false, "#mailAddress"),
  screen("1.7", "accepted", "再設定の受付結果", "/accountrecovery/sendMail", "recovery", false, "h1:has-text(\"受付\")"),
  screen("1.7", "edit", "新しいパスワードの入力画面", "/accountrecovery/edit/{seq_user_id}", "recovery", false, "#password"),
  screen("1.7", "confirm", "パスワード再設定内容の確認画面", "/accountrecovery/confirm/{seq_user_id}", "recovery", false, "h1:has-text(\"確認\")"),
  screen("1.7", "complete", "再設定完了後のログイン画面", "/login", "recovery", false, "#loginForm"),
  // 1.8
  screen("1.8", "input", "肺活量計算画面", "/breathingcapacity/index", "lung", true, "#breathingCapacityForm"),
  screen("1.8", "result", "肺活量計算結果", "/breathingcapacity/index", "lung", true, "h2:has-text(\"計算結果\")"),
  // 1.9
  screen("1.9", "input", "問い合わせ入力画面", "/inquiry/input", "inquiry", true, "#title"),
  screen("1.9", "confirm", "問い合わせ確認画面", "/inquiry/confirm", "inquiry", true, "h1:has-text(\"問い合わせ確認\")"),
  screen("1.9", "complete", "問い合わせ完了画面", "/inquiry/complete", "inquiry", true, "h1:has-text(\"問い合わせ完了\")"),
  // 1.10
  screen("1.10", "empty", "運動履歴画面（記録なし）", "/workouts", "workout", true, "h1:has-text(\"運動履歴\")"),
  screen("1.10", "input", "運動登録画面", "/workouts/input", "workout", true, "[data-entry]"),
  screen("1.10", "add-exercise", "自分の種目の追加", "/workouts/input", "workout", true, "main details[open]"),
  screen("1.10", "training", "トレーニング登録画面", "/workouts/training", "workout", true, "[data-entry]"),
  screen("1.10", "detail", "運動詳細画面", "/workouts/{id}", "workout", true, "text=記録を編集"),
  screen("1.10", "history", "運動履歴画面（記録あり）", "/workouts", "workout", true, "text=詳細を見る"),
  screen("1.10", "edit", "運動記録の編集画面", "/workouts/input?editId={id}", "workout", true, "[data-entry]"),
  screen("1.10", "delete-confirm", "運動記録の削除確認", "/workouts/{id}", "workout", true, "main details[open]"),
  screen("1.10", "analysis", "運動分析画面", "/workouts/analysis", "workout", true, "main canvas"),
  screen("1.10", "invalid", "運動履歴の検索条件エラー", "/workouts?page=invalid", "workout", true, "text=検索条件を確認してください"),
  // 1.11
  screen("1.11", "error", "ログイン中の共通エラー画面", "/healthinforeference/detail", "errors", true, "h1:has-text(\"エラーが発生しました\")"),
  screen("1.11", "recovery-denied", "再設定の認可エラー画面", "/accountrecovery/edit/{seq_user_id}", "recovery", false, "text=パスワード再設定を申し込む"),
  // 1.13.1
  screen("1.13.1", "search", "食品検索画面", "/foods", "food", true, "h1:has-text(\"食品検索\")"),
  screen("1.13.1", "result", "食品の検索結果", "/foods", "food", true, "a:has-text(\"試験ごはん\")"),
  screen("1.13.1", "empty", "食品の検索結果（0件）", "/foods", "food", true, "text=該当する食品はありません"),
  screen("1.13.1", "choose", "食事に加える食品の選択", "/foods", "meal", true, "text=食事の入力に戻る"),
  // 1.13.2
  screen("1.13.2", "detail", "食品詳細画面", "/foods/{food_no}", "food", true, "main table"),
  screen("1.13.2", "converted", "可食部の重量による換算結果", "/foods/{food_no}", "food", true, "main table"),
  screen("1.13.2", "add", "食事への食品追加", "/foods/{food_no}", "meal", true, "text=食事に追加"),
  // 1.13.3
  screen("1.13.3", "input", "食事登録画面", "/meals/input", "meal", true, "text=食品を検索して追加"),
  screen("1.13.3", "items", "食品を追加した食事の下書き", "/meals/edit/pick", "meal", true, "text=試験うどん"),
  screen("1.13.3", "weight-error", "並べ替え後の重量の入力エラー", "/meals/edit/down", "meal", true, "#weight1-error"),
  screen("1.13.3", "confirm", "食事内容の確認画面", "/meals/edit/confirm", "meal", true, "text=食事を保存"),
  screen("1.13.3", "edit", "食事編集画面", "/meals/input?edit={id}", "meal", true, "text=食品を検索して追加"),
  // 1.13.4
  screen("1.13.4", "empty", "食事履歴画面（記録なし）", "/meals", "meal", true, "text=この期間の食事はありません"),
  screen("1.13.4", "history", "食事の保存後の履歴画面", "/meals", "meal", true, "main article"),
  screen("1.13.4", "detail", "食事の明細とメモ", "/meals", "meal", true, "main article details[open]"),
  screen("1.13.4", "delete-confirm", "食事の削除確認", "/meals", "meal", true, "main article details[open]"),
  // 1.13.5
  screen("1.13.5", "empty", "栄養管理画面（目標・食事なし）", "/nutrition", "nutrition", true, "text=食事未登録"),
  screen("1.13.5", "day", "栄養管理の日別集計", "/nutrition", "nutrition", true, "#energy"),
  screen("1.13.5", "week", "栄養管理の週別集計", "/nutrition", "nutrition", true, "main canvas"),
  screen("1.13.5", "month", "栄養管理の月別集計", "/nutrition", "nutrition", true, "main canvas"),
  // 1.13.6
  screen("1.13.6", "input", "栄養摂取目標の設定画面", "/nutrition/goals", "nutrition", true, "#energyKcal"),
  screen("1.13.6", "input-error", "栄養摂取目標の入力エラー", "/nutrition/goals", "nutrition", true, "[aria-invalid=true]"),
  screen("1.13.6", "clear-confirm", "目標の全解除の確認", "/nutrition/goals", "nutrition", true, "text=今日からすべての目標を解除する"),
  // 1.14
  screen("1.14.1", "analysis", "AI健康分析", "/ai-health", "aiHealth", true, "#ai-result"),
  screen("1.14.2", "history", "AI分析履歴", "/ai-health/history", "aiHealth", true, "#ai-history article"),
  screen("1.14.3", "detail", "分析結果の詳細", "/ai-health/history/{id}", "aiHealth", true, "#ai-facts"),
  screen("1.14.4", "consent", "AI利用前の説明と同意", "/ai-health/settings", "aiHealth", true, "input[name=agreed]"),
  screen("1.14.4", "settings", "AI利用中の設定", "/ai-health/settings", "aiHealth", true, "#ai-schedule button"),
];

export const rootfront = [
  // 7.0
  screen("7.0", "calendar", "日付の入力支援", "/user/edit/{seq_login_id}", "settings", true, ".v-date-picker", { overlay: true }),
  screen("7.0", "dark", "ダークモードの運用概要", "/", "home", true, ".monthly-graph"),
  screen("7.0", "no-access", "一覧の照会権限がない場合", "/healthinfo", "denied", true, "text=この一覧を表示するには照会権限が必要です"),
  screen("7.0", "discard", "未保存の変更の破棄確認", "/note", "note", true, "text=変更の破棄", { overlay: true }),
  // 7.1
  screen("7.1", "login", "管理者ログイン画面", "/login", "entry", false, "input[type=password]"),
  screen("7.1", "navigation", "メインメニューの切り替え", "/", "home", true, "#sidebar", { overlay: "sp" }),
  screen("7.1", "account-menu", "管理者メニュー", "/", "home", true, "text=ログアウト", { overlay: true }),
  // 7.2
  screen("7.2", "entry", "管理者登録画面", "/user/entry", "entry", false, "input[type=password]"),
  screen("7.2", "entry-confirm", "管理者登録の確認", "/user/entry", "entry", false, ".v-dialog .v-card", { overlay: true }),
  screen("7.2", "entry-complete", "管理者登録完了画面", "/user/entry", "entry", false, "text=ログインID = 42"),
  screen("7.2", "edit", "管理者設定画面", "/user/edit/{seq_login_id}", "settings", true, "text=パスワード変更"),
  screen("7.2", "roles", "管理者権限がある場合の設定画面", "/user/edit/{seq_login_id}", "admin", true, "text=パスワード変更"),
  screen("7.2", "edit-confirm", "管理者設定の更新確認", "/user/edit/{seq_login_id}", "settings", true, "text=管理者設定を更新しますか", { overlay: true }),
  screen("7.2", "edit-complete", "管理者設定の更新完了", "/user/edit/{seq_login_id}", "admin", true, "text=更新完了"),
  // 7.3
  screen("7.3", "top", "運用概要画面", "/", "home", true, ".monthly-graph"),
  screen("7.3", "daily", "日別データの展開", "/", "home", true, ".monthly-graph details[open]"),
  screen("7.3", "no-access", "照会権限がない場合の運用概要", "/", "denied", true, "text=照会権限がありません"),
  // 7.4
  screen("7.4", "list", "一般利用者一覧画面", "/account", "account", true, "tbody tr"),
  screen("7.4", "filter", "一般利用者の絞り込み結果", "/account", "account", true, '[role=status] strong:text-is("1")'),
  screen("7.4", "detail", "一般利用者の詳細", "/account", "account", true, ".detail-drawer", { overlay: true }),
  screen("7.4", "edit", "一般利用者の編集", "/account", "account", true, ".list-editor", { overlay: true }),
  // 7.5
  screen("7.5", "list", "健康情報一覧画面", "/healthinfo", "healthinfo", true, "tbody tr"),
  screen("7.5", "detail", "健康情報の詳細", "/healthinfo", "healthinfo", true, ".detail-drawer", { overlay: true }),
  screen("7.5", "edit", "健康情報の編集", "/healthinfo", "healthinfo", true, ".list-editor", { overlay: true }),
  screen("7.5", "read-only", "照会権限のみの健康情報一覧", "/healthinfo", "reader", true, "tbody tr"),
  // 7.6
  screen("7.6", "list", "お知らせ一覧画面", "/news", "news", true, "tbody tr"),
  screen("7.6", "detail", "お知らせの詳細", "/news", "news", true, ".detail-drawer", { overlay: true }),
  screen("7.6", "create", "お知らせの新規登録", "/news", "news", true, ".list-editor", { overlay: true }),
  screen("7.6", "edit", "お知らせの編集", "/news", "news", true, ".list-editor", { overlay: true }),
  screen("7.6", "delete-confirm", "お知らせの削除確認", "/news", "news", true, "text=削除しますか", { overlay: true }),
  // 7.7
  screen("7.7", "list", "メモ一覧画面", "/note", "note", true, "tbody tr"),
  screen("7.7", "detail", "メモの詳細", "/note", "note", true, ".detail-drawer", { overlay: true }),
  screen("7.7", "create", "メモの新規登録", "/note", "note", true, ".list-editor", { overlay: true }),
  screen("7.7", "edit", "メモの編集", "/note", "note", true, ".list-editor", { overlay: true }),
  screen("7.7", "delete-confirm", "メモの削除確認", "/note", "note", true, "text=削除しますか", { overlay: true }),
  // 7.8
  screen("7.8", "list", "問い合わせ一覧画面", "/inquiry", "inquiry", true, "tbody tr"),
  screen("7.8", "detail", "問い合わせ内容の詳細", "/inquiry", "inquiry", true, ".detail-drawer", { overlay: true }),
  screen("7.8", "status", "対応ステータスの選択", "/inquiry", "inquiry", true, "[role=listbox]", { overlay: true }),
  screen("7.8", "search-empty", "問い合わせの絞り込み結果（0件）", "/inquiry", "inquiry", true, "text=検索条件に一致するデータはありません"),
  // 7.9
  screen("7.9", "list", "API通信ログ一覧画面", "/apidata", "apidata", true, "tbody tr"),
  screen("7.9", "detail", "API通信ログの詳細", "/apidata", "apidata", true, ".detail-drawer", { overlay: true }),
  screen("7.9", "timeline", "同一トランザクションのタイムライン", "/apidata", "apidata", true, ".detail-drawer", { overlay: true }),
  // 7.10
  screen("7.10", "list", "バッチ実行ログ一覧画面", "/job", "job", true, "tbody tr"),
  screen("7.10", "detail", "バッチ実行ログの詳細", "/job", "job", true, ".detail-drawer", { overlay: true }),
];

export const screens = Object.entries({ dashboard, rootfront })
  .flatMap(([module, entries]) => entries.map(entry => ({ ...entry, module })));
