package jp.co.ha.batch.base;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 設定ファイルから読み込んだバッチごとの入力、出力、保存期間の設定を保持する。<br>
 * <ul>
 * <li>application.yml</li>
 * <li>application-${env}.yml</li>
 * </ul>
 * 
 * @version 1.0.0
 */
@ConfigurationProperties(prefix = "ha-batch")
public class BatchProperties {

    /** 健康情報一括登録バッチ */
    private HealthInfoFileRegist healthInfoFileRegist;

    /** 健康情報連携バッチプロパティクラス */
    private HealthInfoMigrate healthInfoMigrate;

    /** 月次健康情報集計バッチプロパティクラス */
    private MonthlyHealthInfoSummary monthlyHealthInfoSummary;

    /** データパージプロパティクラスリスト */
    private List<DataPurge> dataPurgeList;

    /** 日次健康情報データ分析連携バッチプロパティクラス */
    private DailyHealthInfoAnalysis dailyHealthInfoAnalysis;

    /** 日次ユーザ情報データ分析連携バッチプロパティクラス */
    private DailyUserAnalysis dailyUserAnalysis;

    /** 日次API通信ログデータ分析連携バッチプロパティクラス */
    private DailyApiLogAnalysis dailyApiLogAnalysis;

    /** 日次バッチ実行ログデータ分析連携バッチプロパティクラス */
    private DailyBatchLogAnalysis dailyBatchLogAnalysis;

    /**
     * 健康情報一括登録バッチを返す
     * 
     * @return 健康情報一括登録バッチの入力ファイル設定
     */
    public HealthInfoFileRegist getHealthInfoFileRegist() {
        return healthInfoFileRegist;
    }

    /**
     * 健康情報一括登録バッチを設定する
     * 
     * @param healthInfoFileRegist
     *     健康情報一括登録バッチ
     */
    public void setHealthInfoFileRegist(HealthInfoFileRegist healthInfoFileRegist) {
        this.healthInfoFileRegist = healthInfoFileRegist;
    }

    /**
     * 健康情報連携バッチプロパティクラスを返す
     * 
     * @return 健康情報連携バッチの読み込み設定
     */
    public HealthInfoMigrate getHealthInfoMigrate() {
        return healthInfoMigrate;
    }

    /**
     * 健康情報連携バッチプロパティクラスを設定する
     * 
     * @param healthInfoMigrate
     *     健康情報連携バッチプロパティクラス
     */
    public void setHealthInfoMigrate(HealthInfoMigrate healthInfoMigrate) {
        this.healthInfoMigrate = healthInfoMigrate;
    }

    /**
     * 月次健康情報集計バッチプロパティクラスを返す
     * 
     * @return 月次健康情報集計バッチの読み込み件数と出力先の設定
     */
    public MonthlyHealthInfoSummary getMonthlyHealthInfoSummary() {
        return monthlyHealthInfoSummary;
    }

    /**
     * 月次健康情報集計バッチプロパティクラスを設定する
     * 
     * @param monthlyHealthInfoSummary
     *     月次健康情報集計バッチプロパティクラス
     */
    public void setMonthlyHealthInfoSummary(
            MonthlyHealthInfoSummary monthlyHealthInfoSummary) {
        this.monthlyHealthInfoSummary = monthlyHealthInfoSummary;
    }

    /**
     * データパージプロパティクラスリストを返す
     * 
     * @return 削除対象テーブルとテーブルごとの保存年数の設定一覧
     */
    public List<DataPurge> getDataPurgeList() {
        return dataPurgeList;
    }

    /**
     * データパージプロパティクラスリストを設定する
     * 
     * @param dataPurgeList
     *     データパージプロパティクラスリスト
     */
    public void setDataPurgeList(List<DataPurge> dataPurgeList) {
        this.dataPurgeList = dataPurgeList;
    }

    /**
     * 日次健康情報データ分析連携バッチプロパティクラスを返す
     * 
     * @return 日次健康情報分析ファイルの読み込みと出力の設定
     */
    public DailyHealthInfoAnalysis getDailyHealthInfoAnalysis() {
        return dailyHealthInfoAnalysis;
    }

