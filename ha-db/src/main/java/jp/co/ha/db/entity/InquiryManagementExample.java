package jp.co.ha.db.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 問い合わせの検索条件と並び順を保持する。
 *
 * @version 1.0.0
 */
public class InquiryManagementExample extends BaseExample {
    /** ORDER BY句に使用する並び順。 */
    protected String orderByClause;
    /** 重複行を除くかどうか。 */
    protected boolean distinct;
    /** ORで結合する条件グループ。 */
    protected List<Criteria> oredCriteria;

    /**
     * 検索条件を未指定の状態で初期化する。
     */
    public InquiryManagementExample() {
        oredCriteria = new ArrayList<>();
    }

    /**
     * ORDER BY句に使用する並び順を設定する。
     *
     * @param orderByClause
     *     ORDER BY句に使用する並び順
     */
    public void setOrderByClause(String orderByClause) {
        this.orderByClause = orderByClause;
    }

    /**
     * ORDER BY句に使用する並び順を返す。
     *
     * @return ORDER BY句に使用する並び順
     */
    public String getOrderByClause() {
        return orderByClause;
    }

    /**
     * 重複行を除くかどうかを設定する。
     *
     * @param distinct
     *     重複行を除くかどうか
     */
    public void setDistinct(boolean distinct) {
        this.distinct = distinct;
    }

    /**
     * 重複行を除くかどうかを返す。
     *
     * @return 重複行を除くかどうか
     */
    public boolean isDistinct() {
        return distinct;
    }

    /**
     * ORで結合する条件グループを返す。
     *
     * @return ORで結合する条件グループの読み取り専用ビュー
     */
    public List<Criteria> getOredCriteria() {
        return Collections.unmodifiableList(oredCriteria);
    }

    /**
     * 指定した条件グループをORで追加する。
     *
     * @param criteria
     *     追加する条件グループ
     */
    public void or(Criteria criteria) {
        oredCriteria.add(criteria);
    }

    /**
     * ORで結合する新しい条件グループを追加する。
     *
     * @return 追加した条件グループ
     */
    public Criteria or() {
        Criteria criteria = createCriteriaInternal();
        oredCriteria.add(criteria);
        return criteria;
    }

    /**
     * 条件グループを作り、最初のグループだけ自動で登録する。
     *
     * @return 作成した条件グループ
     */
    public Criteria createCriteria() {
        Criteria criteria = createCriteriaInternal();
        if (oredCriteria.size() == 0) {
            oredCriteria.add(criteria);
        }
        return criteria;
    }

    /**
     * 未登録の条件グループを作成する。
     *
     * @return 空の条件グループ
     */
    protected Criteria createCriteriaInternal() {
        Criteria criteria = new Criteria();
        return criteria;
    }

    /**
     * 条件グループ、並び順、重複排除の指定を解除する。
     */
    public void clear() {
        oredCriteria.clear();
        orderByClause = null;
        distinct = false;
    }

    /**
     * 列ごとの比較条件をANDでつなぐ共通処理を提供する。
     *
     * @version 1.0.0
     */
    public abstract static class GeneratedCriteria {
        /** ANDで結合する条件。 */
        protected List<Criterion> criteria;

        /**
         * ANDで結合する条件の格納先を初期化する。
         */
        protected GeneratedCriteria() {
            super();
            criteria = new ArrayList<>();
        }

        /**
         * SQLに含める条件があるか判定する。
         *
         * @return 条件が一つ以上ある場合はtrue
         */
        public boolean isValid() {
            return criteria.size() > 0;
        }

        /**
         * グループの全条件を取得する。
         *
         * @return ANDで結合する条件の読み取り専用ビュー
         */
        public List<Criterion> getAllCriteria() {
            return Collections.unmodifiableList(criteria);
        }

        /**
         * ANDで結合する条件を返す。
         *
         * @return ANDで結合する条件の読み取り専用ビュー
         */
        public List<Criterion> getCriteria() {
            return Collections.unmodifiableList(criteria);
        }

        /**
         * 値を伴わない条件を追加する。
         *
         * @param condition
         *     列名と比較演算子を含む条件式
         * @throws RuntimeException
         *     条件式がnullの場合
         */
        protected void addCriterion(String condition) {
            if (condition == null) {
                throw new RuntimeException("Value for condition cannot be null");
            }
            criteria.add(new Criterion(condition));
        }

