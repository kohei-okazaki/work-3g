package jp.co.ha.root.contents.user.service.impl;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.AdministratorQueryService;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.root.contents.tools.response.RoleMtListApiResponse.Role;
import jp.co.ha.root.contents.user.response.UserRetrieveApiResponse;
import jp.co.ha.root.contents.user.service.AdministratorViewService;

/**
 * 管理者の照会結果の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class AdministratorViewServiceImpl implements AdministratorViewService {

    /** 権限付き管理者検索 */
    private final AdministratorQueryService searchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param searchService
     *     権限付き管理者検索
     */
    public AdministratorViewServiceImpl(AdministratorQueryService searchService) {
        this.searchService = searchService;
    }

    @Override
    public boolean populate(Long id, UserRetrieveApiResponse response) {
        List<CompositeRootUserInfo> entityList = searchService
                .findCompositeUserById(id);
        if (CollectionUtil.isEmpty(entityList)) {
            return false;
        }

        // 結合しているので権限情報以外はここから取得する
        CompositeRootUserInfo entity = entityList.getFirst();


        response.setSeqLoginId(id);
        response.setRoles(entityList.stream().map(e -> {
            Role role = new Role();
            role.setValue(e.role());
            role.setLabel(e.roleName());
            return role;
        }).collect(Collectors.toList()));
        response.setDeleteFlag(entity.deleteFlag() ? CommonFlag.TRUE.getValue()
                : CommonFlag.FALSE.getValue());
        BeanUtil.copy(entity, response);

        return true;
    }
}
