package jp.co.ha.db;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;

/**
 * Springのテスト実行環境を使うDBテストに、開始・終了のログ出力を提供する。
 *
 * @version 1.0.0
 */
@ExtendWith(SpringExtension.class)
public class BaseDbTest {

    /** DBテストの開始と終了を記録するロガー */
    private static final Logger logger = LoggerFactory.getLogger(BaseDbTest.class);

    /**
     * 各DBテストの開始をデバッグログに記録する。
     */
    @BeforeEach
    public void before() {
        logger.debug("BaseDbTest#before");
    }

    /**
     * 各DBテストの終了をデバッグログに記録する。
     */
    @AfterEach
    public void after() {
        logger.debug("BaseDbTest#after");
    }
}
