package jp.co.ha.db.dto;

import java.time.LocalDateTime;

/**
 * URL や本文を含まない API エラーの取得結果。
 *
 * @param apiName
 *     API 名
 * @param httpMethod
 *     HTTP メソッド
 * @param httpStatus
 *     エラーのステータスコード
 * @param requestDate
 *     要求送信日時
 * @version 1.0.0
 */
public record RecentApiError(String apiName, String httpMethod, Integer httpStatus, LocalDateTime requestDate) {
}
