package cn.iocoder.yudao.module.edu.service.permission;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.edu.dal.dataobject.ScopeAssignmentDO;
import cn.iocoder.yudao.module.edu.dal.mysql.ScopeAssignmentMapper;
import cn.iocoder.yudao.module.edu.enums.EduPermission;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.MenuDO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.RoleDO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.enums.permission.RoleCodeEnum;
import cn.iocoder.yudao.module.system.enums.permission.RoleTypeEnum;
import cn.iocoder.yudao.module.system.service.permission.MenuService;
import cn.iocoder.yudao.module.system.service.permission.PermissionService;
import cn.iocoder.yudao.module.system.service.permission.RoleService;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EducationAuthorizationService {
    private final PermissionService permissionService;
    private final RoleService roleService;
    private final MenuService menuService;
    private final AdminUserService userService;
    private final ScopeAssignmentMapper assignments;

    public CalendarScope calendarScope(String permission) {
        if (!EduPermission.CALENDAR.contains(permission)) {
            throw denied();
        }
        return new CalendarScope(resolveScope(permission, eligible -> assignments.selectList(Wrappers.lambdaQuery(ScopeAssignmentDO.class)
                        .in(ScopeAssignmentDO::getRoleId, eligible)
                        .eq(ScopeAssignmentDO::getPermission, permission)
                        .isNull(ScopeAssignmentDO::getRevokedAt)
                        .and(q -> q.isNull(ScopeAssignmentDO::getExpiresAt)
                                .or().gt(ScopeAssignmentDO::getExpiresAt, LocalDateTime.now())))
                .stream().map(ScopeAssignmentDO::getAcademicYearId).collect(Collectors.toSet())));
    }

    Set<Long> resolveScope(String permission, Function<Set<Long>, Set<Long>> findTargets) {
        List<RoleDO> roles = activeRoles();
        if (roles.stream().anyMatch(this::builtInSuperAdmin)) {
            return Collections.singleton(CalendarScope.TENANT);
        }
        Set<Long> eligible = roles.stream()
                .filter(role -> roleHasPermission(role.getId(), permission))
                .map(RoleDO::getId).collect(Collectors.toSet());
        if (eligible.isEmpty()) {
            throw denied();
        }
        return findTargets.apply(eligible);
    }

    public void requireFunction(String permission) {
        resolveScope(permission, eligible -> Collections.emptySet());
    }

    public void requireScopeAdmin(String permission) {
        if (!EduPermission.SCOPE_LIST.equals(permission) && !EduPermission.SCOPE_GRANT.equals(permission)
                && !EduPermission.SCOPE_REVOKE.equals(permission)) {
            throw denied();
        }
        boolean allowed = activeRoles().stream().anyMatch(role -> builtInSuperAdmin(role) ||
                (RoleTypeEnum.SYSTEM.getType().equals(role.getType())
                        && RoleCodeEnum.TENANT_ADMIN.getCode().equals(role.getCode())
                        && roleHasPermission(role.getId(), permission)));
        if (!allowed) {
            throw denied();
        }
    }

    public boolean roleHasPermission(Long roleId, String permission) {
        Set<Long> menuIds = permissionService.getRoleMenuListByRoleId(roleId);
        return !menuIds.isEmpty() && menuService.getMenuList(menuIds).stream()
                .filter(menu -> CommonStatusEnum.ENABLE.getStatus().equals(menu.getStatus()))
                .map(MenuDO::getPermission).anyMatch(permission::equals);
    }

    private List<RoleDO> activeRoles() {
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        Long tenant = TenantContextHolder.getTenantId();
        // 教学管理仅限令牌所属租户。框架的跨租户访问能力不扩展到教学接口。
        if (user == null || tenant == null || TenantContextHolder.isIgnore()
                || !Objects.equals(tenant, user.getTenantId())) {
            throw denied();
        }
        AdminUserDO account = userService.getUser(user.getId());
        if (account == null || !CommonStatusEnum.ENABLE.getStatus().equals(account.getStatus())) {
            throw denied();
        }
        // 使用权威角色与菜单关系。缓存中的 RBAC 结果不能延长失效的教学授权。
        Set<Long> ids = permissionService.getUserRoleIdListByUserId(user.getId());
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }
        return roleService.getRoleList(ids).stream()
                .filter(role -> CommonStatusEnum.ENABLE.getStatus().equals(role.getStatus()))
                .collect(Collectors.toList());
    }

    private boolean builtInSuperAdmin(RoleDO role) {
        return RoleTypeEnum.SYSTEM.getType().equals(role.getType()) && RoleCodeEnum.isSuperAdmin(role.getCode());
    }

    public static AccessDeniedException denied() {
        return new AccessDeniedException("没有相应教学权限");
    }
}
