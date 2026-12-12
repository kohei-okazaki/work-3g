package jp.co.ha.dashboard.healthinfo.form;

import jakarta.validation.constraints.NotNull;

import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.common.log.annotation.Ignore;
import jp.co.ha.common.web.form.BaseForm;

/**
 * 健康情報ファイル入力画面フォームクラス
 *
 * @version 1.0.0
 */
public class HealthInfoFileForm implements BaseForm {

    /** アップロードファイル */
    @Ignore
    @NotNull(message = "アップロードファイルが未入力です")
    private MultipartFile multipartFile;

    /**
     * アップロードファイルを返す
     *
     * @return アップロードファイル
     */
    public MultipartFile getMultipartFile() {
        return multipartFile;
    }

    /**
     * アップロードファイルを設定する
     *
     * @param multipartFile
     *     アップロードファイル
     */
    public void setMultipartFile(MultipartFile multipartFile) {
        this.multipartFile = multipartFile;
    }

}
