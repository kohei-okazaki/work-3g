package jp.co.ha.business.inquiry.service;

import java.util.List;

import jp.co.ha.business.inquiry.dto.InquiryDto;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.type.BaseEnum;
import jp.co.ha.db.dto.CompositeInquiry;
import jp.co.ha.db.entity.InquiryTypeMt;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 問い合わせの登録、照会と対応管理。
 *
 * @version 1.0.0
 */
public interface InquiryManagementService {

    /**
     * 問い合わせ種別リストを返す
     *
     * @return 問い合わせ種別リスト
     */
    List<InquiryTypeMt> getInquiryTypeMtList();

    /**
     * 問い合わせ管理情報を登録する
     *
     * @param dto
     *     問い合わせDto
     * @throws BaseException
     *     問い合わせ情報の登録に失敗した場合
     * @throws jp.co.ha.common.exception.SystemRuntimeException
     *     登録した問い合わせ本文のSlack共有に失敗した場合
     */
    void regist(InquiryDto dto) throws BaseException;

    /**
     * 問い合わせ完了メールを送信する
     *
     * @throws BaseException
     *     メール送信に失敗した場合
     */
    void sendMail() throws BaseException;

    /**
     * 問い合わせ情報一覧を取得する
     *
     * @param selectOption
     *     検索オプション
     * @return 問い合わせ情報一覧
     */
    List<CompositeInquiry> getInquiryList(SelectOption selectOption);

    /**
     * 問い合わせ情報の総件数を取得する
     *
     * @return 総件数
     */
    long count();

    /**
     * 指定した問い合わせIDが存在するか判定する
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @return 判定結果
     */
    boolean isExistBySeqInquiryMngId(Long seqInquiryMngId);

    /**
     * 問い合わせ管理情報のステータスを更新する
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @param status
     *     問い合わせステータス
     * @param seqRootLoginInfoId
     *     対応者ログイン情報IDに設定する管理者サイトユーザログイン情報ID
     */
    void updateStatusById(Long seqInquiryMngId, Status status,
            Long seqRootLoginInfoId);

    /**
     * S3の問い合わせ内容を返す
     *
     * @param entity
     *     問い合わせ情報
     * @return 問い合わせ内容
     * @throws BaseException
     *     S3からデータの取得に失敗した場合
     */
    String getInquiryBody(CompositeInquiry entity) throws BaseException;

    /**
     * 指定した問い合わせステータスの件数を取得
     *
     * @param statuses
     *     問い合わせステータス
     * @return 件数
     */
    long countByStatus(Status... statuses);

    /**
     * 問い合わせステータスの列挙体
     *
     * @version 1.0.0
     */
    @JsonDeserialize(using = InquiryStatusDeserializer.class)
    public static enum Status implements BaseEnum {

        /** 00：未対応 */
        NOT_STARTED("00"),
        /** 01：対応中 */
        IN_PROGRESS("01"),
        /** 02：完了 */
        COMPLETED("02"),;

        /**
         * 問い合わせの対応状況を検索・更新するための状態コードを保持する。
         *
         * @param value
         *     問い合わせ対応状況のコード
         */
        private Status(String value) {
            this.value = value;
        }

        /** 問い合わせ対応状況のコード */
        private String value;

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * 指定された対応状況コードから問い合わせ対応状況を検索する。
         *
         * @param value
         *     検索する対応状況コード
         * @return 一致する問い合わせ対応状況。未定義のコードの場合は {@code null}
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         */
        public static Status of(String value) {
            return BaseEnum.of(Status.class, value);
        }
    }

    /**
     * JSONの問い合わせステータスのデシリアライズクラス<br>
     * 文字列型のJSONをJavaのクラスに変換する
     *
     * @version 1.0.0
     */
    public static class InquiryStatusDeserializer extends ValueDeserializer<Status> {

        @Override
        public Status deserialize(JsonParser parser, DeserializationContext ctxt)
                throws JacksonException {
            return Status.of(parser.getValueAsString());
        }

    }

    /**
     * 問い合わせ種別の列挙体
     *
     * @version 1.0.0
     */
    public static enum Type implements BaseEnum {

        /** 00：未対応 */
        NOT_STARTED("00"),
        /** 01：対応中 */
        IN_PROGRESS("01"),
        /** 02：完了 */
        COMPLETED("02"),;

        /**
         * 問い合わせフォームの選択肢と種別マスタを対応付けるコードを保持する。
         *
         * @param value
         *     問い合わせ種別マスタのコード
         */
        private Type(String value) {
            this.value = value;
        }

        /** 問い合わせ種別マスタのコード */
        private String value;

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * 指定された問い合わせ種別コードから問い合わせ種別を検索する。
         *
         * @param value
         *     検索する問い合わせ種別コード
         * @return 一致する問い合わせ種別。未定義のコードの場合は {@code null}
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         */
        public static Type of(String value) {
            return BaseEnum.of(Type.class, value);
        }

    }
}
