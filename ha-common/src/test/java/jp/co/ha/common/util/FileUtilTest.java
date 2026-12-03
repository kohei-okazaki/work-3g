package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * ファイルの列挙と圧縮で、元のファイル名と内容が保持されることを検証する。
 *
 * @version 1.0.0
 */
public class FileUtilTest {

    /**
     * 下位ディレクトリーのファイルをZIPに含め、ファイル名と内容を取得できることを確認する。
     *
     * @param directory テストファイルとアーカイブの作成先
     * @throws IOException テストファイルを読み書きできない場合
     */
    @Test
    public void compressZipTest(@TempDir Path directory) throws IOException {
        Path inputs = Files.createDirectory(directory.resolve("inputs"));
        Path nested = Files.createDirectory(inputs.resolve("nested"));
        Path original = Files.writeString(inputs.resolve("report.txt"), "集計結果");
        Path empty = Files.createFile(nested.resolve("空.txt"));

        var archive = FileUtil.compressZip(FileUtil.getFileList(inputs.toFile()),
                directory.resolve("result.zip").toString());

        try (ZipFile zip = new ZipFile(archive, StandardCharsets.UTF_8)) {
            assertEquals(2, zip.size());
            var reportEntry = zip.getEntry(original.getFileName().toString());
            assertNotNull(reportEntry);
            try (var content = zip.getInputStream(reportEntry)) {
                assertArrayEquals(Files.readAllBytes(original), content.readAllBytes());
            }
            var emptyEntry = zip.getEntry(empty.getFileName().toString());
            assertNotNull(emptyEntry);
            assertEquals(0, emptyEntry.getSize());
        }
    }

    /**
     * GZIP圧縮後にマルチバイト文字列を元のバイト列へ復元できることを確認する。
     *
     * @param directory テストファイルと圧縮結果の作成先
     * @throws IOException テストファイルや圧縮結果を読み書きできない場合
     */
    @Test
    void preservesFileBytesWhenCompressingGzip(@TempDir Path directory) throws IOException {
        byte[] expected = "日本語\n".repeat(200).getBytes(StandardCharsets.UTF_8);
        Path source = Files.write(directory.resolve("original.txt"), expected);
        Path compressed = directory.resolve("result.gz");

        FileUtil.compressGZip(source, compressed);

        try (var content = new GZIPInputStream(Files.newInputStream(compressed))) {
            assertArrayEquals(expected, content.readAllBytes());
        }
    }
}
