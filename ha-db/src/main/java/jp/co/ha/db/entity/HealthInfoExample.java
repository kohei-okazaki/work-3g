package jp.co.ha.db.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 健康情報の検索条件と並び順を保持する。
 *
 * @version 1.0.0
 */
public class HealthInfoExample extends BaseExample {

    /** ORDER BY句に使用する並び順。 */
    protected String orderByClause;
    /** 重複行を除くかどうか。 */
    protected boolean distinct;
    /** ORで結合する条件グループ。 */
    protected List<Criteria> oredCriteria;

    /**
     * 検索条件を未指定の状態で初期化する。
     */
    public HealthInfoExample() {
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
         * 健康情報IDがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqHealthInfoIdIsNull() {
            addCriterion("SEQ_HEALTH_INFO_ID is null");
            return (Criteria) this;
        }

        /**
         * 健康情報IDがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqHealthInfoIdIsNotNull() {
            addCriterion("SEQ_HEALTH_INFO_ID is not null");
            return (Criteria) this;
        }

        /**
         * 健康情報IDが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqHealthInfoIdEqualTo(Long value) {
            addCriterion("SEQ_HEALTH_INFO_ID =", value, "seqHealthInfoId");
            return (Criteria) this;
        }

        /**
         * 健康情報IDが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqHealthInfoIdNotEqualTo(Long value) {
            addCriterion("SEQ_HEALTH_INFO_ID <>", value, "seqHealthInfoId");
            return (Criteria) this;
        }

        /**
         * 健康情報IDが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqHealthInfoIdGreaterThan(Long value) {
            addCriterion("SEQ_HEALTH_INFO_ID >", value, "seqHealthInfoId");
            return (Criteria) this;
        }

        /**
         * 健康情報IDが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqHealthInfoIdGreaterThanOrEqualTo(Long value) {
            addCriterion("SEQ_HEALTH_INFO_ID >=", value, "seqHealthInfoId");
            return (Criteria) this;
        }

        /**
         * 健康情報IDが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqHealthInfoIdLessThan(Long value) {
            addCriterion("SEQ_HEALTH_INFO_ID <", value, "seqHealthInfoId");
            return (Criteria) this;
        }

        /**
         * 健康情報IDが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqHealthInfoIdLessThanOrEqualTo(Long value) {
            addCriterion("SEQ_HEALTH_INFO_ID <=", value, "seqHealthInfoId");
            return (Criteria) this;
        }

        /**
         * 健康情報IDが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqHealthInfoIdIn(List<Long> values) {
            addCriterion("SEQ_HEALTH_INFO_ID in", values, "seqHealthInfoId");
            return (Criteria) this;
        }

        /**
         * 健康情報IDが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqHealthInfoIdNotIn(List<Long> values) {
            addCriterion("SEQ_HEALTH_INFO_ID not in", values, "seqHealthInfoId");
            return (Criteria) this;
        }

        /**
         * 健康情報IDが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqHealthInfoIdBetween(Long value1, Long value2) {
            addCriterion("SEQ_HEALTH_INFO_ID between", value1, value2, "seqHealthInfoId");
            return (Criteria) this;
        }

        /**
         * 健康情報IDが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqHealthInfoIdNotBetween(Long value1, Long value2) {
            addCriterion("SEQ_HEALTH_INFO_ID not between", value1, value2,
                    "seqHealthInfoId");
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
         * 身長がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andHeightIsNull() {
            addCriterion("HEIGHT is null");
            return (Criteria) this;
        }

        /**
         * 身長がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andHeightIsNotNull() {
            addCriterion("HEIGHT is not null");
            return (Criteria) this;
        }

        /**
         * 身長が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHeightEqualTo(BigDecimal value) {
            addCriterion("HEIGHT =", value, "height");
            return (Criteria) this;
        }

        /**
         * 身長が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHeightNotEqualTo(BigDecimal value) {
            addCriterion("HEIGHT <>", value, "height");
            return (Criteria) this;
        }

        /**
         * 身長が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHeightGreaterThan(BigDecimal value) {
            addCriterion("HEIGHT >", value, "height");
            return (Criteria) this;
        }

        /**
         * 身長が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHeightGreaterThanOrEqualTo(BigDecimal value) {
            addCriterion("HEIGHT >=", value, "height");
            return (Criteria) this;
        }

        /**
         * 身長が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHeightLessThan(BigDecimal value) {
            addCriterion("HEIGHT <", value, "height");
            return (Criteria) this;
        }

        /**
         * 身長が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHeightLessThanOrEqualTo(BigDecimal value) {
            addCriterion("HEIGHT <=", value, "height");
            return (Criteria) this;
        }

        /**
         * 身長が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHeightIn(List<BigDecimal> values) {
            addCriterion("HEIGHT in", values, "height");
            return (Criteria) this;
        }

        /**
         * 身長が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHeightNotIn(List<BigDecimal> values) {
            addCriterion("HEIGHT not in", values, "height");
            return (Criteria) this;
        }

        /**
         * 身長が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHeightBetween(BigDecimal value1, BigDecimal value2) {
            addCriterion("HEIGHT between", value1, value2, "height");
            return (Criteria) this;
        }

        /**
         * 身長が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHeightNotBetween(BigDecimal value1, BigDecimal value2) {
            addCriterion("HEIGHT not between", value1, value2, "height");
            return (Criteria) this;
        }

        /**
         * 体重がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andWeightIsNull() {
            addCriterion("WEIGHT is null");
            return (Criteria) this;
        }

        /**
         * 体重がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andWeightIsNotNull() {
            addCriterion("WEIGHT is not null");
            return (Criteria) this;
        }

        /**
         * 体重が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andWeightEqualTo(BigDecimal value) {
            addCriterion("WEIGHT =", value, "weight");
            return (Criteria) this;
        }

        /**
         * 体重が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andWeightNotEqualTo(BigDecimal value) {
            addCriterion("WEIGHT <>", value, "weight");
            return (Criteria) this;
        }

        /**
         * 体重が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andWeightGreaterThan(BigDecimal value) {
            addCriterion("WEIGHT >", value, "weight");
            return (Criteria) this;
        }

        /**
         * 体重が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andWeightGreaterThanOrEqualTo(BigDecimal value) {
            addCriterion("WEIGHT >=", value, "weight");
            return (Criteria) this;
        }

        /**
         * 体重が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andWeightLessThan(BigDecimal value) {
            addCriterion("WEIGHT <", value, "weight");
            return (Criteria) this;
        }

        /**
         * 体重が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andWeightLessThanOrEqualTo(BigDecimal value) {
            addCriterion("WEIGHT <=", value, "weight");
            return (Criteria) this;
        }

        /**
         * 体重が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andWeightIn(List<BigDecimal> values) {
            addCriterion("WEIGHT in", values, "weight");
            return (Criteria) this;
        }

        /**
         * 体重が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andWeightNotIn(List<BigDecimal> values) {
            addCriterion("WEIGHT not in", values, "weight");
            return (Criteria) this;
        }

        /**
         * 体重が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andWeightBetween(BigDecimal value1, BigDecimal value2) {
            addCriterion("WEIGHT between", value1, value2, "weight");
            return (Criteria) this;
        }

        /**
         * 体重が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andWeightNotBetween(BigDecimal value1, BigDecimal value2) {
            addCriterion("WEIGHT not between", value1, value2, "weight");
            return (Criteria) this;
        }

        /**
         * BMIがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andBmiIsNull() {
            addCriterion("BMI is null");
            return (Criteria) this;
        }

        /**
         * BMIがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andBmiIsNotNull() {
            addCriterion("BMI is not null");
            return (Criteria) this;
        }

        /**
         * BMIが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andBmiEqualTo(BigDecimal value) {
            addCriterion("BMI =", value, "bmi");
            return (Criteria) this;
        }

        /**
         * BMIが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andBmiNotEqualTo(BigDecimal value) {
            addCriterion("BMI <>", value, "bmi");
            return (Criteria) this;
        }

        /**
         * BMIが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andBmiGreaterThan(BigDecimal value) {
            addCriterion("BMI >", value, "bmi");
            return (Criteria) this;
        }

        /**
         * BMIが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andBmiGreaterThanOrEqualTo(BigDecimal value) {
            addCriterion("BMI >=", value, "bmi");
            return (Criteria) this;
        }

        /**
         * BMIが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andBmiLessThan(BigDecimal value) {
            addCriterion("BMI <", value, "bmi");
            return (Criteria) this;
        }

        /**
         * BMIが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andBmiLessThanOrEqualTo(BigDecimal value) {
            addCriterion("BMI <=", value, "bmi");
            return (Criteria) this;
        }

        /**
         * BMIが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andBmiIn(List<BigDecimal> values) {
            addCriterion("BMI in", values, "bmi");
            return (Criteria) this;
        }

        /**
         * BMIが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andBmiNotIn(List<BigDecimal> values) {
            addCriterion("BMI not in", values, "bmi");
            return (Criteria) this;
        }

        /**
         * BMIが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andBmiBetween(BigDecimal value1, BigDecimal value2) {
            addCriterion("BMI between", value1, value2, "bmi");
            return (Criteria) this;
        }

        /**
         * BMIが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andBmiNotBetween(BigDecimal value1, BigDecimal value2) {
            addCriterion("BMI not between", value1, value2, "bmi");
            return (Criteria) this;
        }

        /**
         * 標準体重がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andStandardWeightIsNull() {
            addCriterion("STANDARD_WEIGHT is null");
            return (Criteria) this;
        }

        /**
         * 標準体重がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andStandardWeightIsNotNull() {
            addCriterion("STANDARD_WEIGHT is not null");
            return (Criteria) this;
        }

        /**
         * 標準体重が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andStandardWeightEqualTo(BigDecimal value) {
            addCriterion("STANDARD_WEIGHT =", value, "standardWeight");
            return (Criteria) this;
        }

        /**
         * 標準体重が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andStandardWeightNotEqualTo(BigDecimal value) {
            addCriterion("STANDARD_WEIGHT <>", value, "standardWeight");
            return (Criteria) this;
        }

        /**
         * 標準体重が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andStandardWeightGreaterThan(BigDecimal value) {
            addCriterion("STANDARD_WEIGHT >", value, "standardWeight");
            return (Criteria) this;
        }

        /**
         * 標準体重が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andStandardWeightGreaterThanOrEqualTo(BigDecimal value) {
            addCriterion("STANDARD_WEIGHT >=", value, "standardWeight");
            return (Criteria) this;
        }

        /**
         * 標準体重が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andStandardWeightLessThan(BigDecimal value) {
            addCriterion("STANDARD_WEIGHT <", value, "standardWeight");
            return (Criteria) this;
        }

        /**
         * 標準体重が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andStandardWeightLessThanOrEqualTo(BigDecimal value) {
            addCriterion("STANDARD_WEIGHT <=", value, "standardWeight");
            return (Criteria) this;
        }

        /**
         * 標準体重が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andStandardWeightIn(List<BigDecimal> values) {
            addCriterion("STANDARD_WEIGHT in", values, "standardWeight");
            return (Criteria) this;
        }

        /**
         * 標準体重が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andStandardWeightNotIn(List<BigDecimal> values) {
            addCriterion("STANDARD_WEIGHT not in", values, "standardWeight");
            return (Criteria) this;
        }

        /**
         * 標準体重が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andStandardWeightBetween(BigDecimal value1, BigDecimal value2) {
            addCriterion("STANDARD_WEIGHT between", value1, value2, "standardWeight");
            return (Criteria) this;
        }

        /**
         * 標準体重が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andStandardWeightNotBetween(BigDecimal value1,
                BigDecimal value2) {
            addCriterion("STANDARD_WEIGHT not between", value1, value2, "standardWeight");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andHealthInfoRegDateIsNull() {
            addCriterion("HEALTH_INFO_REG_DATE is null");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andHealthInfoRegDateIsNotNull() {
            addCriterion("HEALTH_INFO_REG_DATE is not null");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHealthInfoRegDateEqualTo(LocalDateTime value) {
            addCriterion("HEALTH_INFO_REG_DATE =", value, "healthInfoRegDate");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHealthInfoRegDateNotEqualTo(LocalDateTime value) {
            addCriterion("HEALTH_INFO_REG_DATE <>", value, "healthInfoRegDate");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHealthInfoRegDateGreaterThan(LocalDateTime value) {
            addCriterion("HEALTH_INFO_REG_DATE >", value, "healthInfoRegDate");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHealthInfoRegDateGreaterThanOrEqualTo(LocalDateTime value) {
            addCriterion("HEALTH_INFO_REG_DATE >=", value, "healthInfoRegDate");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHealthInfoRegDateLessThan(LocalDateTime value) {
            addCriterion("HEALTH_INFO_REG_DATE <", value, "healthInfoRegDate");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHealthInfoRegDateLessThanOrEqualTo(LocalDateTime value) {
            addCriterion("HEALTH_INFO_REG_DATE <=", value, "healthInfoRegDate");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHealthInfoRegDateIn(List<LocalDateTime> values) {
            addCriterion("HEALTH_INFO_REG_DATE in", values, "healthInfoRegDate");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHealthInfoRegDateNotIn(List<LocalDateTime> values) {
            addCriterion("HEALTH_INFO_REG_DATE not in", values, "healthInfoRegDate");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHealthInfoRegDateBetween(LocalDateTime value1,
                LocalDateTime value2) {
            addCriterion("HEALTH_INFO_REG_DATE between", value1, value2,
                    "healthInfoRegDate");
            return (Criteria) this;
        }

        /**
         * 健康情報登録日時が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andHealthInfoRegDateNotBetween(LocalDateTime value1,
                LocalDateTime value2) {
            addCriterion("HEALTH_INFO_REG_DATE not between", value1, value2,
                    "healthInfoRegDate");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqBmiRangeMtIdIsNull() {
            addCriterion("SEQ_BMI_RANGE_MT_ID is null");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqBmiRangeMtIdIsNotNull() {
            addCriterion("SEQ_BMI_RANGE_MT_ID is not null");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqBmiRangeMtIdEqualTo(Long value) {
            addCriterion("SEQ_BMI_RANGE_MT_ID =", value, "seqBmiRangeMtId");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqBmiRangeMtIdNotEqualTo(Long value) {
            addCriterion("SEQ_BMI_RANGE_MT_ID <>", value, "seqBmiRangeMtId");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqBmiRangeMtIdGreaterThan(Long value) {
            addCriterion("SEQ_BMI_RANGE_MT_ID >", value, "seqBmiRangeMtId");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqBmiRangeMtIdGreaterThanOrEqualTo(Long value) {
            addCriterion("SEQ_BMI_RANGE_MT_ID >=", value, "seqBmiRangeMtId");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqBmiRangeMtIdLessThan(Long value) {
            addCriterion("SEQ_BMI_RANGE_MT_ID <", value, "seqBmiRangeMtId");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqBmiRangeMtIdLessThanOrEqualTo(Long value) {
            addCriterion("SEQ_BMI_RANGE_MT_ID <=", value, "seqBmiRangeMtId");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqBmiRangeMtIdIn(List<Long> values) {
            addCriterion("SEQ_BMI_RANGE_MT_ID in", values, "seqBmiRangeMtId");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqBmiRangeMtIdNotIn(List<Long> values) {
            addCriterion("SEQ_BMI_RANGE_MT_ID not in", values, "seqBmiRangeMtId");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqBmiRangeMtIdBetween(Long value1, Long value2) {
            addCriterion("SEQ_BMI_RANGE_MT_ID between", value1, value2,
                    "seqBmiRangeMtId");
            return (Criteria) this;
        }

        /**
         * BMI範囲マスタIDが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqBmiRangeMtIdNotBetween(Long value1, Long value2) {
            addCriterion("SEQ_BMI_RANGE_MT_ID not between", value1, value2,
                    "seqBmiRangeMtId");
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
