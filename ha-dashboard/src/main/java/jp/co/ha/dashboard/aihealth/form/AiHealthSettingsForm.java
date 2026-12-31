package jp.co.ha.dashboard.aihealth.form;

/**
 * 同意・撤回と定期分析の設定変更を分けて受け取る。
 *
 * @param operation
 *     同意・撤回・定期の有効化または無効化
 * @param generation
 *     表示時の同意世代
 * @param scheduleGeneration
 *     定期設定の世代
 * @param version
 *     表示した文面版
 * @param agreed
 *     本人が同意欄にチェックした場合はtrue
 * @version 1.0.0
 */
public record AiHealthSettingsForm(String operation, Long generation, Long scheduleGeneration,
        String version, Boolean agreed) {
}