    /**
     * 日次健康情報データ分析連携バッチプロパティクラスを設定する
     * 
     * @param dailyHealthInfoAnalysis
     *     日次健康情報データ分析連携バッチプロパティクラス
     */
    public void setDailyHealthInfoAnalysis(
            DailyHealthInfoAnalysis dailyHealthInfoAnalysis) {
        this.dailyHealthInfoAnalysis = dailyHealthInfoAnalysis;
    }

    /**
     * 日次ユーザ情報データ分析連携バッチプロパティクラスを返す
     * 
     * @return 日次ユーザ分析ファイルの読み込みと出力の設定
     */
    public DailyUserAnalysis getDailyUserAnalysis() {
        return dailyUserAnalysis;
    }

    /**
     * 日次ユーザ情報データ分析連携バッチプロパティクラスを設定する
     * 
     * @param dailyUserAnalysis
     *     日次ユーザ情報データ分析連携バッチプロパティクラス
     */
    public void setDailyUserAnalysis(DailyUserAnalysis dailyUserAnalysis) {
        this.dailyUserAnalysis = dailyUserAnalysis;
    }

    /**
     * 日次API通信ログデータ分析連携バッチプロパティクラスを返す
     * 
     * @return 日次API通信ログ分析ファイルの読み込みと出力の設定
     */
    public DailyApiLogAnalysis getDailyApiLogAnalysis() {
        return dailyApiLogAnalysis;
    }

    /**
     * 日次API通信ログデータ分析連携バッチプロパティクラスを設定する
     * 
     * @param dailyApiLogAnalysis
     *     日次API通信ログデータ分析連携バッチプロパティクラス
     */
    public void setDailyApiLogAnalysis(DailyApiLogAnalysis dailyApiLogAnalysis) {
        this.dailyApiLogAnalysis = dailyApiLogAnalysis;
    }

    /**
     * 日次バッチ実行ログデータ分析連携バッチプロパティクラスを返す
     * 
     * @return 日次バッチ実行ログ分析ファイルの読み込みと出力の設定
     */
    public DailyBatchLogAnalysis getDailyBatchLogAnalysis() {
        return dailyBatchLogAnalysis;
    }

    /**
     * 日次バッチ実行ログデータ分析連携バッチプロパティクラスを設定する
     * 
     * @param dailyBatchLogAnalysis
     *     日次バッチ実行ログデータ分析連携バッチプロパティクラス
     */
    public void setDailyBatchLogAnalysis(DailyBatchLogAnalysis dailyBatchLogAnalysis) {
        this.dailyBatchLogAnalysis = dailyBatchLogAnalysis;
    }

    /**
     * 健康情報一括登録バッチプロパティクラス
     * 
     * @version 1.0.0
     */
    public static class HealthInfoFileRegist {

        /** 登録ファイルパス */
        private String filePath;

        /**
         * 登録ファイルパスを返す
         * 
         * @return 一括登録で読み込む健康情報ファイルの配置先ディレクトリ
         */
        public String getFilePath() {
            return filePath;
        }

        /**
         * 登録ファイルパスを設定する
         * 
         * @param filePath
         *     登録ファイルパス
         */
        public void setFilePath(String filePath) {
            this.filePath = filePath;
        }

    }

    /**
     * 健康情報連携バッチプロパティクラス
     * 
     * @version 1.0.0
     */
    public static class HealthInfoMigrate {

        /** 1ページ当たりの読み込み件数 */
        private int execPerpageCount;

        /**
         * 1ページ当たりの読み込み件数を返す
         * 
         * @return データベースから1ページで読み込む最大件数
         */
        public int getExecPerpageCount() {
            return execPerpageCount;
        }

        /**
         * 1ページ当たりの読み込み件数を設定する
         * 
         * @param execPerpageCount
         *     1ページ当たりの読み込み件数
         */
        public void setExecPerpageCount(int execPerpageCount) {
            this.execPerpageCount = execPerpageCount;
        }
    }

    /**
     * 月次健康情報集計バッチプロパティクラス
     * 
     * @version 1.0.0
     */
    public static class MonthlyHealthInfoSummary {

        /** 1ページ当たりの読み込み件数 */
        private int execPerpageCount;

        /** CSVを圧縮・連携するまで保管するディレクトリのパス */
        private String tempDirPath;

        /**
         * 1ページ当たりの読み込み件数を返す
         * 
         * @return データベースから1ページで読み込む最大件数
         */
        public int getExecPerpageCount() {
            return execPerpageCount;
        }

