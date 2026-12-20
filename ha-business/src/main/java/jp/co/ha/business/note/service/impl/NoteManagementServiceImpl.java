package jp.co.ha.business.note.service.impl;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_NOSEP;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;

import org.springframework.stereotype.Service;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.db.crud.RootUserNoteInfoSearchService;
import jp.co.ha.business.db.crud.RootUserNoteInfoWriteService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.note.service.NoteManagementService;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.FileUtil.FileExtension;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.db.entity.RootUserNoteInfo;

/**
 * 管理者ノートと本文の管理の実装。
 *
 * @version 1.0.0
 */
@Service
public class NoteManagementServiceImpl implements NoteManagementService {

    /** 管理情報の書き込み */
    private final RootUserNoteInfoWriteService writes;
    /** 編集対象のメモを ID で取得するサービス */
    private final RootUserNoteInfoSearchService searchService;
    /** 編集後のメモ本文で S3 の既存ファイルを更新するコンポーネント */
    private final AwsS3Component s3;
    /** ノートの変更通知 */
    private final SlackApiComponent slack;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param writes
     *     管理情報の書き込み
     * @param searchService
     *     編集対象のメモを ID で取得するサービス
     * @param s3
     *     編集後のメモ本文で S3 の既存ファイルを更新するコンポーネント
     * @param slack
     *     ノートの変更通知
     */
    NoteManagementServiceImpl(RootUserNoteInfoWriteService writes,
            RootUserNoteInfoSearchService searchService,
            AwsS3Component s3,
            SlackApiComponent slack) {
        this.writes = writes;
        this.searchService = searchService;
        this.s3 = s3;
        this.slack = slack;
    }

    @Override
    public void create(Long loginId, String title, String detail) throws BaseException {

        // S3キーを取得
        String s3Key = getS3Key(loginId);
        s3.putFile(s3Key, detail);

        RootUserNoteInfo entity = new RootUserNoteInfo();
        entity.setS3Key(s3Key);
        entity.setDeleteFlag(false);
        entity.setSeqRootLoginInfoId(loginId);
        entity.setTitle(title);

        // 管理者サイトユーザメモ情報を登録
        writes.create(entity);
        // Slack通知
        slack.sendFile(ContentType.ROOT, detail.getBytes(), s3Key,
                "メモ登録", "メモ情報ID=" + entity.getSeqRootUserNoteInfoId() + ", S3キー=" + s3Key
                        + "を登録.");

    }

    @Override
    public boolean edit(Long id, String title, String detail) throws BaseException {

        Optional<RootUserNoteInfo> optional = searchService
                .findById(id);
        if (!optional.isPresent()) {
            return false;
        }

        // 管理者サイトユーザメモ情報更新
        RootUserNoteInfo entity = new RootUserNoteInfo();
        entity.setSeqRootUserNoteInfoId(id);
        entity.setTitle(title);
        writes.updateById(entity);

        String s3Key = optional.get().getS3Key();
        // メモファイルの更新
        s3.putFile(s3Key, detail);

        // Slack通知
        slack.sendFile(ContentType.ROOT, detail.getBytes(), s3Key,
                "メモ編集", "メモ情報ID=" + id + ", S3キー=" + s3Key + "を編集.");

        return true;
    }

    @Override
    public boolean delete(Long id) {

        // 管理者サイトユーザメモ情報を検索
        Optional<RootUserNoteInfo> optional = searchService
                .findById(id);
        if (!optional.isPresent()) {
            return false;
        }

        // メモ情報を論理削除
        RootUserNoteInfo entity = optional.get();
        entity.setDeleteFlag(true);
        writes.updateById(entity);

        // Slack通知
        slack.send(ContentType.ROOT,
                "メモ情報ID=" + id + ", S3キー=" + entity.getS3Key()
                        + "を削除.");

        return true;
    }

    @Override
    public List<RootUserNoteInfo> find(Long id, SelectOption option) {
        return searchService.findBySeqLoginId(id, option);
    }

    @Override
    public long count(Long id) {
        return searchService.countBySeqLoginId(id);
    }

    @Override
    public String detail(RootUserNoteInfo note) throws BaseException {
        return getDetail(note.getS3Key());
    }

    /**
     * 指定した管理者サイトログイン情報IDからS3キーを返す
     *
     * @param seqRootLoginInfoId
     *     管理者サイトログイン情報ID
     * @return S3キー
     */
    private String getS3Key(Long seqRootLoginInfoId) {
        return new StringJoiner(StringUtil.THRASH)
                .add(AwsS3Key.NOTE_FILE.getValue())
                .add(seqRootLoginInfoId.toString())
                .add(DateTimeUtil.toString(DateTimeUtil.getSysDate(),
                        YYYYMMDDHHMMSS_NOSEP) + FileExtension.TEXT)
                .toString();
    }

    /**
     * S3キーより、メモ内容を返す
     *
     * @param s3Key
     *     S3キー
     * @return メモ内容
     * @throws BaseException
     *     メモ内容の取得に失敗した場合
     * @throws BusinessException
     *     取得したメモ本文を読み込めない場合
     */
    private String getDetail(String s3Key) throws BaseException {

        try (InputStream is = s3.getS3ObjectByKey(s3Key);
                Reader r = new InputStreamReader(is);
                BufferedReader br = new BufferedReader(r)) {

            StringBuilder sb = new StringBuilder();
            String line = null;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();

        } catch (IOException e) {
            throw new BusinessException(e);
        }
    }
}
