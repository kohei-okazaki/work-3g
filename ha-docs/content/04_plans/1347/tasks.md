# #1347 作業記録

- [x] AC-04 / 05　Flyway・HealthInfoMapper・UserHealthGoalMapper の契約と専用 MySQL の検証
- [x] AC-01〜04　目標更新、日次集計と期間境界の JUnit
- [x] AC-01〜05　TOP、Chart.js、PC・スマートフォンの回帰テスト
- [x] 要件・基本設計・詳細設計・DB 資料と追跡表を更新
- [x] 全 Java 品質検証、結合テスト、差分確認

## 検証記録

- 専用 MySQL 9.7.4 に V1.0.7 まで適用。DB 18件、業務層11件の結合テストが成功。日次抽出で本人・未削除・同一日時・期間の重複と空白を確認。
- 期間・計算12件、設定トランザクション7件、TOP の Controller と MockMvc 8件が成功。別人の ID を指定した年越しの検索、目標なし、うるう日、増減両方向、基準の維持を含む。
- DB.xlsx の既存行と追加した列を照合。DB ツール20件、ha-docs 14件が成功。索引は生成テンプレートの対象外のため、HEALTH_INFO の DDL 末尾に Flyway と同じ定義を記載。
- Windows の作業ディレクトリで IDE の出力と Maven のクラスが混在したため、検証対象のファイルを target 配下に複製し、生成物を分離した。
- `java.sh --all` は終了コード0。Java 1,098件（設計検査19件を含む）が成功し、失敗・スキップは0件。Checkstyle・SpotBugs の新規指摘は0件、既知105件。JaCoCo の行 / 分岐は ha-db 99.82% / 100%、ha-business 91.39% / 95.17%、ha-dashboard 97.49% / 87.74%。全モジュールで下限を満たした。レポートは `target/1347q/target/verification/java.2Ud30J` と各モジュールの target 配下。
- Dashboard の型検査、ESLint、単体8件と Vite ビルドが成功。npm audit は終了コード0、Critical・High・Moderate・Low・Info・不明は各0件。レポートは `target/1347q/target/verification/dashboard-audit.json`。依存宣言・ロックに変更なし。
- ha-docs の静的生成が成功（86ルート）。新しい相対リンクと参照先を確認。実環境への反映と実機検証は行っていない。
- Playwright は Chromium・Firefox・WebKit の PC・タブレット・スマートフォンで計126件成功、失敗・スキップ0件、終了コード0。期間指定、指標切替、未登録、表とグラフ、画面幅を確認。レポートは `target/1347final/ha-dashboard/target/playwright.xml`。
- 検証用コピーで架空の複数日分の記録を用いた追加確認も Chromium の PC・スマートフォンで2件成功。達成率50%と30日・90日・1年の登録日数を照合。追加確認用のデータとスクリプトは配布対象外。
- Java 品質検証・ブラウザー回帰テストに使った変更対象のコードとテストは作業ツリーとハッシュが一致。`git diff --check HEAD` で指摘なし。
- リリース前に本番規模で索引作成の所要時間・ロック・空き容量と日次抽出の実行計画を確認し、アプリより先に V1.0.7 を適用する。
