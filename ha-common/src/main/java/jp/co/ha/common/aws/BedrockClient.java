package jp.co.ha.common.aws;

import jp.co.ha.common.exception.SystemException;

/**
 * 実通信とスタブで共有する、SDK に依存しないテキスト推論の窓口。
 *
 * @version 1.0.0
 */
public interface BedrockClient {

    /**
     * スタブ用の許可で実通信を開始しないため、接続前に通信モードを照合する。
     *
     * @return 実通信を行わないスタブならtrue
     */
    default boolean stub() {
        return false;
    }

    /**
     * 送信を許可された要求について同期推論を行う。
     *
     * @param request
     *     推論先と送信するテキスト、推論条件
     * @return 業務検証前の回答と使用量
     * @throws SystemException
     *     設定不備、スロットリングによる拒否、または処理結果が不明な場合
     */
    BedrockResponse converse(BedrockRequest request) throws SystemException;
}
