package jp.co.ha.root.contents.tools.service.impl;

import static jp.co.ha.common.db.SelectOption.SortType.ASC;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import jp.co.ha.business.tools.service.InquiryStatusMtSearchService;
import jp.co.ha.business.tools.service.RoleCatalogService;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.root.contents.tools.response.InquiryStatusMtListApiResponse;
import jp.co.ha.root.contents.tools.response.RoleMtListApiResponse;
import jp.co.ha.root.contents.tools.service.MasterService;

/**
 * 管理画面の選択肢の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class MasterServiceImpl implements MasterService {

    /** 権限検索 */
    private final RoleCatalogService roles;
    /** 状態検索 */
    private final InquiryStatusMtSearchService statuses;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param roles
     *     権限検索
     * @param statuses
     *     状態検索
     */
    public MasterServiceImpl(RoleCatalogService roles,
            InquiryStatusMtSearchService statuses) {
        this.roles = roles;
        this.statuses = statuses;
    }

    @Override
    public void roles(RoleMtListApiResponse response) {
        List<RootRoleMt> roleList = roles.findAll();

        response.setRoles(roleList.stream().map(e -> {
            RoleMtListApiResponse.Role role = new RoleMtListApiResponse.Role();
            role.setValue(e.getRole());
            role.setLabel(e.getRoleName());
            return role;
        }).collect(Collectors.toList()));

    }

    @Override
    public void statuses(InquiryStatusMtListApiResponse response) {
        List<InquiryStatusMt> list = statuses.findAll(SELECT_OPTION);


        response.setStatuses(list.stream().map(e -> {
            InquiryStatusMtListApiResponse.Status status = new InquiryStatusMtListApiResponse.Status();
            status.setLabel(e.getName());
            status.setValue(e.getInquiryStatus());
            return status;
        }).collect(Collectors.toList()));

    }

    /** 問い合わせ状態の表示順 */
    private static final SelectOption SELECT_OPTION = new SelectOptionBuilder()
            .orderBy("INQUIRY_STATUS", ASC).build();
}
