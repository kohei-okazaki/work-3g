package jp.co.ha.business.healthinfo.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 健康情報APIキーの発行・照合で同じ保存形式を使用する。
 *
 * @version 1.0.0
 */
public final class HealthApiKeyDigest {

    /** インスタンス化を禁止する。 */
    private HealthApiKeyDigest() {
    }

    /**
     * 認証ヘッダーの文字列から保存用のダイジェストを生成する。
     *
     * @param key
     *     健康情報APIキー
     * @return SHA-256ダイジェスト
     * @throws IllegalStateException
     *     SHA-256を利用できない場合
     */
    public static byte[] of(String key) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256を利用できません", e);
        }
    }
}