        /**
         * 単一値またはリストの条件を追加する。
         *
         * @param condition
         *     列名と比較演算子を含む条件式
         * @param value
         *     比較値、候補リストまたは範囲の下限
         * @param property
         *     エラー時に示すプロパティ名
         * @throws RuntimeException
         *     比較値にnullが含まれる場合
         */
        protected void addCriterion(String condition, Object value, String property) {
            if (value == null) {
                throw new RuntimeException("Value for " + property + " cannot be null");
            }
            criteria.add(new Criterion(condition, value));
        }

        /**
         * 範囲条件を追加する。
         *
         * @param condition
         *     列名と比較演算子を含む条件式
         * @param value1
         *     範囲の下限
         * @param value2
         *     範囲の上限
         * @param property
         *     エラー時に示すプロパティ名
         * @throws RuntimeException
         *     比較値にnullが含まれる場合
         */
        protected void addCriterion(String condition, Object value1, Object value2,
                String property) {
            if (value1 == null || value2 == null) {
                throw new RuntimeException(
                        "Between values for " + property + " cannot be null");
            }
            criteria.add(new Criterion(condition, value1, value2));
        }

        /**
         * 問い合わせIDがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqInquiryMngIdIsNull() {
            addCriterion("SEQ_INQUIRY_MNG_ID is null");
            return (Criteria) this;
        }

        /**
         * 問い合わせIDがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqInquiryMngIdIsNotNull() {
            addCriterion("SEQ_INQUIRY_MNG_ID is not null");
            return (Criteria) this;
        }

        /**
         * 問い合わせIDが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqInquiryMngIdEqualTo(Long value) {
            addCriterion("SEQ_INQUIRY_MNG_ID =", value, "seqInquiryMngId");
            return (Criteria) this;
        }

        /**
         * 問い合わせIDが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqInquiryMngIdNotEqualTo(Long value) {
            addCriterion("SEQ_INQUIRY_MNG_ID <>", value, "seqInquiryMngId");
            return (Criteria) this;
        }

        /**
         * 問い合わせIDが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqInquiryMngIdGreaterThan(Long value) {
            addCriterion("SEQ_INQUIRY_MNG_ID >", value, "seqInquiryMngId");
            return (Criteria) this;
        }

        /**
         * 問い合わせIDが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqInquiryMngIdGreaterThanOrEqualTo(Long value) {
            addCriterion("SEQ_INQUIRY_MNG_ID >=", value, "seqInquiryMngId");
            return (Criteria) this;
        }

        /**
         * 問い合わせIDが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqInquiryMngIdLessThan(Long value) {
            addCriterion("SEQ_INQUIRY_MNG_ID <", value, "seqInquiryMngId");
            return (Criteria) this;
        }

        /**
         * 問い合わせIDが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqInquiryMngIdLessThanOrEqualTo(Long value) {
            addCriterion("SEQ_INQUIRY_MNG_ID <=", value, "seqInquiryMngId");
            return (Criteria) this;
        }

        /**
         * 問い合わせIDが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqInquiryMngIdIn(List<Long> values) {
            addCriterion("SEQ_INQUIRY_MNG_ID in", values, "seqInquiryMngId");
            return (Criteria) this;
        }

        /**
         * 問い合わせIDが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqInquiryMngIdNotIn(List<Long> values) {
            addCriterion("SEQ_INQUIRY_MNG_ID not in", values, "seqInquiryMngId");
            return (Criteria) this;
        }

        /**
         * 問い合わせIDが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqInquiryMngIdBetween(Long value1, Long value2) {
            addCriterion("SEQ_INQUIRY_MNG_ID between", value1, value2, "seqInquiryMngId");
            return (Criteria) this;
        }

        /**
         * 問い合わせIDが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqInquiryMngIdNotBetween(Long value1, Long value2) {
            addCriterion("SEQ_INQUIRY_MNG_ID not between", value1, value2,
                    "seqInquiryMngId");
            return (Criteria) this;
        }

        /**
         * ユーザIDがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqUserIdIsNull() {
            addCriterion("SEQ_USER_ID is null");
            return (Criteria) this;
        }

        /**
         * ユーザIDがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqUserIdIsNotNull() {
            addCriterion("SEQ_USER_ID is not null");
            return (Criteria) this;
        }

        /**
         * ユーザIDが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqUserIdEqualTo(Long value) {
            addCriterion("SEQ_USER_ID =", value, "seqUserId");
            return (Criteria) this;
        }

        /**
         * ユーザIDが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqUserIdNotEqualTo(Long value) {
            addCriterion("SEQ_USER_ID <>", value, "seqUserId");
            return (Criteria) this;
        }

        /**
         * ユーザIDが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqUserIdGreaterThan(Long value) {
            addCriterion("SEQ_USER_ID >", value, "seqUserId");
            return (Criteria) this;
        }

        /**
         * ユーザIDが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqUserIdGreaterThanOrEqualTo(Long value) {
            addCriterion("SEQ_USER_ID >=", value, "seqUserId");
            return (Criteria) this;
        }

        /**
         * ユーザIDが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqUserIdLessThan(Long value) {
            addCriterion("SEQ_USER_ID <", value, "seqUserId");
            return (Criteria) this;
        }

        /**
         * ユーザIDが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqUserIdLessThanOrEqualTo(Long value) {
            addCriterion("SEQ_USER_ID <=", value, "seqUserId");
            return (Criteria) this;
        }

        /**
         * ユーザIDが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqUserIdIn(List<Long> values) {
            addCriterion("SEQ_USER_ID in", values, "seqUserId");
            return (Criteria) this;
        }

        /**
         * ユーザIDが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqUserIdNotIn(List<Long> values) {
            addCriterion("SEQ_USER_ID not in", values, "seqUserId");
            return (Criteria) this;
        }

        /**
         * ユーザIDが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqUserIdBetween(Long value1, Long value2) {
            addCriterion("SEQ_USER_ID between", value1, value2, "seqUserId");
            return (Criteria) this;
        }

        /**
         * ユーザIDが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqUserIdNotBetween(Long value1, Long value2) {
            addCriterion("SEQ_USER_ID not between", value1, value2, "seqUserId");
            return (Criteria) this;
        }

        /**
         * S3キーがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andS3KeyIsNull() {
            addCriterion("S3_KEY is null");
            return (Criteria) this;
        }

        /**
         * S3キーがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andS3KeyIsNotNull() {
            addCriterion("S3_KEY is not null");
            return (Criteria) this;
        }

        /**
         * S3キーが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyEqualTo(String value) {
            addCriterion("S3_KEY =", value, "s3Key");
            return (Criteria) this;
        }

        /**
         * S3キーが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyNotEqualTo(String value) {
            addCriterion("S3_KEY <>", value, "s3Key");
            return (Criteria) this;
        }

        /**
         * S3キーが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyGreaterThan(String value) {
            addCriterion("S3_KEY >", value, "s3Key");
            return (Criteria) this;
        }

        /**
         * S3キーが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyGreaterThanOrEqualTo(String value) {
            addCriterion("S3_KEY >=", value, "s3Key");
            return (Criteria) this;
        }

        /**
         * S3キーが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyLessThan(String value) {
            addCriterion("S3_KEY <", value, "s3Key");
            return (Criteria) this;
        }

        /**
         * S3キーが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyLessThanOrEqualTo(String value) {
            addCriterion("S3_KEY <=", value, "s3Key");
            return (Criteria) this;
        }

        /**
         * S3キーがパターンに一致するという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyLike(String value) {
            addCriterion("S3_KEY like", value, "s3Key");
            return (Criteria) this;
        }

        /**
         * S3キーがパターンに一致しないという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyNotLike(String value) {
            addCriterion("S3_KEY not like", value, "s3Key");
            return (Criteria) this;
        }

        /**
         * S3キーが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyIn(List<String> values) {
            addCriterion("S3_KEY in", values, "s3Key");
            return (Criteria) this;
        }

        /**
         * S3キーが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyNotIn(List<String> values) {
            addCriterion("S3_KEY not in", values, "s3Key");
            return (Criteria) this;
        }

        /**
         * S3キーが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyBetween(String value1, String value2) {
            addCriterion("S3_KEY between", value1, value2, "s3Key");
            return (Criteria) this;
        }

        /**
         * S3キーが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andS3KeyNotBetween(String value1, String value2) {
            addCriterion("S3_KEY not between", value1, value2, "s3Key");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andInquiryStatusIsNull() {
            addCriterion("INQUIRY_STATUS is null");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andInquiryStatusIsNotNull() {
            addCriterion("INQUIRY_STATUS is not null");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusEqualTo(String value) {
            addCriterion("INQUIRY_STATUS =", value, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusNotEqualTo(String value) {
            addCriterion("INQUIRY_STATUS <>", value, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusGreaterThan(String value) {
            addCriterion("INQUIRY_STATUS >", value, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusGreaterThanOrEqualTo(String value) {
            addCriterion("INQUIRY_STATUS >=", value, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusLessThan(String value) {
            addCriterion("INQUIRY_STATUS <", value, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusLessThanOrEqualTo(String value) {
            addCriterion("INQUIRY_STATUS <=", value, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスがパターンに一致するという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusLike(String value) {
            addCriterion("INQUIRY_STATUS like", value, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスがパターンに一致しないという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusNotLike(String value) {
            addCriterion("INQUIRY_STATUS not like", value, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusIn(List<String> values) {
            addCriterion("INQUIRY_STATUS in", values, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusNotIn(List<String> values) {
            addCriterion("INQUIRY_STATUS not in", values, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusBetween(String value1, String value2) {
            addCriterion("INQUIRY_STATUS between", value1, value2, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせステータスが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryStatusNotBetween(String value1, String value2) {
            addCriterion("INQUIRY_STATUS not between", value1, value2, "inquiryStatus");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andInquiryTypeIsNull() {
            addCriterion("INQUIRY_TYPE is null");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andInquiryTypeIsNotNull() {
            addCriterion("INQUIRY_TYPE is not null");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeEqualTo(String value) {
            addCriterion("INQUIRY_TYPE =", value, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeNotEqualTo(String value) {
            addCriterion("INQUIRY_TYPE <>", value, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeGreaterThan(String value) {
            addCriterion("INQUIRY_TYPE >", value, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeGreaterThanOrEqualTo(String value) {
            addCriterion("INQUIRY_TYPE >=", value, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeLessThan(String value) {
            addCriterion("INQUIRY_TYPE <", value, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeLessThanOrEqualTo(String value) {
            addCriterion("INQUIRY_TYPE <=", value, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別がパターンに一致するという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeLike(String value) {
            addCriterion("INQUIRY_TYPE like", value, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別がパターンに一致しないという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeNotLike(String value) {
            addCriterion("INQUIRY_TYPE not like", value, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeIn(List<String> values) {
            addCriterion("INQUIRY_TYPE in", values, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeNotIn(List<String> values) {
            addCriterion("INQUIRY_TYPE not in", values, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeBetween(String value1, String value2) {
            addCriterion("INQUIRY_TYPE between", value1, value2, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 問い合わせ種別が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andInquiryTypeNotBetween(String value1, String value2) {
            addCriterion("INQUIRY_TYPE not between", value1, value2, "inquiryType");
            return (Criteria) this;
        }

        /**
         * 件名がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andTitleIsNull() {
            addCriterion("TITLE is null");
            return (Criteria) this;
        }

        /**
         * 件名がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andTitleIsNotNull() {
            addCriterion("TITLE is not null");
            return (Criteria) this;
        }

        /**
         * 件名が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleEqualTo(String value) {
            addCriterion("TITLE =", value, "title");
            return (Criteria) this;
        }

        /**
         * 件名が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleNotEqualTo(String value) {
            addCriterion("TITLE <>", value, "title");
            return (Criteria) this;
        }

        /**
         * 件名が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleGreaterThan(String value) {
            addCriterion("TITLE >", value, "title");
            return (Criteria) this;
        }

        /**
         * 件名が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleGreaterThanOrEqualTo(String value) {
            addCriterion("TITLE >=", value, "title");
            return (Criteria) this;
        }

        /**
         * 件名が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleLessThan(String value) {
            addCriterion("TITLE <", value, "title");
            return (Criteria) this;
        }

        /**
         * 件名が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleLessThanOrEqualTo(String value) {
            addCriterion("TITLE <=", value, "title");
            return (Criteria) this;
        }

        /**
         * 件名がパターンに一致するという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleLike(String value) {
            addCriterion("TITLE like", value, "title");
            return (Criteria) this;
        }

        /**
         * 件名がパターンに一致しないという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleNotLike(String value) {
            addCriterion("TITLE not like", value, "title");
            return (Criteria) this;
        }

        /**
         * 件名が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleIn(List<String> values) {
            addCriterion("TITLE in", values, "title");
            return (Criteria) this;
        }

        /**
         * 件名が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleNotIn(List<String> values) {
            addCriterion("TITLE not in", values, "title");
            return (Criteria) this;
        }

        /**
         * 件名が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleBetween(String value1, String value2) {
            addCriterion("TITLE between", value1, value2, "title");
            return (Criteria) this;
        }

        /**
         * 件名が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andTitleNotBetween(String value1, String value2) {
            addCriterion("TITLE not between", value1, value2, "title");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andDeleteFlagIsNull() {
            addCriterion("DELETE_FLAG is null");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andDeleteFlagIsNotNull() {
            addCriterion("DELETE_FLAG is not null");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDeleteFlagEqualTo(Boolean value) {
            addCriterion("DELETE_FLAG =", value, "deleteFlag");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDeleteFlagNotEqualTo(Boolean value) {
            addCriterion("DELETE_FLAG <>", value, "deleteFlag");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDeleteFlagGreaterThan(Boolean value) {
            addCriterion("DELETE_FLAG >", value, "deleteFlag");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDeleteFlagGreaterThanOrEqualTo(Boolean value) {
            addCriterion("DELETE_FLAG >=", value, "deleteFlag");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDeleteFlagLessThan(Boolean value) {
            addCriterion("DELETE_FLAG <", value, "deleteFlag");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDeleteFlagLessThanOrEqualTo(Boolean value) {
            addCriterion("DELETE_FLAG <=", value, "deleteFlag");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDeleteFlagIn(List<Boolean> values) {
            addCriterion("DELETE_FLAG in", values, "deleteFlag");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDeleteFlagNotIn(List<Boolean> values) {
            addCriterion("DELETE_FLAG not in", values, "deleteFlag");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDeleteFlagBetween(Boolean value1, Boolean value2) {
            addCriterion("DELETE_FLAG between", value1, value2, "deleteFlag");
            return (Criteria) this;
        }

        /**
         * 論理削除フラグが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDeleteFlagNotBetween(Boolean value1, Boolean value2) {
            addCriterion("DELETE_FLAG not between", value1, value2, "deleteFlag");
            return (Criteria) this;
        }

        /**
         * 登録日時がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andRegDateIsNull() {
            addCriterion("REG_DATE is null");
            return (Criteria) this;
        }

        /**
         * 登録日時がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andRegDateIsNotNull() {
            addCriterion("REG_DATE is not null");
            return (Criteria) this;
        }

        /**
         * 登録日時が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRegDateEqualTo(LocalDateTime value) {
            addCriterion("REG_DATE =", value, "regDate");
            return (Criteria) this;
        }

        /**
         * 登録日時が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRegDateNotEqualTo(LocalDateTime value) {
            addCriterion("REG_DATE <>", value, "regDate");
            return (Criteria) this;
        }

        /**
         * 登録日時が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRegDateGreaterThan(LocalDateTime value) {
            addCriterion("REG_DATE >", value, "regDate");
            return (Criteria) this;
        }

        /**
         * 登録日時が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRegDateGreaterThanOrEqualTo(LocalDateTime value) {
            addCriterion("REG_DATE >=", value, "regDate");
            return (Criteria) this;
        }

        /**
         * 登録日時が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRegDateLessThan(LocalDateTime value) {
            addCriterion("REG_DATE <", value, "regDate");
            return (Criteria) this;
        }

        /**
         * 登録日時が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRegDateLessThanOrEqualTo(LocalDateTime value) {
            addCriterion("REG_DATE <=", value, "regDate");
            return (Criteria) this;
        }

        /**
         * 登録日時が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRegDateIn(List<LocalDateTime> values) {
            addCriterion("REG_DATE in", values, "regDate");
            return (Criteria) this;
        }

        /**
         * 登録日時が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRegDateNotIn(List<LocalDateTime> values) {
            addCriterion("REG_DATE not in", values, "regDate");
            return (Criteria) this;
        }

        /**
         * 登録日時が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRegDateBetween(LocalDateTime value1, LocalDateTime value2) {
            addCriterion("REG_DATE between", value1, value2, "regDate");
            return (Criteria) this;
        }

        /**
         * 登録日時が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRegDateNotBetween(LocalDateTime value1, LocalDateTime value2) {
            addCriterion("REG_DATE not between", value1, value2, "regDate");
            return (Criteria) this;
        }

        /**
         * 更新日時がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andUpdateDateIsNull() {
            addCriterion("UPDATE_DATE is null");
            return (Criteria) this;
        }

        /**
         * 更新日時がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andUpdateDateIsNotNull() {
            addCriterion("UPDATE_DATE is not null");
            return (Criteria) this;
        }

        /**
         * 更新日時が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andUpdateDateEqualTo(LocalDateTime value) {
            addCriterion("UPDATE_DATE =", value, "updateDate");
            return (Criteria) this;
        }

        /**
         * 更新日時が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andUpdateDateNotEqualTo(LocalDateTime value) {
            addCriterion("UPDATE_DATE <>", value, "updateDate");
            return (Criteria) this;
        }

        /**
         * 更新日時が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andUpdateDateGreaterThan(LocalDateTime value) {
            addCriterion("UPDATE_DATE >", value, "updateDate");
            return (Criteria) this;
        }

        /**
         * 更新日時が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andUpdateDateGreaterThanOrEqualTo(LocalDateTime value) {
            addCriterion("UPDATE_DATE >=", value, "updateDate");
            return (Criteria) this;
        }

        /**
         * 更新日時が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andUpdateDateLessThan(LocalDateTime value) {
            addCriterion("UPDATE_DATE <", value, "updateDate");
            return (Criteria) this;
        }

        /**
         * 更新日時が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andUpdateDateLessThanOrEqualTo(LocalDateTime value) {
            addCriterion("UPDATE_DATE <=", value, "updateDate");
            return (Criteria) this;
        }

        /**
         * 更新日時が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andUpdateDateIn(List<LocalDateTime> values) {
            addCriterion("UPDATE_DATE in", values, "updateDate");
            return (Criteria) this;
        }

        /**
         * 更新日時が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andUpdateDateNotIn(List<LocalDateTime> values) {
            addCriterion("UPDATE_DATE not in", values, "updateDate");
            return (Criteria) this;
        }

        /**
         * 更新日時が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andUpdateDateBetween(LocalDateTime value1, LocalDateTime value2) {
            addCriterion("UPDATE_DATE between", value1, value2, "updateDate");
            return (Criteria) this;
        }

        /**
         * 更新日時が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andUpdateDateNotBetween(LocalDateTime value1,
                LocalDateTime value2) {
            addCriterion("UPDATE_DATE not between", value1, value2, "updateDate");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andResponderLoginIdIsNull() {
            addCriterion("RESPONDER_LOGIN_ID is null");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andResponderLoginIdIsNotNull() {
            addCriterion("RESPONDER_LOGIN_ID is not null");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andResponderLoginIdEqualTo(Long value) {
            addCriterion("RESPONDER_LOGIN_ID =", value, "responderLoginId");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andResponderLoginIdNotEqualTo(Long value) {
            addCriterion("RESPONDER_LOGIN_ID <>", value, "responderLoginId");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andResponderLoginIdGreaterThan(Long value) {
            addCriterion("RESPONDER_LOGIN_ID >", value, "responderLoginId");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andResponderLoginIdGreaterThanOrEqualTo(Long value) {
            addCriterion("RESPONDER_LOGIN_ID >=", value, "responderLoginId");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andResponderLoginIdLessThan(Long value) {
            addCriterion("RESPONDER_LOGIN_ID <", value, "responderLoginId");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andResponderLoginIdLessThanOrEqualTo(Long value) {
            addCriterion("RESPONDER_LOGIN_ID <=", value, "responderLoginId");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andResponderLoginIdIn(List<Long> values) {
            addCriterion("RESPONDER_LOGIN_ID in", values, "responderLoginId");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andResponderLoginIdNotIn(List<Long> values) {
            addCriterion("RESPONDER_LOGIN_ID not in", values, "responderLoginId");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andResponderLoginIdBetween(Long value1, Long value2) {
            addCriterion("RESPONDER_LOGIN_ID between", value1, value2,
                    "responderLoginId");
            return (Criteria) this;
        }

        /**
         * 対応者ログイン情報IDが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andResponderLoginIdNotBetween(Long value1, Long value2) {
            addCriterion("RESPONDER_LOGIN_ID not between", value1, value2,
                    "responderLoginId");
            return (Criteria) this;
        }
    }

    /**
     * Mapper XMLが条件式と値のバインド方法を判別するための情報を保持する。
     *
     * @version 1.0.0
     */
    public static class Criterion {
        /** 列名と比較演算子を含む条件式。 */
        private String condition;
        /** 比較値、候補リストまたは範囲の下限。 */
        private Object value;
        /** 範囲の上限。 */
        private Object secondValue;
        /** 値の指定が不要な条件かどうか。 */
        private boolean noValue;
        /** 単一の値と比較するかどうか。 */
        private boolean singleValue;
        /** 範囲を指定する条件かどうか。 */
        private boolean betweenValue;
        /** 候補リストと比較するかどうか。 */
        private boolean listValue;
        /** バインドに使う型ハンドラー名。 */
        private String typeHandler;

