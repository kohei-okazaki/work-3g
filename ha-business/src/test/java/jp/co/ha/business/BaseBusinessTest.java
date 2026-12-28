package jp.co.ha.business;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;

/**
 * 基底Businessテストクラス
 *
 * @version 1.0.0
 */
@ExtendWith(SpringExtension.class)
public abstract class BaseBusinessTest {

    /** 業務テストの開始と終了を記録するロガー */
    private static final Logger logger = LoggerFactory.getLogger(BaseBusinessTest.class);

    /**
     * 業務テストを実行する直前に開始ログを残す。
     */
    @BeforeEach
    public void before() {
        logger.debug("BaseBusinessTest#before");
    }

    /**
     * 業務テストの終了時に終了ログを残す。
     */
    @AfterEach
    public void after() {
        logger.debug("BaseBusinessTest#after");
    }
}
