package jp.co.ha.db.dto;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Mask;

/**
 * 管理者のログイン情報と権限1件の取得結果。
 *
 * @param seqRootLoginInfoId
 *     管理者サイトユーザログイン情報ID。
 * @param seqRootUserRoleMngMtId
 *     管理者サイトユーザ権限管理マスタID
 * @param seqRootUserRoleDetailMtId
 *     管理者サイトユーザ権限詳細マスタID
 * @param deleteFlag
 *     削除フラグ
 * @param password
 *     パスワード
 * @param passwordExpire
 *     パスワードが有効な期限日。
 * @param remarks
 *     備考
 * @param role
 *     ユーザ権限
 * @param roleName
 *     ユーザ権限名
 * @param regDate
 *     登録日時
 * @param updateDate
 *     更新日時
 * @version 1.0.0
 */
@Entity
public record CompositeRootUserInfo(
        Long seqRootLoginInfoId,
        Long seqRootUserRoleMngMtId,
        Long seqRootUserRoleDetailMtId,
        Boolean deleteFlag,
        @Mask String password,
        LocalDate passwordExpire,
        @Mask String remarks,
        String role,
        String roleName,
        LocalDateTime regDate,
        LocalDateTime updateDate) implements Serializable {

    /** ログに項目の値が展開されるのを防ぐ。 */
    @Override
    public String toString() {
        return "CompositeRootUserInfo[****]";
    }
}
