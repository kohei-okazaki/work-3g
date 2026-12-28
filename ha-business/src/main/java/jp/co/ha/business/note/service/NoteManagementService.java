package jp.co.ha.business.note.service;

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
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.FileUtil.FileExtension;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.db.entity.RootUserNoteInfo;

/**
 * 管理者ノートと本文の管理。
 *
 * @version 1.0.0
 */
@Service
public class NoteManagementService {

    /** 管理情報の書き込み */
    private final RootUserNoteInfoWriteService rootUserNoteInfoWriteService;
    /** 編集対象のメモをメモユーザ情報IDで取得するサービス */
    private final RootUserNoteInfoSearchService rootUserNoteInfoSearchService;
    /** 編集後のメモ本文で S3 の既存ファイルを更新するコンポーネント */
    private final AwsS3Component s3;
    /** ノートの変更通知 */
    private final SlackApiComponent slack;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootUserNoteInfoWriteService
     *     管理情報の書き込み
     * @param rootUserNoteInfoSearchService
     *     編集対象のメモをメモユーザ情報IDで取得するサービス
     * @param s3
     *     編集後のメモ本文で S3 の既存ファイルを更新するコンポーネント
     * @param slack
     *     ノートの変更通知
     */
    NoteManagementService(RootUserNoteInfoWriteService rootUserNoteInfoWriteService,
            RootUserNoteInfoSearchService rootUserNoteInfoSearchService,
            AwsS3Component s3,
            SlackApiComponent slack) {
        this.rootUserNoteInfoWriteService = rootUserNoteInfoWriteService;
        this.rootUserNoteInfoSearchService = rootUserNoteInfoSearchService;
        this.s3 = s3;
        this.slack = slack;
    }

    /**
     * ノート本文、管理情報、通知の順に処理する。
     *
     * @param seqRootLoginInfoId
     *     管理者サイトユーザログイン情報ID
     * @param title
     *     タイトル
     * @param detail
     *     本文
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public void create(Long seqRootLoginInfoId, String title, String detail) throws BaseException {

        // S3キーを取得
        String s3Key = getS3Key(seqRootLoginInfoId);
        s3.putFile(s3Key, detail);

        RootUserNoteInfo entity = new RootUserNoteInfo();
        entity.setS3Key(s3Key);
        entity.setDeleteFlag(false);
        entity.setSeqRootLoginInfoId(seqRootLoginInfoId);
        entity.setTitle(title);

        // 管理者サイトユーザメモ情報を登録
        rootUserNoteInfoWriteService.create(entity);
        // Slack通知
        slack.sendFile(ContentType.ROOT, detail.getBytes(), s3Key,
                "メモ登録", "メモ情報ID=" + entity.getSeqRootUserNoteInfoId() + ", S3キー=" + s3Key
                        + "を登録.");

    }

    /**
     * 登録済みのノートのタイトルと本文を変更する。
     *
     * @param ownerId
     *     セッションで認証した管理者ログインID
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     * @param title
     *     タイトル
     * @param detail
     *     本文
     * @return 本人のメモがあれば true
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public boolean edit(Long ownerId, Long seqRootUserNoteInfoId, String title, String detail) throws BaseException {

        Optional<RootUserNoteInfo> optional = rootUserNoteInfoSearchService
                .findById(seqRootUserNoteInfoId)
                .filter(note -> ownerId.equals(note.getSeqRootLoginInfoId()));
        if (!optional.isPresent()) {
            return false;
        }

        // 管理者サイトユーザメモ情報更新
        RootUserNoteInfo entity = new RootUserNoteInfo();
        entity.setSeqRootUserNoteInfoId(seqRootUserNoteInfoId);
        entity.setTitle(title);
        rootUserNoteInfoWriteService.updateById(entity);

        String s3Key = optional.get().getS3Key();
        // メモファイルの更新
        s3.putFile(s3Key, detail);

        // Slack通知
        slack.sendFile(ContentType.ROOT, detail.getBytes(), s3Key,
                "メモ編集", "メモ情報ID=" + seqRootUserNoteInfoId + ", S3キー=" + s3Key + "を編集.");

        return true;
    }

    /**
     * ノートを論理削除する。
     *
     * @param ownerId
     *     セッションで認証した管理者ログインID
     * @param seqRootUserNoteInfoId
     *     メモユーザ情報ID
     * @return 本人のメモがあれば true
     */
    public boolean delete(Long ownerId, Long seqRootUserNoteInfoId) {

        // 管理者サイトユーザメモ情報を検索
        Optional<RootUserNoteInfo> optional = rootUserNoteInfoSearchService
                .findById(seqRootUserNoteInfoId)
                .filter(note -> ownerId.equals(note.getSeqRootLoginInfoId()));
        if (!optional.isPresent()) {
            return false;
        }

        // メモ情報を論理削除
        RootUserNoteInfo entity = optional.get();
        entity.setDeleteFlag(true);
        rootUserNoteInfoWriteService.updateById(entity);

        // Slack通知
        slack.send(ContentType.ROOT,
                "メモ情報ID=" + seqRootUserNoteInfoId + ", S3キー=" + entity.getS3Key()
                        + "を削除.");

        return true;
    }

    /**
     * 管理者のノートを検索する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @param option
     *     並び順と取得範囲
     * @return ノート一覧
     */
    public List<RootUserNoteInfo> find(Long seqLoginId, SelectOption option) {
        return rootUserNoteInfoSearchService.findBySeqLoginId(seqLoginId, option);
    }

    /**
     * 管理者のノートを集計する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @return 件数
     */
    public long count(Long seqLoginId) {
        return rootUserNoteInfoSearchService.countBySeqLoginId(seqLoginId);
    }

    /**
     * ノートの本文を取得する。
     *
     * @param note
     *     管理情報
     * @return 本文
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public String detail(RootUserNoteInfo note) throws BaseException {
        return getDetail(note.getS3Key());
    }

    /**
     * 指定した管理者サイトユーザログイン情報IDからS3キーを返す
     *
     * @param seqRootLoginInfoId
     *     管理者サイトユーザログイン情報ID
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