        /**
         * 1ページ当たりの読み込み件数を設定する
         * 
         * @param execPerpageCount
         *     1ページ当たりの読み込み件数
         */
        public void setExecPerpageCount(int execPerpageCount) {
            this.execPerpageCount = execPerpageCount;
        }

        /**
         * 一時ディレクトリパスを返す
         * 
         * @return 出力ファイルを圧縮するまで保管する一時ディレクトリのパス
         */
        public String getTempDirPath() {
            return tempDirPath;
        }

        /**
         * 一時ディレクトリパスを設定する
         * 
         * @param tempDirPath
         *     一時ディレクトリパス
         */
        public void setTempDirPath(String tempDirPath) {
            this.tempDirPath = tempDirPath;
        }

    }

    /**
     * 日次健康情報データ分析連携バッチプロパティクラス
     * 
     * @version 1.0.0
     */
    public static class DailyHealthInfoAnalysis {

        /** 1ページ当たりの読み込み件数 */
        private int execPerpageCount;
        /** CSVを圧縮・連携するまで保管するディレクトリのパス */
        private String tempDirPath;
        /** 日次分析CSVの拡張子を除いたファイル名 */
        private String fileName;

        /**
         * 1ページ当たりの読み込み件数を返す
         * 
         * @return データベースから1ページで読み込む最大件数
         */
        public int getExecPerpageCount() {
            return execPerpageCount;
        }

        /**
         * 1ページ当たりの読み込み件数を設定する
         * 
         * @param execPerpageCount
         *     1ページ当たりの読み込み件数
         */
        public void setExecPerpageCount(int execPerpageCount) {
            this.execPerpageCount = execPerpageCount;
        }

        /**
         * 一時ディレクトリパスを返す
         * 
         * @return 出力ファイルを圧縮するまで保管する一時ディレクトリのパス
         */
        public String getTempDirPath() {
            return tempDirPath;
        }

        /**
         * 一時ディレクトリパスを設定する
         * 
         * @param tempDirPath
         *     一時ディレクトリパス
         */
        public void setTempDirPath(String tempDirPath) {
            this.tempDirPath = tempDirPath;
        }

        /**
         * 日次分析CSVの出力名を返す。
         * 
         * @return 日次分析CSVの拡張子を除いたファイル名
         */
        public String getFileName() {
            return fileName;
        }

        /**
         * ファイル名を設定する
         * 
         * @param fileName
         *     ファイル名
         */
        public void setFileName(String fileName) {
            this.fileName = fileName;
        }
    }

    /**
     * 日次ユーザ情報データ分析連携バッチプロパティクラス
     * 
     * @version 1.0.0
     */
    public static class DailyUserAnalysis {

        /** 1ページ当たりの読み込み件数 */
        private int execPerpageCount;
        /** CSVを圧縮・連携するまで保管するディレクトリのパス */
        private String tempDirPath;
        /** 日次分析CSVの拡張子を除いたファイル名 */
        private String fileName;

        /**
         * 1ページ当たりの読み込み件数を返す
         * 
         * @return データベースから1ページで読み込む最大件数
         */
        public int getExecPerpageCount() {
            return execPerpageCount;
        }

        /**
         * 1ページ当たりの読み込み件数を設定する
         * 
         * @param execPerpageCount
         *     1ページ当たりの読み込み件数
         */
        public void setExecPerpageCount(int execPerpageCount) {
            this.execPerpageCount = execPerpageCount;
        }

        /**
         * 一時ディレクトリパスを返す
         * 
         * @return 出力ファイルを圧縮するまで保管する一時ディレクトリのパス
         */
        public String getTempDirPath() {
            return tempDirPath;
        }

        /**
         * 一時ディレクトリパスを設定する
         * 
         * @param tempDirPath
         *     一時ディレクトリパス
         */
        public void setTempDirPath(String tempDirPath) {
            this.tempDirPath = tempDirPath;
        }

        /**
         * 日次分析CSVの出力名を返す。
         * 
         * @return 日次分析CSVの拡張子を除いたファイル名
         */
        public String getFileName() {
            return fileName;
        }

        /**
         * ファイル名を設定する
         * 
         * @param fileName
         *     ファイル名
         */
        public void setFileName(String fileName) {
            this.fileName = fileName;
        }
    }

    /**
     * 日次API通信ログデータ分析連携バッチプロパティクラス
     * 
     * @version 1.0.0
     */
    public static class DailyApiLogAnalysis {

