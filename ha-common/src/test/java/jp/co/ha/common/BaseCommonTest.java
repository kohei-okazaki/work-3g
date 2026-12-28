package jp.co.ha.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;

/**
 * commonの基底テストクラス
 *
 * @version 1.0.0
 */
@ExtendWith(SpringExtension.class)
public abstract class BaseCommonTest {

    /** 各テストの開始と終了を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(BaseCommonTest.class);

    /**
     * before処理
     */
    @BeforeEach
    public void before() {
        logger.debug("BaseCommonTest#before");

    }

    /**
     * after処理
     */
    @AfterEach
    public void after() {
        logger.debug("BaseCommonTest#after");
    }

}
