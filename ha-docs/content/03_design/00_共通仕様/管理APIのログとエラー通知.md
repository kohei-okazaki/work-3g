# 管理APIのログとエラー通知

[ROOT-NFR-004](../../01_requirements/05_root/要件定義書.md) · [管理API](../../02_basic-design/05_root/管理API.md) · [OpenAPI](../05_rootapi/openapi.yaml)

## 1. 処理ログ

[RootApiAspect](../../../../ha-root-api/src/main/java/jp/co/ha/root/config/RootApiAspect.java) は `contents.*.controller.*Controller` の実行前に `BaseApiRequest` 型の引数を、正常終了時に戻り値自体が `BaseApiResponse` 型の場合にその値を INFO で記録する。`ResponseEntity` の本体を取り出す処理はない。例外はそのまま呼び出し元へ伝える。管理者登録・編集時のパスワードはマスク対象とする。ログインはフィルターで処理する。セッション確認の引数と応答はこのログの対象型に含めず、Cookie、CSRF トークン、パスワードを記録しない。

[Logback 設定](../../../../ha-root-api/src/main/resources/logback-spring.xml) では `jp.co.ha` の出力下限を local で DEBUG、dev で INFO とする。コンソールと UTF-8 のファイルに出力する。

| 項目 | 設定 |
| --- | --- |
| 出力先 | `/var/app/log/root-api-<level>.log`。debug、info、warn、error の各ファイルに一致するレベルだけを記録 |
| ローテーション | 日次で月別ディレクトリに `root-api-<level>-yyyy-MM-dd.log.zip` を作成。各ファイルの `maxHistory` は 180 |

## 2. 例外と通知

[BaseRootApiController](../../../../ha-root-api/src/main/java/jp/co/ha/root/base/BaseRootApiController.java) の例外ハンドラーは [SlackApiComponent](../../../../ha-business/src/main/java/jp/co/ha/business/api/slack/SlackApiComponent.java) の `sendError(ContentType.ROOT, e)` を呼び出し、スタックトレースのファイル送信を試みる。例外種別に応じてログを記録し、共通の失敗応答では `result` に文字列の `"1"`、`errors[].message` にメッセージを設定する。

| 例外ハンドラーが受けた異常 | HTTP | 応答内容 |
| --- | --- | --- |
| 日付解析、パラメーターの型・必須・検証違反、NoHandlerFoundException | 400 | 形式、必須項目、検証結果、URL の誤り |
| 本文の変換失敗 | 400 / 500 | 日付または対象数値型の形式違反と判別できれば 400、その他は 500 |
| BaseException | 500 | WARN を記録し `application error.` を返す |
| その他の予期しない例外 | 500 | ERROR を記録し `unexpected error.` を返す |

認証フィルターでの拒否や各操作が直接返すエラーはこの例外処理の対象外。メソッドの認可で拒否した場合は専用ハンドラーが本文なしの 403 を返し、Slack には通知しない。個別の HTTP 応答は各 API の契約に従う。

## 3. 確認方法

[RootApiAspectTest](../../../../ha-root-api/src/test/java/jp/co/ha/root/config/RootApiAspectTest.java) でマスク、戻り値、例外伝達を確認する。[BaseRootApiControllerTest](../../../../ha-root-api/src/test/java/jp/co/ha/root/base/BaseRootApiControllerTest.java) でステータス、エラー内容、通知呼び出しを検証する。実環境のログ保持期間と Slack への到達は別途確認が必要。
