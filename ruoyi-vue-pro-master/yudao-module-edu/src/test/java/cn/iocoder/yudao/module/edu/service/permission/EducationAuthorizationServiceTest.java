package cn.iocoder.yudao.module.edu.service.permission;

import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.edu.dal.dataobject.ScopeAssignmentDO;
import cn.iocoder.yudao.module.edu.dal.mysql.ScopeAssignmentMapper;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.MenuDO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.RoleDO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.service.permission.MenuService;
import cn.iocoder.yudao.module.system.service.permission.PermissionService;
import cn.iocoder.yudao.module.system.service.permission.RoleService;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EducationAuthorizationServiceTest {
    private final PermissionService permissions = mock(PermissionService.class);
    private final RoleService roles = mock(RoleService.class);
    private final MenuService menus = mock(MenuService.class);
    private final AdminUserService users = mock(AdminUserService.class);
    private final ScopeAssignmentMapper mapper = mock(ScopeAssignmentMapper.class);
    private final EducationAuthorizationService service =
            new EducationAuthorizationService(permissions, roles, menus, users, mapper);

    @BeforeEach
    void setUp() {
        LoginUser login = new LoginUser().setId(5L).setTenantId(1L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                login, null, Collections.emptyList()));
        TenantContextHolder.setTenantId(1L);
        when(users.getUser(5L)).thenReturn(new AdminUserDO().setStatus(0));
        Configuration configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), ScopeAssignmentDO.class);
    }

    @AfterEach
    void clearContext() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void twoRolesDoNotCrossCombine() {
        RoleDO edit = role(10L, "arbitrary_review", 2, 0);
        RoleDO view = role(20L, "arbitrary_audit", 2, 0);
        configureRoles(edit, view);
        menu(edit.getId(), 100L, EDIT, 0);
        menu(view.getId(), 200L, LIST, 0);
        when(mapper.selectList(any(Wrapper.class))).thenAnswer(call -> {
            LambdaQueryWrapper<?> query = call.getArgument(0);
            String condition = query.getSqlSegment().replace("`", "");
            assertTrue(condition.contains("revoked_at IS NULL"));
            assertTrue(condition.contains("expires_at"));
            assertTrue(query.getParamNameValuePairs().containsValue(EDIT));
            assertTrue(query.getParamNameValuePairs().containsValue(10L));
            assertFalse(query.getParamNameValuePairs().containsValue(20L));
            return Collections.singletonList(new ScopeAssignmentDO().setAcademicYearId(31L));
        });
        CalendarScope result = service.calendarScope(EDIT);
        assertTrue(result.coversYear(31));
        assertFalse(result.coversYear(32));
        assertFalse(result.coversTenant());
    }

    @Test
    void activeFunctionWithoutDataGrantReturnsEmptyScope() {
        configureRoles(role(10L, "new_code", 2, 0));
        menu(10L, 100L, LIST, 0);
        when(mapper.selectList(any(Wrapper.class))).thenReturn(Collections.emptyList());
        assertTrue(service.calendarScope(LIST).isEmpty());
    }

    @Test
    void disabledRoleOrMenuCannotAuthorize() {
        configureRoles(role(10L, "disabled_role", 2, 1), role(20L, "active_role", 2, 0));
        menu(10L, 100L, EDIT, 0);
        menu(20L, 200L, EDIT, 1);
        assertThrows(AccessDeniedException.class, () -> service.calendarScope(EDIT));
        verifyNoInteractions(mapper);
    }

    @Test
    void ordinaryRoleCannotAdministerGrants() {
        configureRoles(role(10L, "tenant_admin", 2, 0));
        menu(10L, 100L, SCOPE_GRANT, 0);
        assertThrows(AccessDeniedException.class, () -> service.requireScopeAdmin(SCOPE_GRANT));
    }

    @Test
    void superAdminIsLimitedToTheirOwnTenant() {
        configureRoles(role(10L, "super_admin", 1, 0));
        assertTrue(service.calendarScope(ARCHIVE).coversTenant());
        TenantContextHolder.setTenantId(2L);
        assertThrows(AccessDeniedException.class, () -> service.calendarScope(ARCHIVE));
    }

    @Test
    void ignoredTenantAndUnknownActionsAreRejected() {
        configureRoles(role(10L, "super_admin", 1, 0));
        assertThrows(AccessDeniedException.class, () -> service.calendarScope("edu:exam:publish"));
        TenantContextHolder.setIgnore(true);
        assertThrows(AccessDeniedException.class, () -> service.requireScopeAdmin(SCOPE_REVOKE));
    }

    private void configureRoles(RoleDO... current) {
        Long[] ids = Arrays.stream(current).map(RoleDO::getId).toArray(Long[]::new);
        when(permissions.getUserRoleIdListByUserId(5L)).thenReturn(new HashSet<>(Arrays.asList(ids)));
        when(roles.getRoleList(anyCollection())).thenReturn(Arrays.asList(current));
    }

    private void menu(Long roleId, Long menuId, String permission, int status) {
        when(permissions.getRoleMenuListByRoleId(roleId)).thenReturn(Collections.singleton(menuId));
        when(menus.getMenuList(eq(Collections.singleton(menuId))))
                .thenReturn(Collections.singletonList(new MenuDO().setPermission(permission).setStatus(status)));
    }

    private static RoleDO role(Long id, String code, int type, int status) {
        return new RoleDO().setId(id).setCode(code).setType(type).setStatus(status);
    }
}
