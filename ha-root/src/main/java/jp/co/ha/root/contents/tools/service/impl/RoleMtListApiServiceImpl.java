package jp.co.ha.root.contents.tools.service.impl;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import jp.co.ha.business.tools.service.RoleCatalogService;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.root.contents.tools.response.RoleMtListApiResponse;
import jp.co.ha.root.contents.tools.service.RoleMtListApiService;

/**
 * 管理者権限の選択肢の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class RoleMtListApiServiceImpl implements RoleMtListApiService {

    /** 管理者権限の検索 */
    private final RoleCatalogService roleCatalogService;

    /**
     * 管理者権限の検索を行う業務サービスを受け取る。
     *
     * @param roleCatalogService
     *     管理者権限の検索
     */
    public RoleMtListApiServiceImpl(RoleCatalogService roleCatalogService) {
        this.roleCatalogService = roleCatalogService;
    }

    @Override
    public void roles(RoleMtListApiResponse response) {
        List<RootRoleMt> roleList = roleCatalogService.findAll();

        response.setRoles(roleList.stream().map(e -> {
            RoleMtListApiResponse.Role role = new RoleMtListApiResponse.Role();
            role.setValue(e.getRole());
            role.setLabel(e.getRoleName());
            return role;
        }).collect(Collectors.toList()));
    }
}
