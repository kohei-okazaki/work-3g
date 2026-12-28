package jp.co.ha.common.io.file.csv;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.file.csv.service.CsvDownloadService;
import jp.co.ha.common.io.file.csv.service.CsvUploadService;

/**
 * CSVのレコード境界、入出力の失敗と応答設定を検証する。
 *
 * @version 1.0.0
 */
public class CsvTransferTest {

    /** 任意の2列を受け取るテスト用の変換処理 */
    private static final CsvUploadService<List<String>> uploadService = record -> {
        if (record.size() != 2) {
            throw new SystemException(CommonErrorCode.FILE_UPLOAD_ERROR, "列数不正");
        }
        return record.toList();
    };

    /** ダウンロード先のパスと出力条件 */
    private static final CsvDownloadOptions OPTIONS = new CsvDownloadOptions(
            Path.of("folder", "report.csv"), true, true, false, true);

    /**
     * ヘッダーを読み飛ばさず、引用符内のカンマ、二重引用符、改行、末尾空列を保持する。
     *
     * @throws BaseException
     *     読み込みに失敗した場合
     */
    @Test
    void importsRowsFromMultipartCsv() throws BaseException {
        var csv = new MockMultipartFile("file", "report.csv", "text/csv",
                "名前,計測値\n体重,70\n\"a,\"\"b\"\"\r\nc\",\r\n".getBytes(StandardCharsets.UTF_8));
        assertEquals(List.of(List.of("名前", "計測値"), List.of("体重", "70"),
                List.of("a,\"b\"\r\nc", "")), uploadService.upload(csv));
        assertTrue(uploadService.read(new ByteArrayInputStream(new byte[0])).isEmpty());
    }

    /**
     * 列不足、空行、引用符の閉じ忘れ、文字コード不正を区別し、失敗時も入力を閉じる。
     *
     * @throws IOException
     *     ストリームの検証に失敗した場合
     */
    @Test
    void rejectsInvalidRecordsAndClosesInput() throws IOException {
        for (String text : List.of("体重", "a,b\n\n", "\"a,b", "\"a\"b,c")) {
            var input = spy(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
            var error = assertThrows(BaseException.class, () -> uploadService.read(input));
            assertEquals(CommonErrorCode.FILE_UPLOAD_ERROR, error.getErrorCode());
            verify(input).close();
        }
        var bytes = new ByteArrayInputStream(new byte[] { 'a', ',', (byte) 0xff });
        assertEquals(CommonErrorCode.FILE_READING_ERROR,
                assertThrows(BaseException.class, () -> uploadService.read(bytes)).getErrorCode());
        var file = mock(MultipartFile.class);
        when(file.getInputStream()).thenThrow(new IOException());
        assertEquals(CommonErrorCode.FILE_READING_ERROR,
                assertThrows(BaseException.class, () -> uploadService.upload(file)).getErrorCode());
    }

    /**
     * 応答にはファイル名だけを公開し、囲み・改行・文字コード設定を反映する。
     *
     * @throws Exception
     *     出力に失敗した場合
     */
    @Test
    void writesConfiguredHeaderFooterAndEnclosure() throws Exception {
        CsvDownloadService<String> download = (writer, config, rows) -> {
            var format = config.format();
            if (config.hasHeader()) {
                writer.println(format.format("項目", "値"));
            }
            writer.print(format.format(rows.getFirst(), "70"));
            if (config.hasFooter()) {
                writer.println();
                writer.print(format.format("以上", ""));
            }
        };
        var response = new MockHttpServletResponse();
        download.download(response, OPTIONS, List.of("体重"));
        assertEquals(String.join(System.lineSeparator(), "\"項目\",\"値\"", "\"体重\",\"70\"", "\"以上\",\"\""),
                response.getContentAsString());
        assertEquals("UTF-8", response.getCharacterEncoding());
        assertEquals("attachment; filename=report.csv", response.getHeader("Content-Disposition"));
        var broken = mock(HttpServletResponse.class);
        when(broken.getWriter()).thenThrow(new IOException());
        assertEquals(CommonErrorCode.FILE_WRITE_ERROR, assertThrows(BaseException.class,
                () -> download.download(broken, OPTIONS, List.of())).getErrorCode());
    }
}
