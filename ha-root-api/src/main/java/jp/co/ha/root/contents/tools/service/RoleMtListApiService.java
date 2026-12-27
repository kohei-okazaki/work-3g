package jp.co.ha.root.contents.tools.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import jp.co.ha.business.tools.service.RoleCatalogService;
import jp.co.ha.db.entity.RootRoleMt;
import jp.co.ha.root.contents.tools.response.RoleMtListApiResponse;

/**
 * 管理者権限の選択肢の変換。
 *
 * @version 1.0.0
 */
@Service
public class RoleMtListApiService {

    /** 管理者権限の検索 */
    private final RoleCatalogService roleCatalogService;

    /**
     * 管理者権限の検索を行う業務サービスを受け取る。
     *
     * @param roleCatalogService
     *     管理者権限の検索
     */
    public RoleMtListApiService(RoleCatalogService roleCatalogService) {
        this.roleCatalogService = roleCatalogService;
    }

    /**
     * 選択肢をレスポンスに設定する。
     *
     * @param response
     *     設定先
     */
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
