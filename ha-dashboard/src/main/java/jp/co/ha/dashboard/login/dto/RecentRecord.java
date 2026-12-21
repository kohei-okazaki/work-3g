package jp.co.ha.dashboard.login.dto;

import java.time.LocalDateTime;

/**
 * TOP画面に表示する1件分の体重と前回比。
 *
 * @param date
 *     登録日時
 * @param weight
 *     有効な桁を残した体重
 * @param change
 *     符号付き体重差。初回はnull
 * @param status
 *     増減区分。初回はnull
 * @version 1.0.0
 */
public record RecentRecord(LocalDateTime date, String weight, String change, String status) {
}
