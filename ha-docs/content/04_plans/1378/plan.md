# 栄養管理画面の実装計画

1. [既存の画面設計](../../03_design/機能一覧.md#食品と栄養管理の画面)に沿って Dashboard の food 配下から [NutritionService](../../../../ha-business/src/main/java/jp/co/ha/business/food/service/NutritionService.java) を呼ぶ。利用者 ID は認証情報から取得する。
2. 共通レイアウト、画面メニュー、パンくず、既存の Chart.js 入口を利用する。日別の値を表とグラフで共有する。目標は POST で送信し、失敗時の再入力には新しい多重送信防止トークンを発行する。
3. [6画面の遷移](../../02_basic-design/07_common/食品と栄養管理.md#6画面の遷移)に期間と起点日を引き継ぐ。復帰先はサーバーで組み立て、通常の食事履歴からの手順を維持する。目標や摂取量は URL に入れない。
4. 架空データで単体試験、専用 MySQL と MockMvc、Playwright、Java 標準検証を実行し、設計書と追跡表を照合する。適用済みの V1.0.14 を前提とし、画面の切り戻しにデータ移行は不要。
