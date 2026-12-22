package jp.co.ha.batch.healthInfoFileRegist;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.batch.base.BatchProperties.HealthInfoFileRegist;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.common.io.file.json.reader.JsonReader;
import tools.jackson.databind.json.JsonMapper;

/**
 * 健康情報一括登録のJSONファイルを既存の形式で読み込めることを検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoFileRegistReaderTest {

    /**
     * 未知項目を含むファイルから明細ごとに登録要求を作成し、全件の読み出し後に終了することを確認する。
     *
     * @param directory
     *     入力ファイルを置くテスト用ディレクトリ
     * @throws Exception
     *     テスト用ファイルの作成またはバッチの読み込みに失敗した場合
     */
    @Test
    void readsExistingHealthInfoFileWithUnknownFields(@TempDir Path directory)
            throws Exception {
        Files.writeString(directory.resolve("health.json"), """
                {"seq_user_id":19,"health_info_request_data_list":[
                    {"height":170.5,"weight":60.1,"body_fat_percentage":15.6,"muscle_mass":30,"waist_circumference":80},
                    {"height":171.2,"weight":61.0,"extra":true}
                ]}
                """);
        var input = new HealthInfoFileRegist();
        input.setFilePath(directory.toString());
        var properties = new BatchProperties();
        properties.setHealthInfoFileRegist(input);
        var apiLog = mock(ApiLogComponent.class);
        when(apiLog.transactionId()).thenReturn("tx-1", "tx-2");
        var reader = new HealthInfoFileRegistReader(properties, apiLog,
                new JsonReader(JsonMapper.builder().build()));

        reader.doOpen();
        var first = reader.doRead();
        var second = reader.doRead();

        assertEquals(19L, first.getSeqUserId());
        assertEquals(new BigDecimal("170.5"), first.getHeight());
        assertEquals("tx-1", first.getTransactionId());
        assertEquals(new BigDecimal("15.6"), first.getBodyFatPercentage());
        assertEquals(new BigDecimal("30"), first.getMuscleMass());
        assertEquals(new BigDecimal("80"), first.getWaistCircumference());
        assertNull(second.getBodyFatPercentage());
        assertEquals(19L, second.getSeqUserId());
        assertEquals(new BigDecimal("61.0"), second.getWeight());
        assertEquals("tx-2", second.getTransactionId());
        assertNull(reader.doRead());
    }
}