        /** 1ページ当たりの読み込み件数 */
        private int execPerpageCount;
        /** CSVを圧縮・連携するまで保管するディレクトリのパス */
        private String tempDirPath;
        /** 日次分析CSVの拡張子を除いたファイル名 */
        private String fileName;

        /**
         * 1ページ当たりの読み込み件数を返す
         * 
         * @return データベースから1ページで読み込む最大件数
         */
        public int getExecPerpageCount() {
            return execPerpageCount;
        }

        /**
         * 1ページ当たりの読み込み件数を設定する
         * 
         * @param execPerpageCount
         *     1ページ当たりの読み込み件数
         */
        public void setExecPerpageCount(int execPerpageCount) {
            this.execPerpageCount = execPerpageCount;
        }

        /**
         * 一時ディレクトリパスを返す
         * 
         * @return 出力ファイルを圧縮するまで保管する一時ディレクトリのパス
         */
        public String getTempDirPath() {
            return tempDirPath;
        }

        /**
         * 一時ディレクトリパスを設定する
         * 
         * @param tempDirPath
         *     一時ディレクトリパス
         */
        public void setTempDirPath(String tempDirPath) {
            this.tempDirPath = tempDirPath;
        }

        /**
         * 日次分析CSVの出力名を返す。
         * 
         * @return 日次分析CSVの拡張子を除いたファイル名
         */
        public String getFileName() {
            return fileName;
        }

        /**
         * ファイル名を設定する
         * 
         * @param fileName
         *     ファイル名
         */
        public void setFileName(String fileName) {
            this.fileName = fileName;
        }
    }

    /**
     * 日次バッチ実行ログデータ分析連携バッチプロパティクラス
     * 
     * @version 1.0.0
     */
    public static class DailyBatchLogAnalysis {

        /** 1ページ当たりの読み込み件数 */
        private int execPerpageCount;
        /** CSVを圧縮・連携するまで保管するディレクトリのパス */
        private String tempDirPath;
        /** 日次分析CSVの拡張子を除いたファイル名 */
        private String fileName;

        /**
         * 1ページ当たりの読み込み件数を返す
         * 
         * @return データベースから1ページで読み込む最大件数
         */
        public int getExecPerpageCount() {
            return execPerpageCount;
        }

        /**
         * 1ページ当たりの読み込み件数を設定する
         * 
         * @param execPerpageCount
         *     1ページ当たりの読み込み件数
         */
        public void setExecPerpageCount(int execPerpageCount) {
            this.execPerpageCount = execPerpageCount;
        }

        /**
         * 一時ディレクトリパスを返す
         * 
         * @return 出力ファイルを圧縮するまで保管する一時ディレクトリのパス
         */
        public String getTempDirPath() {
            return tempDirPath;
        }

        /**
         * 一時ディレクトリパスを設定する
         * 
         * @param tempDirPath
         *     一時ディレクトリパス
         */
        public void setTempDirPath(String tempDirPath) {
            this.tempDirPath = tempDirPath;
        }

        /**
         * 日次分析CSVの出力名を返す。
         * 
         * @return 日次分析CSVの拡張子を除いたファイル名
         */
        public String getFileName() {
            return fileName;
        }

        /**
         * ファイル名を設定する
         * 
         * @param fileName
         *     ファイル名
         */
        public void setFileName(String fileName) {
            this.fileName = fileName;
        }
    }

    /**
     * データパージバッチプロパティクラス
     * 
     * @version 1.0.0
     */
    public static class DataPurge {

        /** テーブル名 */
        private String tableName;
        /** 削除基準日の計算に使う保存年数 */
        private int expired;

        /**
         * テーブル名を返す
         * 
         * @return 削除対象のテーブルを指定する設定値
         */
        public String getTableName() {
            return tableName;
        }

        /**
         * テーブル名を設定する
         * 
         * @param tableName
         *     テーブル名
         */
        public void setTableName(String tableName) {
            this.tableName = tableName;
        }

        /**
         * 削除基準日を求めるための保存年数を返す。
         * 
         * @return 削除基準日の計算に使う保存年数
         */
        public int getExpired() {
            return expired;
        }

        /**
         * 有効期限(年)を設定する
         * 
         * @param expired
         *     有効期限(年)
         */
        public void setExpired(int expired) {
            this.expired = expired;
        }

    }

}
