package jp.co.ha.db.dto;

import java.io.Serializable;
import java.time.LocalDate;

import jp.co.ha.common.db.annotation.Entity;

/**
 * 月次グラフに表示する日別登録件数。
 *
 * @param count
 *     登録件数
 * @param date
 *     登録日
 * @version 1.0.0
 */
@Entity
public record CompositeMonthlyRegData(
        Integer count,
        LocalDate date) implements Serializable {
}
