package jp.co.ha.business.recovery.dto;

/**
 * 確認後の画面表示とDB更新に必要な値を保持する。
 *
 * @param address
 *     画面に表示する登録アドレス
 * @param passwordHash
 *     サーバ側だけで使用する保存用ハッシュ
 *
 * @version 1.0.0
 */
public record ConfirmedPassword(String address, String passwordHash) {
    @Override
    public String toString() {
        return "ConfirmedPassword";
    }
}
