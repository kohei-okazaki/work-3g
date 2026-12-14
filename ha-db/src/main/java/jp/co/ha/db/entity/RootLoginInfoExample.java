package jp.co.ha.db.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 管理者ログイン情報の検索条件と並び順を保持する。
 *
 * @version 1.0.0
 */
public class RootLoginInfoExample extends BaseExample {

    /** ORDER BY句に使用する並び順。 */
    protected String orderByClause;
    /** 重複行を除くかどうか。 */
    protected boolean distinct;
    /** ORで結合する条件グループ。 */
    protected List<Criteria> oredCriteria;

    /**
     * 検索条件を未指定の状態で初期化する。
     */
    public RootLoginInfoExample() {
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
         * 管理者サイトユーザログイン情報IDがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqRootLoginInfoIdIsNull() {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID is null");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザログイン情報IDがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqRootLoginInfoIdIsNotNull() {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID is not null");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザログイン情報IDが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootLoginInfoIdEqualTo(Long value) {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID =", value, "seqRootLoginInfoId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザログイン情報IDが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootLoginInfoIdNotEqualTo(Long value) {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID <>", value, "seqRootLoginInfoId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザログイン情報IDが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootLoginInfoIdGreaterThan(Long value) {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID >", value, "seqRootLoginInfoId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザログイン情報IDが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootLoginInfoIdGreaterThanOrEqualTo(Long value) {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID >=", value, "seqRootLoginInfoId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザログイン情報IDが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootLoginInfoIdLessThan(Long value) {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID <", value, "seqRootLoginInfoId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザログイン情報IDが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootLoginInfoIdLessThanOrEqualTo(Long value) {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID <=", value, "seqRootLoginInfoId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザログイン情報IDが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootLoginInfoIdIn(List<Long> values) {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID in", values, "seqRootLoginInfoId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザログイン情報IDが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootLoginInfoIdNotIn(List<Long> values) {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID not in", values, "seqRootLoginInfoId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザログイン情報IDが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootLoginInfoIdBetween(Long value1, Long value2) {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID between", value1, value2,
                    "seqRootLoginInfoId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザログイン情報IDが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootLoginInfoIdNotBetween(Long value1, Long value2) {
            addCriterion("SEQ_ROOT_LOGIN_INFO_ID not between", value1, value2,
                    "seqRootLoginInfoId");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andPasswordIsNull() {
            addCriterion("PASSWORD is null");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andPasswordIsNotNull() {
            addCriterion("PASSWORD is not null");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordEqualTo(String value) {
            addCriterion("PASSWORD =", value, "password");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordNotEqualTo(String value) {
            addCriterion("PASSWORD <>", value, "password");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordGreaterThan(String value) {
            addCriterion("PASSWORD >", value, "password");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordGreaterThanOrEqualTo(String value) {
            addCriterion("PASSWORD >=", value, "password");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordLessThan(String value) {
            addCriterion("PASSWORD <", value, "password");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordLessThanOrEqualTo(String value) {
            addCriterion("PASSWORD <=", value, "password");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュがパターンに一致するという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordLike(String value) {
            addCriterion("PASSWORD like", value, "password");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュがパターンに一致しないという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordNotLike(String value) {
            addCriterion("PASSWORD not like", value, "password");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordIn(List<String> values) {
            addCriterion("PASSWORD in", values, "password");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordNotIn(List<String> values) {
            addCriterion("PASSWORD not in", values, "password");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordBetween(String value1, String value2) {
            addCriterion("PASSWORD between", value1, value2, "password");
            return (Criteria) this;
        }

        /**
         * パスワードハッシュが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordNotBetween(String value1, String value2) {
            addCriterion("PASSWORD not between", value1, value2, "password");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andPasswordExpireIsNull() {
            addCriterion("PASSWORD_EXPIRE is null");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andPasswordExpireIsNotNull() {
            addCriterion("PASSWORD_EXPIRE is not null");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordExpireEqualTo(LocalDate value) {
            addCriterion("PASSWORD_EXPIRE =", value, "passwordExpire");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordExpireNotEqualTo(LocalDate value) {
            addCriterion("PASSWORD_EXPIRE <>", value, "passwordExpire");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordExpireGreaterThan(LocalDate value) {
            addCriterion("PASSWORD_EXPIRE >", value, "passwordExpire");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordExpireGreaterThanOrEqualTo(LocalDate value) {
            addCriterion("PASSWORD_EXPIRE >=", value, "passwordExpire");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordExpireLessThan(LocalDate value) {
            addCriterion("PASSWORD_EXPIRE <", value, "passwordExpire");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordExpireLessThanOrEqualTo(LocalDate value) {
            addCriterion("PASSWORD_EXPIRE <=", value, "passwordExpire");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordExpireIn(List<LocalDate> values) {
            addCriterion("PASSWORD_EXPIRE in", values, "passwordExpire");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordExpireNotIn(List<LocalDate> values) {
            addCriterion("PASSWORD_EXPIRE not in", values, "passwordExpire");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordExpireBetween(LocalDate value1, LocalDate value2) {
            addCriterion("PASSWORD_EXPIRE between", value1, value2, "passwordExpire");
            return (Criteria) this;
        }

        /**
         * パスワード有効期限が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andPasswordExpireNotBetween(LocalDate value1, LocalDate value2) {
            addCriterion("PASSWORD_EXPIRE not between", value1, value2, "passwordExpire");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDがNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqRootUserRoleMngMtIdIsNull() {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID is null");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDがNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andSeqRootUserRoleMngMtIdIsNotNull() {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID is not null");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDが指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootUserRoleMngMtIdEqualTo(Long value) {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID =", value,
                    "seqRootUserRoleMngMtId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDが指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootUserRoleMngMtIdNotEqualTo(Long value) {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID <>", value,
                    "seqRootUserRoleMngMtId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDが指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootUserRoleMngMtIdGreaterThan(Long value) {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID >", value,
                    "seqRootUserRoleMngMtId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDが指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootUserRoleMngMtIdGreaterThanOrEqualTo(Long value) {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID >=", value,
                    "seqRootUserRoleMngMtId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDが指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootUserRoleMngMtIdLessThan(Long value) {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID <", value,
                    "seqRootUserRoleMngMtId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDが指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootUserRoleMngMtIdLessThanOrEqualTo(Long value) {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID <=", value,
                    "seqRootUserRoleMngMtId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDが候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootUserRoleMngMtIdIn(List<Long> values) {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID in", values,
                    "seqRootUserRoleMngMtId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDが候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootUserRoleMngMtIdNotIn(List<Long> values) {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID not in", values,
                    "seqRootUserRoleMngMtId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDが指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootUserRoleMngMtIdBetween(Long value1, Long value2) {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID between", value1, value2,
                    "seqRootUserRoleMngMtId");
            return (Criteria) this;
        }

        /**
         * 管理者サイトユーザ権限管理マスタIDが指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andSeqRootUserRoleMngMtIdNotBetween(Long value1, Long value2) {
            addCriterion("SEQ_ROOT_USER_ROLE_MNG_MT_ID not between", value1, value2,
                    "seqRootUserRoleMngMtId");
            return (Criteria) this;
        }

        /**
         * 備考がNULLという条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andRemarksIsNull() {
            addCriterion("REMARKS is null");
            return (Criteria) this;
        }

        /**
         * 備考がNULL以外という条件を加える。
         *
         * @return 条件を追加したグループ
         */
        public Criteria andRemarksIsNotNull() {
            addCriterion("REMARKS is not null");
            return (Criteria) this;
        }

        /**
         * 備考が指定値と等しいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksEqualTo(String value) {
            addCriterion("REMARKS =", value, "remarks");
            return (Criteria) this;
        }

        /**
         * 備考が指定値と異なるという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksNotEqualTo(String value) {
            addCriterion("REMARKS <>", value, "remarks");
            return (Criteria) this;
        }

        /**
         * 備考が指定値より大きいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksGreaterThan(String value) {
            addCriterion("REMARKS >", value, "remarks");
            return (Criteria) this;
        }

        /**
         * 備考が指定値以上という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksGreaterThanOrEqualTo(String value) {
            addCriterion("REMARKS >=", value, "remarks");
            return (Criteria) this;
        }

        /**
         * 備考が指定値より小さいという条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksLessThan(String value) {
            addCriterion("REMARKS <", value, "remarks");
            return (Criteria) this;
        }

        /**
         * 備考が指定値以下という条件を加える。
         *
         * @param value
         *     比較値
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksLessThanOrEqualTo(String value) {
            addCriterion("REMARKS <=", value, "remarks");
            return (Criteria) this;
        }

        /**
         * 備考がパターンに一致するという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksLike(String value) {
            addCriterion("REMARKS like", value, "remarks");
            return (Criteria) this;
        }

        /**
         * 備考がパターンに一致しないという条件を加える。
         *
         * @param value
         *     比較パターン
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksNotLike(String value) {
            addCriterion("REMARKS not like", value, "remarks");
            return (Criteria) this;
        }

        /**
         * 備考が候補に含まれるという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksIn(List<String> values) {
            addCriterion("REMARKS in", values, "remarks");
            return (Criteria) this;
        }

        /**
         * 備考が候補に含まれないという条件を加える。
         *
         * @param values
         *     比較候補の一覧
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksNotIn(List<String> values) {
            addCriterion("REMARKS not in", values, "remarks");
            return (Criteria) this;
        }

        /**
         * 備考が指定範囲内という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksBetween(String value1, String value2) {
            addCriterion("REMARKS between", value1, value2, "remarks");
            return (Criteria) this;
        }

        /**
         * 備考が指定範囲外という条件を加える。
         *
         * @param value1
         *     下限（含む）
         * @param value2
         *     上限（含む）
         * @return 条件を追加したグループ
         * @throws RuntimeException
         *     比較値にnullを指定した場合
         */
        public Criteria andRemarksNotBetween(String value1, String value2) {
            addCriterion("REMARKS not between", value1, value2, "remarks");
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
