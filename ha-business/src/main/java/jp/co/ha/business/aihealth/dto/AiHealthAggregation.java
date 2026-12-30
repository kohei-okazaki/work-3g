package jp.co.ha.business.aihealth.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * 実行管理向けの集計結果。送信時には入力だけを取り出す。
 *
 * @param input
 *     個人識別情報や実日付を含まない統計
 * @param inputDigest
 *     元記録と集計定義の照合用。送信・ログ出力禁止
 * @version 1.0.0
 */
public record AiHealthAggregation(AiHealthAnalysisInput input, @JsonIgnore String inputDigest) {

    @Override
    public String toString() {
        return "AiHealthAggregation";
    }
}
