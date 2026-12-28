package jp.co.ha.common.util;

import static jp.co.ha.common.exception.CommonErrorCode.FILE_OR_DIR_ERROR;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.charset.Charset;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.type.BaseEnum;

/**
 * ファイル操作のUtilクラス
 *
 * @version 1.0.0
 */
public class FileUtil {

    /** ファイルの圧縮やディレクトリの作成を追跡するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(FileUtil.class);

    /**
     * プライベートコンストラクタ
     */
    private FileUtil() {
    }

    /**
     * ファイルを作成する<br>
     * ファイルが存在しない場合のみ、作成
     *
     * @param filePath
     *     ファイルパス
     * @return ファイルのパスクラス
     * @throws IOException
     *     ファイル作成処理に失敗した場合
     */
    public static Path createFile(String filePath) throws IOException {

        Path path = Paths.get(filePath);
        if (Files.exists(path)) {
            // ファイルが存在する場合
            return path;
        }
        return Files.createFile(path);
    }

    /**
     * 指定したディレクトリパス配下のファイルを再帰的に列挙する。
     *
     * @param path
     *     ディレクトリのパス
     * @return ディレクトリ配下に存在する全ファイル
     * @throws UncheckedIOException
     *     ディレクトリの内容を取得できない場合
     */
    public static List<File> getFileList(String path) {
        return getFileList(getFile(path));
    }

    /**
     * 指定したディレクトリ配下のファイルを再帰的に列挙する。
     *
     * @param file
     *     列挙するディレクトリ。{@code null} の場合は空のリストを返す
     * @return ディレクトリ配下に存在する全ファイル
     * @throws UncheckedIOException
     *     ディレクトリの内容を取得できない場合
     */
    public static List<File> getFileList(File file) {
        List<File> fileList = new ArrayList<>();
        if (file == null) {
            return fileList;
        }
        File[] childFiles = file.listFiles();
        if (childFiles == null) {
            throw new UncheckedIOException(new IOException("ディレクトリの内容を取得できません: " + file));
        }
        for (File childFile : childFiles) {
            if (childFile.isFile()) {
                fileList.add(childFile);
            } else {
                fileList.addAll(getFileList(childFile));
            }
        }
        return fileList;
    }