        /**
         * 列名と比較演算子を含む条件式を返す。
         *
         * @return 列名と比較演算子を含む条件式
         */
        public String getCondition() {
            return condition;
        }

        /**
         * 比較値、候補リストまたは範囲の下限を返す。
         *
         * @return 比較値、候補リストまたは範囲の下限
         */
        public Object getValue() {
            return value;
        }

        /**
         * 範囲の上限を返す。
         *
         * @return 範囲の上限
         */
        public Object getSecondValue() {
            return secondValue;
        }

        /**
         * 値の指定が不要な条件かどうかを返す。
         *
         * @return 値の指定が不要な条件かどうか
         */
        public boolean isNoValue() {
            return noValue;
        }

        /**
         * 単一の値と比較するかどうかを返す。
         *
         * @return 単一の値と比較するかどうか
         */
        public boolean isSingleValue() {
            return singleValue;
        }

        /**
         * 範囲を指定する条件かどうかを返す。
         *
         * @return 範囲を指定する条件かどうか
         */
        public boolean isBetweenValue() {
            return betweenValue;
        }

        /**
         * 候補リストと比較するかどうかを返す。
         *
         * @return 候補リストと比較するかどうか
         */
        public boolean isListValue() {
            return listValue;
        }

        /**
         * バインドに使う型ハンドラー名を返す。
         *
         * @return バインドに使う型ハンドラー名
         */
        public String getTypeHandler() {
            return typeHandler;
        }

