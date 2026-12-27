package jp.co.ha.business.api.healthinfoapp.response;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 取込履歴や内部の管理情報を除いた食品の出典。
 *
 * @param versionId
 *     参照版ID
 * @param edition
 *     成分表の版
 * @param updatedOn
 *     更新日
 * @param correctionDate
 *     訂正日。未訂正の場合はnull
 * @param correctionNo
 *     訂正番号
 * @param citation
 *     出典の表記
 * @param url
 *     公開元のURL
 * @param calculated
 *     成分値を換算した場合だけtrueを出力する
 * @version 1.0.0
 */
public record FoodSource(Long versionId, String edition, LocalDate updatedOn, LocalDate correctionDate,
        int correctionNo, String citation, String url,
        @JsonInclude(JsonInclude.Include.NON_DEFAULT) boolean calculated) {
}
