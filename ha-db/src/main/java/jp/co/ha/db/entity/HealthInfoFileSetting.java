package jp.co.ha.db.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 健康情報ファイル設定の一行を表す。
 *
 * @version 1.0.0
 */
@Entity
public class HealthInfoFileSetting extends HealthInfoFileSettingKey
        implements Serializable {

        /** ヘッダーフラグ。 */
        private Boolean headerFlag;
        /** フッターフラグ。 */
        private Boolean footerFlag;
        /** マスクフラグ。 */
        private Boolean maskFlag;
        /** 囲い文字利用フラグ。 */
        private Boolean enclosureCharFlag;
        /** 登録日時。 */
        private LocalDateTime regDate;
        /** 更新日時。 */
        private LocalDateTime updateDate;
        /** 直列化形式の互換性を判定する識別子。 */
        @Ignore
        private static final long serialVersionUID = 1L;

        /**
         * ヘッダーフラグを返す。
         *
         * @return ヘッダーフラグ
         */
        public Boolean getHeaderFlag() {
        return headerFlag;
        }

        /**
         * ヘッダーフラグを設定する。
         *
         * @param headerFlag
         *     ヘッダーフラグ
         */
        public void setHeaderFlag(Boolean headerFlag) {
        this.headerFlag = headerFlag;
        }

        /**
         * フッターフラグを返す。
         *
         * @return フッターフラグ
         */
        public Boolean getFooterFlag() {
        return footerFlag;
        }

        /**
         * フッターフラグを設定する。
         *
         * @param footerFlag
         *     フッターフラグ
         */
        public void setFooterFlag(Boolean footerFlag) {
        this.footerFlag = footerFlag;
        }

        /**
         * マスクフラグを返す。
         *
         * @return マスクフラグ
         */
        public Boolean getMaskFlag() {
        return maskFlag;
        }

        /**
         * マスクフラグを設定する。
         *
         * @param maskFlag
         *     マスクフラグ
         */
        public void setMaskFlag(Boolean maskFlag) {
        this.maskFlag = maskFlag;
        }

        /**
         * 囲い文字利用フラグを返す。
         *
         * @return 囲い文字利用フラグ
         */
        public Boolean getEnclosureCharFlag() {
        return enclosureCharFlag;
        }

        /**
         * 囲い文字利用フラグを設定する。
         *
         * @param enclosureCharFlag
         *     囲い文字利用フラグ
         */
        public void setEnclosureCharFlag(Boolean enclosureCharFlag) {
        this.enclosureCharFlag = enclosureCharFlag;
        }

        /**
         * 登録日時を返す。
         *
         * @return 登録日時
         */
        public LocalDateTime getRegDate() {
        return regDate;
        }

        /**
         * 登録日時を設定する。
         *
         * @param regDate
         *     登録日時
         */
        public void setRegDate(LocalDateTime regDate) {
        this.regDate = regDate;
        }

        /**
         * 更新日時を返す。
         *
         * @return 更新日時
         */
        public LocalDateTime getUpdateDate() {
        return updateDate;
        }

        /**
         * 更新日時を設定する。
         *
         * @param updateDate
         *     更新日時
         */
        public void setUpdateDate(LocalDateTime updateDate) {
        this.updateDate = updateDate;
        }

}