        /**
         * 値を伴わない条件を初期化する。
         *
         * @param condition
         *     列名と比較演算子を含む条件式
         */
        protected Criterion(String condition) {
            super();
            this.condition = condition;
            this.typeHandler = null;
            this.noValue = true;
        }

        /**
         * 単一値またはリストの条件を初期化する。
         *
         * @param condition
         *     列名と比較演算子を含む条件式
         * @param value
         *     比較値、候補リストまたは範囲の下限
         * @param typeHandler
         *     バインドに使う型ハンドラー名
         */
        protected Criterion(String condition, Object value, String typeHandler) {
            super();
            this.condition = condition;
            this.value = value;
            this.typeHandler = typeHandler;
            if (value instanceof List<?>) {
                this.listValue = true;
            } else {
                this.singleValue = true;
            }
        }

        /**
         * 単一値またはリストの条件を初期化する。
         *
         * @param condition
         *     列名と比較演算子を含む条件式
         * @param value
         *     比較値、候補リストまたは範囲の下限
         */
        protected Criterion(String condition, Object value) {
            this(condition, value, null);
        }

        /**
         * 範囲条件を初期化する。
         *
         * @param condition
         *     列名と比較演算子を含む条件式
         * @param value
         *     比較値、候補リストまたは範囲の下限
         * @param secondValue
         *     範囲の上限
         * @param typeHandler
         *     バインドに使う型ハンドラー名
         */
        protected Criterion(String condition, Object value, Object secondValue,
                String typeHandler) {
            super();
            this.condition = condition;
            this.value = value;
            this.secondValue = secondValue;
            this.typeHandler = typeHandler;
            this.betweenValue = true;
        }

        /**
         * 範囲条件を初期化する。
         *
         * @param condition
         *     列名と比較演算子を含む条件式
         * @param value
         *     比較値、候補リストまたは範囲の下限
         * @param secondValue
         *     範囲の上限
         */
        protected Criterion(String condition, Object value, Object secondValue) {
            this(condition, value, secondValue, null);
        }
    }

    /**
     * 検索条件をメソッドチェーンで組み立てる。
     *
     * @version 1.0.0
     */
    public static class Criteria extends GeneratedCriteria {
        /**
         * 空の条件グループを作成する。
         */
        protected Criteria() {
            super();
        }
    }
}
