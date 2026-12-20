package jp.co.ha.dashboard.news.service;

import org.springframework.data.domain.Pageable;
import org.springframework.ui.Model;

import jp.co.ha.common.exception.BaseException;

/**
 * お知らせの表示とページ情報の変換。
 *
 * @version 1.0.0
 */
public interface NewsListService {

    /**
     * 表示用の記事とページ情報を設定する。
     *
     * @param model
     *     表示先
     * @param pageable
     *     ページ条件
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    void populate(Model model, Pageable pageable) throws BaseException;
}