    /**
     * 指定した<code>srcFileList</code>を<code>zipFile</code>に圧縮する
     *
     * @param srcFileList
     *     zipファイルに含めたいファイルのリスト
     * @param destFilePath
     *     出力先ファイルパス
     * @return zipファイル
     */
    public static File compressZip(List<File> srcFileList, String destFilePath) {

        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(destFilePath),
                Charset.forName(jp.co.ha.common.type.Charset.UTF_8.getValue()))) {
            byte[] buffer = new byte[1024];
            for (File file : srcFileList) {
                try (InputStream in = new FileInputStream(file)) {
                    zos.putNextEntry(new ZipEntry(file.getName()));
                    int len = 0;
                    while ((len = in.read(buffer)) > 0) {
                        zos.write(buffer, 0, len);
                    }
                }
            }
        } catch (FileNotFoundException e) {
            logger.error("ファイルが見つかりません destFile:" + destFilePath, e);
        } catch (IOException e) {
            logger.error("Zipへの圧縮に失敗しました destFile:" + destFilePath, e);
        }
        return new File(destFilePath);
    }

    /**
     * gzip形式に圧縮する
     *
     * @param inputFile
     *     入力ファイル
     * @param outputFile
     *     出力ファイル
     * @throws IOException
     *     圧縮処理に失敗した場合
     */
    public static void compressGZip(Path inputFile, Path outputFile) throws IOException {
        try (InputStream is = Files.newInputStream(inputFile);
                OutputStream os = Files.newOutputStream(outputFile);
                BufferedOutputStream bos = new BufferedOutputStream(os);
                GZIPOutputStream gzipos = new GZIPOutputStream(bos)) {

            byte[] buf = new byte[1024 * 1024];
            int len;
            while ((len = is.read(buf)) != -1) {
                gzipos.write(buf, 0, len);
            }
            gzipos.finish();
        }
    }

    /**
     * ZIPと同じディレクトリに固有の解凍先を作成し、ZIP内の階層を保ってファイルを展開する。<br>
     * エントリ名はUTF-8で読み取る。展開に成功したファイルは呼び出し元で管理する。
     *
     * @param srcFile
     *     ZIPファイル
     * @return 展開したファイルの一覧。ZIP内の順序で返し、ディレクトリは含まない
     * @throws UncheckedIOException
     *     ZIPの読み込み、エントリの検証、またはファイルの展開に失敗した場合
     */
    public static List<File> unCompressZip(File srcFile) {
        List<File> extractedFiles = new ArrayList<>();
        Path destination = null;
        try (ZipFile zip = new ZipFile(srcFile)) {
            if (zip.size() == 0) {
                return extractedFiles;
            }
            Path archivePath = srcFile.toPath().toAbsolutePath();
            Path archiveDirectory = Objects.requireNonNull(archivePath.getParent()).toRealPath();
            destination = Files.createTempDirectory(archiveDirectory, "unzip-");
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                Path outputPath = resolveZipEntryPath(destination, entry.getName());
                if (entry.isDirectory()) {
                    Files.createDirectories(outputPath);
                } else {
                    Files.createDirectories(Objects.requireNonNull(outputPath.getParent()));
                    try (var input = new CheckedInputStream(zip.getInputStream(entry), new CRC32())) {
                        long bytesWritten = Files.copy(input, outputPath);
                        if (bytesWritten != entry.getSize()
                                || input.getChecksum().getValue() != entry.getCrc()) {
                            throw new IOException("ZIP内のファイルが破損しています: " + entry.getName());
                        }
                    }
                    extractedFiles.add(outputPath.toFile());
                }
            }
        } catch (IOException e) {
            if (destination != null) {
                deleteIncompleteZipExtraction(destination, e);
            }
            throw new UncheckedIOException("ZIPの解凍に失敗しました: " + srcFile, e);
        }
        return extractedFiles;
    }

    /**
     * ファイルのコピーを行う
     *
     * @param srcFile
     *     コピー元ファイル
     * @param destFile
     *     コピー先ファイル
     * @throws BaseException
     *     ファイル操作失敗
     */
    public static void copyFile(File srcFile, File destFile) throws BaseException {
        try (FileInputStream fis = new FileInputStream(srcFile);
                FileChannel srcChannel = fis.getChannel();
                FileOutputStream fos = new FileOutputStream(destFile);
                FileChannel destChannel = fos.getChannel()) {
            srcChannel.transferTo(0, srcChannel.size(), destChannel);
        } catch (FileNotFoundException e) {
            throw new SystemException(FILE_OR_DIR_ERROR, "ファイルが見つかりません srcFile:"
                    + srcFile.getPath() + " destFile:" + destFile.getPath(), e);
        } catch (IOException e) {
            throw new SystemException(FILE_OR_DIR_ERROR, "ファイルの書き込みや読み込みに失敗しました", e);
        }
    }

    /**
     * ファイルのコピーを行う
     *
     * @param srcPath
     *     コピー元ファイル
     * @param destPath
     *     コピー先ファイル
     * @throws BaseException
     *     ファイルのコピーに失敗した場合
     */
    public static void copyFile(String srcPath, String destPath) throws BaseException {
        try {
            Path src = Paths.get(srcPath);
            Path dest = Paths.get(destPath);
            Files.deleteIfExists(dest);
            Files.copy(src, dest);
        } catch (IOException e) {
            throw new SystemException(FILE_OR_DIR_ERROR,
                    "ファイルのコピーに失敗しました srcFilePath:" + srcPath + " destFilePath:"
                            + destPath,
                    e);
        }
    }

    /**
     * 指定したパス配下のファイルをすべて削除する
     *
     * @param path
     *     対象パス
     */
    public static void deleteFiles(String path) {

        // 削除対象のファイルを取得
        List<File> fileList = getFileList(path);
        fileList.stream().filter(File::isFile).forEach(e -> e.delete());

    }

    /**
     * 指定された<code>srcPath</code>を指定された<code>sep</code>のパスに変換する
     *
     * @param srcPath
     *     パス
     * @param sep
     *     ファイルセパレータ
     * @return ファイル
     */
    public static File convertPathFile(String srcPath, FileSeparator sep) {
        if (FileSeparator.WINDOWS == sep) {
            return convertPathFile(srcPath, FileSeparator.LINUX, FileSeparator.WINDOWS);
        } else if (FileSeparator.LINUX == sep) {
            return convertPathFile(srcPath, FileSeparator.WINDOWS, FileSeparator.LINUX);
        } else {
            // WindowsでもLinuxでもない場合、そのまま返す
            return getFile(srcPath);
        }
    }

    /**
     * 指定した<code>path</code>の{@linkplain File}オブジェクトを返す
     *
     * @param path
     *     パス
     * @return 指定パスを指すファイルオブジェクト
     */
    public static File getFile(String path) {
        return getPath(path).toFile();
    }

    /**
     * 指定した<code>path</code>の{@linkplain Path}オブジェクトを返す
     *
     * @param path
     *     ファイルパス
     * @return 指定した文字列に対応するファイルシステム上のパス
     */
    public static Path getPath(String path) {
        return Paths.get(path);
    }

    /**
     * 指定した<code>path</code>がファイルかどうかを返す<br>
     *
     * @param path
     *     パス
     * @return ファイルの場合true, それ以外の場合false
     */
    public static boolean isFile(String path) {
        return getFile(path).isFile();
    }

    /**
     * 指定した<code>path</code>がディレクトリかどうかを返す<br>
     *
     * @param path
     *     パス
     * @return ディレクトリの場合true, それ以外の場合false
     */
    public static boolean isDir(String path) {
        return getFile(path).isDirectory();
    }

    /**
     * 指定した<code>path</code>までのファイルオブジェクトが存在するかどうか判定する
     *
     * @param path
     *     パス
     * @return 存在するtrue, それ以外の場合false
     */
    public static boolean isExists(String path) {
        return getFile(path).exists();
    }

    /**
     * 指定した<code>path</code>までのディレクトリを作成する
     *
     * @param path
     *     パス
     * @throws BaseException
     *     ディレクトリの作成に失敗した場合
     */
    public static void mkdir(String path) throws BaseException {

        try {
            logger.info("path=" + path + "を作成");
            Files.createDirectories(getPath(path));
        } catch (IOException e) {
            throw new SystemException(FILE_OR_DIR_ERROR,
                    "ディレクトリの作成に失敗しました. path=" + path, e);
        }
    }

    /**
     * 解凍先の外を指すエントリを拒否し、エントリの書き込み先を返す。
     *
     * @param destination
     *     解凍先の絶対パス
     * @param entryName
     *     ZIP内のエントリ名
     * @return 解凍先を基準としたエントリの絶対パス
     * @throws IOException
     *     エントリ名が無効、または解凍先の外を指す場合
     */
    private static Path resolveZipEntryPath(Path destination, String entryName) throws IOException {
        Path entryPath;
        try {
            entryPath = Path.of(entryName);
        } catch (InvalidPathException e) {
            throw new IOException("ZIP内のパスが無効です: " + entryName, e);
        }
        Path outputPath = destination.resolve(entryPath).normalize();
        if (entryPath.getRoot() != null || !outputPath.startsWith(destination)) {
            throw new IOException("解凍先を基準とした相対パスではありません: " + entryName);
        }
        return outputPath;
    }

    /**
     * 今回の解凍で作成したディレクトリと内容を削除し、後処理の失敗も原因に残す。
     *
     * @param destination
     *     今回の解凍で作成したディレクトリ
     * @param failure
     *     解凍に失敗した原因
     */
    private static void deleteIncompleteZipExtraction(Path destination, IOException failure) {
        try (var paths = Files.walk(destination)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException | UncheckedIOException e) {
            failure.addSuppressed(e);
        }
    }

    /**
     * 指定された元ファイルパス<code>srcPath</code>を<br>
     * 指定された<code>from</code>のパスから指定された<code>to</code>のパスに変換する
     *
     * @param srcPath
     *     元ファイルパス
     * @param from
     *     ファイルセパレータ
     * @param to
     *     ファイルセパレータ
     * @return パス変換後のファイルオブジェクト
     * @see FileUtil#convertPathFile(String, FileSeparator)
     */
    private static File convertPathFile(String srcPath, FileSeparator from,
            FileSeparator to) {
        if (srcPath.contains(to.getValue())) {
            return getFile(srcPath);
        } else {
            return getFile(srcPath.replaceAll(from.getValue(), to.getValue()));
        }
    }

    /**
     * ファイル拡張子の列挙
     *
     * @version 1.0.0
     */
    public static enum FileExtension implements BaseEnum {

        /** CSVファイルの拡張子。 */
        CSV(".csv"),
        /** ZIPアーカイブの拡張子。 */
        ZIP(".zip"),
        /** gzip圧縮ファイルの拡張子。 */
        GZ(".gz"),
        /** Javaソースファイルの拡張子。 */
        JAVA(".java"),
        /** SQLスクリプトの拡張子。 */
        SQL(".sql"),
        /** プレーンテキストファイルの拡張子。 */
        TEXT(".txt"),
        /** JSONファイルの拡張子。 */
        JSON(".json");

        /** ファイル名の末尾に付ける、ドットを含んだ拡張子。 */
        private String value;

        /**
         * ファイル種別を識別する拡張子を設定する。
         *
         * @param value
         *     先頭のドットを含むファイル拡張子
         */
        private FileExtension(String value) {
            this.value = value;
        }

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * ドット付きの拡張子に対応する列挙定数を検索する。
         *
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         * @param value
         *     値
         * @return 対応する列挙定数。未定義の場合は{@code null}
         */
        public static FileExtension of(String value) {
            return BaseEnum.of(FileExtension.class, value);
        }

        @Override
        public String toString() {
            return this.value;
        }
    }

    /**
     * ファイルセパレータの列挙
     *
     * @version 1.0.0
     */
    public static enum FileSeparator implements BaseEnum {

        /** Windowsのパス区切り文字。 */
        WINDOWS("\\"),
        /** Linuxのパス区切り文字。 */
        LINUX("/"),
        /** 実行環境の既定のパス区切り文字。 */
        SYSTEM(FileSystems.getDefault().getSeparator());

        /**
         * ファイルシステムのパスを組み立てる区切り文字を設定する。
         *
         * @param value
         *     パスの階層を区切る文字
         */
        private FileSeparator(String value) {
            this.value = value;
        }

        /** セパレータ */
        private String value;

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * パスの区切り文字に対応する列挙定数を検索する。
         *
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         * @param value
         *     値
         * @return 対応する列挙定数。未定義の場合は{@code null}
         */
        public static FileSeparator of(String value) {
            return BaseEnum.of(FileSeparator.class, value);
        }

    }

    /**
     * 改行コードの列挙
     *
     * @version 1.0.0
     */
    public static enum LineFeedType implements BaseEnum {

        /** 復帰文字のみの改行。 */
        CR("\r"),
        /** 改行文字のみの改行。 */
        LF("\n"),
        /** 復帰文字と改行文字を組み合わせた改行。 */
        CRLF("\r\n");

        /**
         * テキストの行を区切る改行文字列を設定する。
         *
         * @param value
         *     行を区切る改行文字列
         */
        private LineFeedType(String value) {
            this.value = value;
        }

        /** テキストを出力するときに使用する改行文字列。 */
        private String value;

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * 改行文字列に対応する列挙定数を検索する。
         *
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         * @param value
         *     値
         * @return 対応する列挙定数。未定義の場合は{@code null}
         */
        public static LineFeedType of(String value) {
            return BaseEnum.of(LineFeedType.class, value);
        }

    }

}
