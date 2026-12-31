package jp.co.ha.business.aihealth.dto;

import java.util.List;

import jp.co.ha.common.log.annotation.Ignore;

/**
 * 回答形式と入力との整合を検証した日本語の分析結果。
 *
 * @param summary
 *     総評
 * @param bodyAnalysis
 *     体重・体組成
 * @param goalAnalysis
 *     健康目標。比較できない場合はnull
 * @param exerciseAnalysis
 *     運動実績。記録なしはnull
 * @param nutritionAnalysis
 *     食事・栄養。記録なしはnull
 * @param recommendations
 *     生活習慣と記録継続の提案
 * @param precautions
 *     注意事項
 * @param insufficientData
 *     不足分野の名称
 * @version 1.0.0
 */
public record AiHealthAdvice(@Ignore String summary, @Ignore String bodyAnalysis, @Ignore String goalAnalysis,
        @Ignore String exerciseAnalysis, @Ignore String nutritionAnalysis, @Ignore List<String> recommendations,
        @Ignore List<String> precautions, @Ignore List<String> insufficientData) {

    /** 検証後に提案や注意事項を追加できないようにする。 */
    public AiHealthAdvice {
        recommendations = List.copyOf(recommendations);
        precautions = List.copyOf(precautions);
        insufficientData = List.copyOf(insufficientData);
    }

    @Override
    public String toString() {
        return "AiHealthAdvice[redacted]";
    }
}
