package cn.iocoder.yudao.module.edu.service.permission;

import cn.iocoder.yudao.framework.datapermission.core.util.DataPermissionUtils;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.DeptDO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.RoleDO;
import cn.iocoder.yudao.module.system.enums.permission.DataScopeEnum;
import cn.iocoder.yudao.module.system.service.dept.DeptService;
import cn.iocoder.yudao.module.system.service.permission.RoleService;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import static cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils.getLoginUserId;

@Service
@RequiredArgsConstructor
public class TeachingTaskAuthorization {
    private final EducationAuthorizationService authorization;
    private final AdminUserService users;
    private final DeptService departments;
    private final RoleService roles;

    public OrganizationScope departments(String permission) {
        return new OrganizationScope(authorization.resolveScope(permission, roleIds -> {
            Long home = users.getUser(getLoginUserId()).getDeptId();
            Set<Long> permitted = new HashSet<>();
            for (RoleDO role : roles.getRoleList(roleIds)) {
                Integer scope = role.getDataScope();
                if (DataScopeEnum.ALL.getScope().equals(scope)) {
                    return Collections.singleton(OrganizationScope.TENANT);
                }
                if (DataScopeEnum.DEPT_CUSTOM.getScope().equals(scope) && role.getDataScopeDeptIds() != null) {
                    role.getDataScopeDeptIds().stream().filter(id -> id != null && id > 0).forEach(permitted::add);
                }
                if (home != null && home > 0 && (DataScopeEnum.DEPT_CUSTOM.getScope().equals(scope)
                        || DataScopeEnum.DEPT_ONLY.getScope().equals(scope)
                        || DataScopeEnum.DEPT_AND_CHILD.getScope().equals(scope))) {
                    permitted.add(home);
                }
                if (home != null && home > 0 && DataScopeEnum.DEPT_AND_CHILD.getScope().equals(scope)) {
                    DataPermissionUtils.executeIgnore(() -> departments.getChildDeptList(home))
                            .stream().map(DeptDO::getId).filter(Objects::nonNull).forEach(permitted::add);
                }
            }
            return permitted;
        }));
    }
}
