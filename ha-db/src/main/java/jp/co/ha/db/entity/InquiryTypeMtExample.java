package jp.co.ha.db.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 問い合わせ種別マスタの検索条件と並び順を保持する。
 *
 * @version 1.0.0
 */
public class InquiryTypeMtExample extends BaseExample {
    /** ORDER BY句に使用する並び順。 */
    protected String orderByClause;
    /** 重複行を除くかどうか。 */
    protected boolean distinct;
    /** ORで結合する条件グループ。 */
    protected List<Criteria> oredCriteria;

    /**
     * 検索条件を未指定の状態で初期化する。
     */
    public InquiryTypeMtExample() {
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
         * 名前がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andNameIsNull() {
            addCriterion("NAME is null");
            return (Criteria) this;
        }

        /**
         * 名前がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andNameIsNotNull() {
            addCriterion("NAME is not null");
            return (Criteria) this;
        }

        /**
         * 名前が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameEqualTo(String value) {
            addCriterion("NAME =", value, "name");
            return (Criteria) this;
        }

        /**
         * 名前が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameNotEqualTo(String value) {
            addCriterion("NAME <>", value, "name");
            return (Criteria) this;
        }

        /**
         * 名前が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameGreaterThan(String value) {
            addCriterion("NAME >", value, "name");
            return (Criteria) this;
        }

        /**
         * 名前が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameGreaterThanOrEqualTo(String value) {
            addCriterion("NAME >=", value, "name");
            return (Criteria) this;
        }

        /**
         * 名前が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameLessThan(String value) {
            addCriterion("NAME <", value, "name");
            return (Criteria) this;
        }

        /**
         * 名前が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameLessThanOrEqualTo(String value) {
            addCriterion("NAME <=", value, "name");
            return (Criteria) this;
        }

        /**
         * 名前がパターンに一致するという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameLike(String value) {
            addCriterion("NAME like", value, "name");
            return (Criteria) this;
        }

        /**
         * 名前がパターンに一致しないという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameNotLike(String value) {
            addCriterion("NAME not like", value, "name");
            return (Criteria) this;
        }

        /**
         * 名前が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameIn(List<String> values) {
            addCriterion("NAME in", values, "name");
            return (Criteria) this;
        }

        /**
         * 名前が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameNotIn(List<String> values) {
            addCriterion("NAME not in", values, "name");
            return (Criteria) this;
        }

        /**
         * 名前が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameBetween(String value1, String value2) {
            addCriterion("NAME between", value1, value2, "name");
            return (Criteria) this;
        }

        /**
         * 名前が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andNameNotBetween(String value1, String value2) {
            addCriterion("NAME not between", value1, value2, "name");
            return (Criteria) this;
        }

        /**
         * 補足説明がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andDescriptionIsNull() {
            addCriterion("DESCRIPTION is null");
            return (Criteria) this;
        }

        /**
         * 補足説明がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andDescriptionIsNotNull() {
            addCriterion("DESCRIPTION is not null");
            return (Criteria) this;
        }

        /**
         * 補足説明が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionEqualTo(String value) {
            addCriterion("DESCRIPTION =", value, "description");
            return (Criteria) this;
        }

        /**
         * 補足説明が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionNotEqualTo(String value) {
            addCriterion("DESCRIPTION <>", value, "description");
            return (Criteria) this;
        }

        /**
         * 補足説明が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionGreaterThan(String value) {
            addCriterion("DESCRIPTION >", value, "description");
            return (Criteria) this;
        }

        /**
         * 補足説明が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionGreaterThanOrEqualTo(String value) {
            addCriterion("DESCRIPTION >=", value, "description");
            return (Criteria) this;
        }

        /**
         * 補足説明が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionLessThan(String value) {
            addCriterion("DESCRIPTION <", value, "description");
            return (Criteria) this;
        }

        /**
         * 補足説明が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionLessThanOrEqualTo(String value) {
            addCriterion("DESCRIPTION <=", value, "description");
            return (Criteria) this;
        }

        /**
         * 補足説明がパターンに一致するという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionLike(String value) {
            addCriterion("DESCRIPTION like", value, "description");
            return (Criteria) this;
        }

        /**
         * 補足説明がパターンに一致しないという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionNotLike(String value) {
            addCriterion("DESCRIPTION not like", value, "description");
            return (Criteria) this;
        }

        /**
         * 補足説明が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionIn(List<String> values) {
            addCriterion("DESCRIPTION in", values, "description");
            return (Criteria) this;
        }

        /**
         * 補足説明が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionNotIn(List<String> values) {
            addCriterion("DESCRIPTION not in", values, "description");
            return (Criteria) this;
        }

        /**
         * 補足説明が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionBetween(String value1, String value2) {
            addCriterion("DESCRIPTION between", value1, value2, "description");
            return (Criteria) this;
        }

        /**
         * 補足説明が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDescriptionNotBetween(String value1, String value2) {
            addCriterion("DESCRIPTION not between", value1, value2, "description");
            return (Criteria) this;
        }

        /**
         * 表示フラグがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andDispFlagIsNull() {
            addCriterion("DISP_FLAG is null");
            return (Criteria) this;
        }

        /**
         * 表示フラグがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andDispFlagIsNotNull() {
            addCriterion("DISP_FLAG is not null");
            return (Criteria) this;
        }

        /**
         * 表示フラグが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispFlagEqualTo(Boolean value) {
            addCriterion("DISP_FLAG =", value, "dispFlag");
            return (Criteria) this;
        }

        /**
         * 表示フラグが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispFlagNotEqualTo(Boolean value) {
            addCriterion("DISP_FLAG <>", value, "dispFlag");
            return (Criteria) this;
        }

        /**
         * 表示フラグが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispFlagGreaterThan(Boolean value) {
            addCriterion("DISP_FLAG >", value, "dispFlag");
            return (Criteria) this;
        }

        /**
         * 表示フラグが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispFlagGreaterThanOrEqualTo(Boolean value) {
            addCriterion("DISP_FLAG >=", value, "dispFlag");
            return (Criteria) this;
        }

        /**
         * 表示フラグが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispFlagLessThan(Boolean value) {
            addCriterion("DISP_FLAG <", value, "dispFlag");
            return (Criteria) this;
        }

        /**
         * 表示フラグが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispFlagLessThanOrEqualTo(Boolean value) {
            addCriterion("DISP_FLAG <=", value, "dispFlag");
            return (Criteria) this;
        }

        /**
         * 表示フラグが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispFlagIn(List<Boolean> values) {
            addCriterion("DISP_FLAG in", values, "dispFlag");
            return (Criteria) this;
        }

        /**
         * 表示フラグが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispFlagNotIn(List<Boolean> values) {
            addCriterion("DISP_FLAG not in", values, "dispFlag");
            return (Criteria) this;
        }

        /**
         * 表示フラグが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispFlagBetween(Boolean value1, Boolean value2) {
            addCriterion("DISP_FLAG between", value1, value2, "dispFlag");
            return (Criteria) this;
        }

        /**
         * 表示フラグが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispFlagNotBetween(Boolean value1, Boolean value2) {
            addCriterion("DISP_FLAG not between", value1, value2, "dispFlag");
            return (Criteria) this;
        }

        /**
         * 表示順がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andDispOrderIsNull() {
            addCriterion("DISP_ORDER is null");
            return (Criteria) this;
        }

        /**
         * 表示順がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andDispOrderIsNotNull() {
            addCriterion("DISP_ORDER is not null");
            return (Criteria) this;
        }

        /**
         * 表示順が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispOrderEqualTo(Integer value) {
            addCriterion("DISP_ORDER =", value, "dispOrder");
            return (Criteria) this;
        }

        /**
         * 表示順が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispOrderNotEqualTo(Integer value) {
            addCriterion("DISP_ORDER <>", value, "dispOrder");
            return (Criteria) this;
        }

        /**
         * 表示順が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispOrderGreaterThan(Integer value) {
            addCriterion("DISP_ORDER >", value, "dispOrder");
            return (Criteria) this;
        }

        /**
         * 表示順が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispOrderGreaterThanOrEqualTo(Integer value) {
            addCriterion("DISP_ORDER >=", value, "dispOrder");
            return (Criteria) this;
        }

        /**
         * 表示順が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispOrderLessThan(Integer value) {
            addCriterion("DISP_ORDER <", value, "dispOrder");
            return (Criteria) this;
        }

        /**
         * 表示順が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispOrderLessThanOrEqualTo(Integer value) {
            addCriterion("DISP_ORDER <=", value, "dispOrder");
            return (Criteria) this;
        }

        /**
         * 表示順が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispOrderIn(List<Integer> values) {
            addCriterion("DISP_ORDER in", values, "dispOrder");
            return (Criteria) this;
        }

        /**
         * 表示順が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispOrderNotIn(List<Integer> values) {
            addCriterion("DISP_ORDER not in", values, "dispOrder");
            return (Criteria) this;
        }

        /**
         * 表示順が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispOrderBetween(Integer value1, Integer value2) {
            addCriterion("DISP_ORDER between", value1, value2, "dispOrder");
            return (Criteria) this;
        }

        /**
         * 表示順が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andDispOrderNotBetween(Integer value1, Integer value2) {
            addCriterion("DISP_ORDER not between", value1, value2, "dispOrder");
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
