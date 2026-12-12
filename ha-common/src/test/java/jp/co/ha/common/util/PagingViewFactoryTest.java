package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * ページングの境界条件と、取得対象ページに対応する表示情報を確認する。
 *
 * @version 1.0.0
 */
public class PagingViewFactoryTest {

    /** ページ番号を付加した遷移先URLの検証に使用するパス。 */
    private static final String PATH = "/news/list?page";

    /**
     * 件数とページサイズの境界や範囲外ページで、表示範囲と各遷移先ページの情報を確認する。
     *
     * @param count
     *     検索結果の総件数
     * @param size
     *     1ページに表示する件数
     * @param page
     *     0から始まる表示対象ページ番号
     * @param totalPages
     *     期待する総ページ数
     * @param from
     *     期待する表示範囲の先頭位置
     * @param to
     *     期待する表示範囲の末尾位置
     * @param hasPrevious
     *     前のページに移動できるときに{@code true}
     * @param hasNext
     *     次のページに移動できるときに{@code true}
     * @param lastPage
     *     末尾へのリンクに設定されるページ番号の期待値
     * @param previousPage
     *     前へのリンクに設定されるページ番号の期待値
     * @param nextPage
     *     次へのリンクに設定されるページ番号の期待値
     */
    @ParameterizedTest(name = "count={0}, size={1}, page={2}")
    @CsvSource({
            "0, 10, 0, 0, 0, 0, false, false, 0, 0, 0",
            "1, 10, 0, 1, 1, 1, false, false, 0, 0, 0",
            "10, 10, 0, 1, 1, 10, false, false, 0, 0, 0",
            "11, 10, 0, 2, 1, 10, false, true, 1, 0, 1",
            "20, 10, 0, 2, 1, 10, false, true, 1, 0, 1",
            "20, 10, 1, 2, 11, 20, true, false, 1, 0, 1",
            "21, 10, 1, 3, 11, 20, true, true, 2, 0, 2",
            "21, 10, 2, 3, 21, 21, true, false, 2, 1, 2",
            "30, 10, 1, 3, 11, 20, true, true, 2, 0, 2",
            "25, 5, 4, 5, 21, 25, true, false, 4, 3, 4",
            "26, 5, 4, 6, 21, 25, true, true, 5, 3, 5",
            "41, 20, 2, 3, 41, 41, true, false, 2, 1, 2",
            "20, 10, 2, 2, 0, 0, true, false, 1, 1, 1",
            "21, 10, 3, 3, 0, 0, true, false, 2, 2, 2",
            "23, 10, 5, 3, 0, 0, true, false, 2, 2, 2",
            "0, 10, 5, 0, 0, 0, false, false, 0, 0, 0"
    })
    void returnsConsistentPageInformation(long count, int size, int page,
            long totalPages, long from, long to, boolean hasPrevious, boolean hasNext,
            long lastPage, long previousPage, long nextPage) {

        PagingView paging = PagingViewFactory.getPageView(PageRequest.of(page, size),
                PATH, count);

        assertAll(
                () -> assertEquals(count, paging.getTotalRecordNum()),
                () -> assertEquals(totalPages, paging.getTotalPage()),
                () -> assertEquals(page, paging.getCurrentPageNum()),
                () -> assertEquals(size, paging.getRecordPerPage()),
                () -> assertEquals(from, paging.getFromRecordNum()),
                () -> assertEquals(to, paging.getToRecordNum()),
                () -> assertEquals(hasPrevious, paging.isCanGoFirst()),
                () -> assertEquals(hasPrevious, paging.isCanGoPrevious()),
                () -> assertEquals(hasNext, paging.isCanGoNext()),
                () -> assertEquals(hasNext, paging.isCanGoLast()),
                () -> assertEquals(PATH + "=0", paging.getFirstHref()),
                () -> assertEquals(PATH + "=" + lastPage, paging.getLastHref()),
                () -> assertEquals(PATH + "=" + previousPage, paging.getPreviousHref()),
                () -> assertEquals(PATH + "=" + nextPage, paging.getNextHref()));
    }

    /**
     * 表示範囲とページ数が整数の上限を超えても値を保持できることを確認する。
     */
    @Test
    void keepsRecordPositionsBeyondIntegerRange() {
        PagingView paging = PagingViewFactory.getPageView(
                PageRequest.of(Integer.MAX_VALUE, 2), PATH, 4_294_967_296L);

        assertAll(
                () -> assertEquals(4_294_967_295L, paging.getFromRecordNum()),
                () -> assertEquals(4_294_967_296L, paging.getToRecordNum()),
                () -> assertEquals(2_147_483_648L, paging.getTotalPage()),
                () -> assertEquals(PATH + "=2147483647", paging.getLastHref()),
                () -> assertEquals(PATH + "=2147483647", paging.getNextHref()),
                () -> assertTrue(paging.isCanGoPrevious()),
                () -> assertFalse(paging.isCanGoNext()));
    }

    /**
     * 総件数が{@code long}の最大値でも、ページ数の切り上げで桁あふれしないことを確認する。
     */
    @Test
    void calculatesPageCountWithoutOverflowingLargeTotals() {
        PagingView paging = PagingViewFactory.getPageView(PageRequest.of(0, 10),
                PATH, Long.MAX_VALUE);

        assertAll(
                () -> assertEquals(922_337_203_685_477_581L, paging.getTotalPage()),
                () -> assertEquals(PATH + "=922337203685477580", paging.getLastHref()),
                () -> assertEquals(1L, paging.getFromRecordNum()),
                () -> assertEquals(10L, paging.getToRecordNum()),
                () -> assertTrue(paging.isCanGoNext()));
    }

    /**
     * 負数の総件数が入力エラーになることを確認する。
     */
    @Test
    void rejectsNegativeRecordCounts() {
        assertThrows(IllegalArgumentException.class, () -> PagingViewFactory
                .getPageView(PageRequest.of(0, 10), PATH, -1));
    }

    /**
     * ページ分割されていない検索条件を拒否することを確認する。
     */
    @Test
    void rejectsUnpagedRequests() {
        assertThrows(IllegalArgumentException.class, () -> PagingViewFactory
                .getPageView(Pageable.unpaged(), PATH, 20));
    }
}

