package jp.co.ha.db.entity.custom;

import java.io.Serializable;
import java.time.LocalDate;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;

/**
 * 月次グラフに表示する健康情報またはユーザの日別登録件数を保持する。
 *
 * @version 1.0.0
 */
@Entity
public class CompositeMonthlyRegData implements Serializable {

    /** Javaの直列化形式の互換性を判定するためのバージョン識別子。 */
    @Ignore
    private static final long serialVersionUID = -5290848974397984465L;

    /** 登録件数 */
    private Integer count;
    /** 登録日 */
    private LocalDate date;

    /**
     * 登録件数を返す
     *
     * @return 集計対象日に登録されたレコードの件数
     */
    public Integer getCount() {
        return count;
    }

    /**
     * 登録件数を設定する
     *
     * @param count
     *     登録件数
     */
    public void setCount(Integer count) {
        this.count = count;
    }

    /**
     * 登録日を返す
     *
     * @return 登録件数を集計した日付
     */
    public LocalDate getDate() {
        return date;
    }

    /**
     * 登録日を設定する
     *
     * @param date
     *     登録日
     */
    public void setDate(LocalDate date) {
        this.date = date;
    }

}
