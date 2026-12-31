package jp.co.ha.business.aihealth.service;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput;
import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult;
import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult.Error;
import jp.co.ha.business.aihealth.service.AiHealthPromptBuilder.Preparation;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Authorization;
import jp.co.ha.common.aws.BedrockClient;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;

/**
 * 手動・定期の生成を共通化し、利用枠と結果保存の取引の外で一度だけ推論する。
 *
 * @version 1.0.0
 */
@Service
public class AiHealthGenerationService {

    /** 予約前に送信内容を確定する組立処理 */
    private final AiHealthPromptBuilder promptBuilder;
    /** 回答の形式と入力根拠の検証 */
    private final AiHealthResponseValidator validator;
    /** 生成停止中や一般・管理APIでは登録されない通信窓口 */
    private final Optional<BedrockClient> client;

    /**
     * 停止中も既存機能の起動を妨げない。
     *
     * @param promptBuilder
     *     送信準備
     * @param validator
     *     回答検証
     * @param client
     *     実通信またはスタブ
     */
    AiHealthGenerationService(AiHealthPromptBuilder promptBuilder, AiHealthResponseValidator validator,
            Optional<BedrockClient> client) {
        this.promptBuilder = promptBuilder;
        this.validator = validator;
        this.client = client;
    }

    /**
     * 利用枠の予約前に集計から上界付きの送信要求を組み立てる。
     *
     * @param input
     *     送信専用の期間集計
     * @return 準備済みの要求または失敗区分
     */
    public Preparation prepare(AiHealthAnalysisInput input) {
        return client.isEmpty() ? new Preparation(null, Error.MODEL_UNAVAILABLE) : promptBuilder.prepare(input);
    }

    /**
     * 許可のコミット後に実行する。失敗でも再生成せず、既知の使用量は精算用に返す。
     *
     * @param authorization
     *     同意と利用枠の再確認結果
     * @return 検証済み回答または失敗区分と、本文を除いた使用量
     */
    @Transactional(propagation = Propagation.NEVER)
    public AiHealthGenerationResult generate(Authorization authorization) {
        var prompt = authorization == null ? null : authorization.claim();
        if (prompt == null) {
            return new AiHealthGenerationResult(null, Error.NOT_AUTHORIZED, null);
        }
        if (client.isEmpty() || client.get().stub() != prompt.stub()) {
            return new AiHealthGenerationResult(null, Error.MODEL_UNAVAILABLE, null);
        }
        try {
            return validator.validate(prompt, client.get().converse(prompt.request));
        } catch (SystemException e) {
            var code = e.getErrorCode();
            Error error = code == CommonErrorCode.AWS_BEDROCK_CONFIGURATION_ERROR ? Error.MODEL_UNAVAILABLE
                    : code == CommonErrorCode.AWS_BEDROCK_THROTTLED ? Error.COMMUNICATION_FAILED : Error.RESULT_UNKNOWN;
            return new AiHealthGenerationResult(null, error, null);
        }
    }
}
