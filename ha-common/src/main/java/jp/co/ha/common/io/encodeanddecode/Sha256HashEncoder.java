package jp.co.ha.common.io.encodeanddecode;

import org.springframework.stereotype.Component;

import jp.co.ha.common.type.Algorithm;

/**
 * APIキーと多重送信トークンのダイジェストにSHA-256を指定する。
 *
 * @version 1.0.0
 * @see jp.co.ha.common.io.encodeanddecode.annotation.Sha256
 */
@Component(Sha256HashEncoder.ID)
public class Sha256HashEncoder extends HashEncoder {

    /** SHA-256のハッシュ計算処理をDIで指定するときに使うBean名。 */
    public static final String ID = "sha256HashEncoder";

    @Override
    protected Algorithm getAlgorithm() {
        return Algorithm.SHA_256;
    }
}
