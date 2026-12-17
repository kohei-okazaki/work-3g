package jp.co.ha.db.entity;

import java.util.Locale;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Example の検索でバインドできない列・演算子・並び順を SQL 生成時に制限する。
 * Mapper XML がテーブルを指定し、呼び出し元が指定した式をそのまま展開しない。
 *
 * @version 1.0.0
 */
public enum ExampleSql {

    API_LOG("SEQ_API_LOG_ID", "TRANSACTION_ID", "API_NAME", "HTTP_METHOD", "URL", "BODY",
            "HTTP_STATUS", "DETAIL", "REQUEST_DATE", "RESPONSE_DATE", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    BMI_RANGE_MT("SEQ_BMI_RANGE_MT_ID", "RANGE_MIN", "RANGE_MAX", "OVER_WEIGHT_STATUS",
            "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    HEALTH_INFO("SEQ_HEALTH_INFO_ID", "SEQ_USER_ID", "HEIGHT", "WEIGHT", "BMI", "STANDARD_WEIGHT",
            "HEALTH_INFO_REG_DATE", "SEQ_BMI_RANGE_MT_ID", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    HEALTH_INFO_FILE_SETTING("SEQ_USER_ID", "HEADER_FLAG", "FOOTER_FLAG", "MASK_FLAG",
            "ENCLOSURE_CHAR_FLAG", "REG_DATE", "UPDATE_DATE"),
    INQUIRY_MANAGEMENT("SEQ_INQUIRY_MNG_ID", "SEQ_USER_ID", "S3_KEY", "INQUIRY_STATUS", "INQUIRY_TYPE",
            "TITLE", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE", "RESPONDER_LOGIN_ID"),
    INQUIRY_STATUS_MT("INQUIRY_STATUS", "NAME", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    INQUIRY_TYPE_MT("INQUIRY_TYPE", "NAME", "DESCRIPTION", "DISP_FLAG", "DISP_ORDER",
            "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    NEWS_INFO("SEQ_NEWS_INFO_ID", "S3_KEY", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    ROOT_LOGIN_INFO("SEQ_ROOT_LOGIN_INFO_ID", "PASSWORD", "PASSWORD_EXPIRE", "SEQ_ROOT_USER_ROLE_MNG_MT_ID",
            "REMARKS", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    ROOT_ROLE_MT("SEQ_ROOT_ROLE_MT_ID", "ROLE", "ROLE_NAME", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    ROOT_USER_NOTE_INFO("SEQ_ROOT_USER_NOTE_INFO_ID", "SEQ_ROOT_LOGIN_INFO_ID", "TITLE", "S3_KEY",
            "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    ROOT_USER_ROLE_DETAIL_MT("SEQ_ROOT_USER_ROLE_DETAIL_MT_ID", "SEQ_ROOT_USER_ROLE_MNG_MT_ID",
            "SEQ_ROOT_ROLE_MT_ID", "REG_DATE", "UPDATE_DATE"),
    ROOT_USER_ROLE_MNG_MT("SEQ_ROOT_USER_ROLE_MNG_MT_ID", "UPDATE_DATE", "REG_DATE"),
    USER("SEQ_USER_ID", "PASSWORD", "MAIL_ADDRESS", "DELETE_FLAG", "PASSWORD_EXPIRE", "REMARKS",
            "API_KEY", "REG_DATE", "UPDATE_DATE", "GENDER_TYPE", "BIRTH_DATE"),
    USER_HEALTH_GOAL("SEQ_HEALTH_GOAL_ID", "SEQ_USER_ID", "WEIGHT", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    USER_RECOVERY_TOKEN("SEQ_USER_RECOVERY_TOKEN_ID", "SEQ_USER_ID", "TOKEN", "TOKEN_CREATE_DATE",
            "DELETE_FLAG", "REG_DATE", "UPDATE_DATE");

    /** 各 Example の addCriterion が使用する演算子。 */
    private static final Set<String> OPERATORS = Set.of("=", "<>", "<", "<=", ">", ">=", "is null",
            "is not null", "like", "not like", "in", "not in", "between", "not between");

    /** ページ内の同順位を解消する主キー列。 */
    private final String primaryKey;
    /** 主キー以外で対象テーブルの Example に使用できる列。 */
    private final Set<String> columns;

    /**
     * テーブルごとに列名を固定する。
     *
     * @param primaryKey
     *     主キー列名
     * @param columns
     *     主キー以外の許可列名
     */
    ExampleSql(String primaryKey, String... columns) {
        this.primaryKey = primaryKey;
        this.columns = Set.of(columns);
    }

    /**
     * 主キーとその他の許可列を照合する。
     *
     * @param column
     *     検査する列名
     * @return 対象テーブルに定義した列の場合はtrue
     */
    private boolean isColumn(String column) {
        return primaryKey.equals(column) || columns.contains(column);
    }

    /**
     * 比較値を含まない条件式だけを許可する。
     *
     * @param condition
     *     Criterion の列名と演算子
     * @return 検証済みの条件式
     * @throws IllegalArgumentException
     *     未定義の列・演算子を含む場合
     */
    public String condition(String condition) {
        int separator = condition == null ? -1 : condition.indexOf(' ');
        if (separator < 1 || !isColumn(condition.substring(0, separator))
                || !OPERATORS.contains(condition.substring(separator + 1))) {
            throw new IllegalArgumentException("検索条件に使用できない列または演算子です");
        }
        return condition;
    }

    /**
     * 単表の並び順を検証する。
     *
     * @param clause
     *     カンマ区切りの列名と方向
     * @return 検証済みの並び順
     */
    public String orderBy(String clause) {
        return orderBy(clause, false);
    }

    /**
     * ページ検索では同順位の行を主キーで並べる。
     *
     * @param clause
     *     カンマ区切りの列名と方向
     * @param paged
     *     ページ指定がある場合はtrue
     * @return 検証済みの並び順
     */
    public String orderBy(String clause, boolean paged) {
        return renderOrderBy(clause, "", paged);
    }

    /**
     * 結合検索では主テーブルの別名を固定し、同名列を区別する。
     *
     * @param clause
     *     別名付きまたは列名のみの並び順
     * @param paged
     *     ページ指定がある場合はtrue
     * @return 主テーブルの別名を付けた並び順
     * @throws IllegalStateException
     *     結合検索の別名が未定義の場合
     */
    public String joinedOrderBy(String clause, boolean paged) {
        String prefix = switch (this) {
        case HEALTH_INFO -> "HI.";
        case USER -> "U.";
        case INQUIRY_MANAGEMENT -> "IM.";
        default -> throw new IllegalStateException("結合検索の別名が未定義です");
        };
        return renderOrderBy(clause, prefix, paged);
    }

    /**
     * すべてのソートキーを検証し、指定順に並べる。
     *
     * @param clause
     *     カンマ区切りの並び順
     * @param prefix
     *     SQL で定義したテーブル別名とピリオド、単表は空文字
     * @param paged
     *     ページ指定がある場合はtrue
     * @return 検証済みの列と方向
     * @throws IllegalArgumentException
     *     列または方向が許可されていない場合
     */
    private String renderOrderBy(String clause, String prefix, boolean paged) {
        if (paged && (clause == null || clause.isEmpty())) {
            return prefix + primaryKey + " ASC";
        }
        boolean hasPrimaryKey = false;
        String direction = "ASC";
        StringJoiner result = new StringJoiner(", ");
        for (String key : clause.toUpperCase(Locale.ROOT).split(",", -1)) {
            String[] parts = key.strip().split("\\s+");
            String column = parts[0].startsWith(prefix) ? parts[0].substring(prefix.length()) : parts[0];
            if (parts.length != 2 || !isColumn(column)
                    || !("ASC".equals(parts[1]) || "DESC".equals(parts[1]))) {
                throw new IllegalArgumentException("並び順に使用できない列または方向です");
            }
            hasPrimaryKey |= column.equals(primaryKey);
            direction = parts[1];
            result.add(prefix + column + " " + direction);
        }
        if (paged && !hasPrimaryKey) {
            result.add(prefix + primaryKey + " " + direction);
        }
        return result.toString();
    }
}
