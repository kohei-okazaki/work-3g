package jp.co.ha.root.contents.user.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.service.RootUserQueryService;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.root.contents.tools.response.RoleMtListApiResponse.Role;
import jp.co.ha.root.contents.user.response.UserRetrieveApiResponse;

/**
 * 管理者の照会結果の変換。
 *
 * @version 1.0.0
 */
@Service
public class RootUserRetrieveService {

    /** 権限付き管理者検索 */
    private final RootUserQueryService rootUserQueryService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param rootUserQueryService
     *     権限付き管理者検索
     */
    public RootUserRetrieveService(RootUserQueryService rootUserQueryService) {
        this.rootUserQueryService = rootUserQueryService;
    }

    /**
     * 管理者と権限をレスポンスに設定する。
     *
     * @param seqLoginId
     *     管理者サイトユーザログイン情報ID
     * @param response
     *     設定先
     * @return 管理者が存在する場合は true
     */
    public boolean populate(Long seqLoginId, UserRetrieveApiResponse response) {
        List<CompositeRootUserInfo> entityList = rootUserQueryService
                .findWithRolesById(seqLoginId);
        if (CollectionUtil.isEmpty(entityList)) {
            return false;
        }

        // 結合しているので権限情報以外はここから取得する
        CompositeRootUserInfo entity = entityList.getFirst();


        response.setSeqLoginId(seqLoginId);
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
