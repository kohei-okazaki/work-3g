package jp.co.ha.db.condition;

import java.util.Locale;
import java.util.Set;
import java.util.StringJoiner;

/**
 * 一覧検索でバインドできないソート列と方向を SQL 生成時に制限する。<br>
 * Mapper XML がテーブルを指定し、呼び出し元が指定した式をそのまま展開しない。
 *
 * @version 1.0.0
 */
public enum SortColumns {

    /** API通信ログの並べ替えを許可する列。 */
    API_LOG("SEQ_API_LOG_ID", "TRANSACTION_ID", "API_NAME", "HTTP_METHOD", "URL", "BODY",
            "HTTP_STATUS", "DETAIL", "REQUEST_DATE", "RESPONSE_DATE", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    /** 健康情報の並べ替えを許可する列。 */
    HEALTH_INFO("SEQ_HEALTH_INFO_ID", "SEQ_USER_ID", "HEIGHT", "WEIGHT", "BMI", "STANDARD_WEIGHT",
            "HEALTH_INFO_REG_DATE", "SEQ_BMI_RANGE_MT_ID", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    /** 問い合わせ管理の並べ替えを許可する列。 */
    INQUIRY_MANAGEMENT("SEQ_INQUIRY_MNG_ID", "SEQ_USER_ID", "S3_KEY", "INQUIRY_STATUS", "INQUIRY_TYPE",
            "TITLE", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE", "RESPONDER_LOGIN_ID"),
    /** 問い合わせステータスマスタの並べ替えを許可する列。 */
    INQUIRY_STATUS_MT("INQUIRY_STATUS", "NAME", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    /** 問い合わせ種別マスタの並べ替えを許可する列。 */
    INQUIRY_TYPE_MT("INQUIRY_TYPE", "NAME", "DESCRIPTION", "DISP_FLAG", "DISP_ORDER",
            "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    /** お知らせ情報の並べ替えを許可する列。 */
    NEWS_INFO("SEQ_NEWS_INFO_ID", "S3_KEY", "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    /** 管理者メモの並べ替えを許可する列。 */
    ROOT_USER_NOTE_INFO("SEQ_ROOT_USER_NOTE_INFO_ID", "SEQ_ROOT_LOGIN_INFO_ID", "TITLE", "S3_KEY",
            "DELETE_FLAG", "REG_DATE", "UPDATE_DATE"),
    /** ダッシュボードユーザ情報の並べ替えを許可する列。 */
    DASHBOARD_USER_INFO("SEQ_USER_ID", "PASSWORD", "MAIL_ADDRESS", "DELETE_FLAG", "PASSWORD_EXPIRE", "REMARKS",
            "REG_DATE", "UPDATE_DATE", "GENDER_TYPE", "BIRTH_DATE");

    /** ページ内の同順位を解消する主キー列。 */
    private final String primaryKey;
    /** 主キー以外でソートに使用できる列。 */
    private final Set<String> columns;

    /**
     * テーブルごとに列名を固定する。
     *
     * @param primaryKey
     *     主キー列名
     * @param columns
     *     主キー以外の許可列名
     */
    SortColumns(String primaryKey, String... columns) {
        this.primaryKey = primaryKey;
        this.columns = Set.of(columns);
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
        case DASHBOARD_USER_INFO -> "U.";
        case INQUIRY_MANAGEMENT -> "IM.";
        default -> throw new IllegalStateException("結合検索の別名が未定義です");
        };
        return renderOrderBy(clause, prefix, paged);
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
