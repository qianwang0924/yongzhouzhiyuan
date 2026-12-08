package cn.iocoder.yudao.module.edu.service.permission;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ScopeGrantReqVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OrganizationScopeGrantReqVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.DepartmentOptionVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ScopePageReqVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.ScopeAssignmentDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.OrgScopeAssignmentDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.OrgUnitDO;
import cn.iocoder.yudao.module.edu.dal.mysql.AcademicYearMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.ScopeAssignmentMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.OrgScopeAssignmentMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.OrgUnitMapper;
import cn.iocoder.yudao.module.edu.enums.EduPermission;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.RoleDO;
import cn.iocoder.yudao.module.system.enums.permission.RoleTypeEnum;
import cn.iocoder.yudao.module.system.service.permission.RoleService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;

@Service
@RequiredArgsConstructor
public class ScopeAdministrationService {
    private final EducationAuthorizationService authorization;
    private final ScopeAssignmentMapper assignments;
    private final AcademicYearMapper years;
    private final RoleService roles;
    private final OrgScopeAssignmentMapper organizationAssignments;
    private final OrgUnitMapper units;

    public PageResult<ScopeAssignmentDO> page(ScopePageReqVO request) {
        authorization.requireScopeAdmin(EduPermission.SCOPE_LIST);
        return assignments.selectPage(request, Wrappers.lambdaQuery(ScopeAssignmentDO.class)
                .eq(request.getRoleId() != null, ScopeAssignmentDO::getRoleId, request.getRoleId())
                .eq(request.getPermission() != null && !request.getPermission().isEmpty(),
                        ScopeAssignmentDO::getPermission, request.getPermission())
                .orderByDesc(ScopeAssignmentDO::getId));
    }

    @Transactional
    public long grant(ScopeGrantReqVO request) {
        authorization.requireScopeAdmin(EduPermission.SCOPE_GRANT);
        if (request.getAcademicYearId() != CalendarScope.TENANT && years.selectById(request.getAcademicYearId()) == null) {
            throw exception(INVALID_GRANT);
        }
        LocalDateTime expiration = validateGrant(request.getRoleId(), request.getPermission(), request.getExpiresOn(),
                EduPermission.CALENDAR);
        ScopeAssignmentDO grant = new ScopeAssignmentDO().setRoleId(request.getRoleId())
                .setPermission(request.getPermission()).setAcademicYearId(request.getAcademicYearId()).setExpiresAt(expiration);
        try {
            assignments.insert(grant);
        } catch (DuplicateKeyException e) {
            throw exception(DUPLICATE);
        }
        return grant.getId();
    }

    @Transactional
    public void revoke(Long id) {
        authorization.requireScopeAdmin(EduPermission.SCOPE_REVOKE);
        if (assignments.selectById(id) == null) {
            throw exception(RECORD_NOT_FOUND);
        }
        assignments.update(new ScopeAssignmentDO().setRevokedAt(LocalDateTime.now()), Wrappers.lambdaUpdate(ScopeAssignmentDO.class)
                .eq(ScopeAssignmentDO::getId, id).isNull(ScopeAssignmentDO::getRevokedAt));
    }

    public PageResult<OrgScopeAssignmentDO> pageOrganization(ScopePageReqVO request) {
        authorization.requireScopeAdmin(EduPermission.SCOPE_LIST);
        return organizationAssignments.selectPage(request, Wrappers.lambdaQuery(OrgScopeAssignmentDO.class)
                .eq(request.getRoleId() != null, OrgScopeAssignmentDO::getRoleId, request.getRoleId())
                .eq(request.getPermission() != null && !request.getPermission().isEmpty(),
                        OrgScopeAssignmentDO::getPermission, request.getPermission())
                .orderByDesc(OrgScopeAssignmentDO::getId));
    }

    public List<DepartmentOptionVO> collegeOptions(String keyword) {
        authorization.requireScopeAdmin(EduPermission.SCOPE_GRANT);
        return units.selectList(Wrappers.lambdaQuery(OrgUnitDO.class)
                        .isNull(OrgUnitDO::getParentId)
                        .like(keyword != null && !keyword.trim().isEmpty(), OrgUnitDO::getName, keyword)
                        .orderByAsc(OrgUnitDO::getName)
                        .last("LIMIT 100"))
                .stream().map(unit -> new DepartmentOptionVO(unit.getId(), unit.getName())).collect(Collectors.toList());
    }

    @Transactional
    public long grantOrganization(OrganizationScopeGrantReqVO request) {
        authorization.requireScopeAdmin(EduPermission.SCOPE_GRANT);
        if (request.getCollegeId() != OrganizationScope.TENANT) {
            OrgUnitDO college = units.selectById(request.getCollegeId());
            if (college == null || college.getParentId() != null) {
                throw exception(INVALID_GRANT);
            }
        }
        LocalDateTime expiration = validateGrant(request.getRoleId(), request.getPermission(), request.getExpiresOn(),
                EduPermission.COLLEGE_SCOPED);
        OrgScopeAssignmentDO grant = new OrgScopeAssignmentDO().setRoleId(request.getRoleId())
                .setPermission(request.getPermission()).setCollegeId(request.getCollegeId()).setExpiresAt(expiration);
        try {
            organizationAssignments.insert(grant);
        } catch (DuplicateKeyException e) {
            throw exception(DUPLICATE);
        }
        return grant.getId();
    }

    @Transactional
    public void revokeOrganization(Long id) {
        authorization.requireScopeAdmin(EduPermission.SCOPE_REVOKE);
        if (organizationAssignments.selectById(id) == null) {
            throw exception(RECORD_NOT_FOUND);
        }
        organizationAssignments.update(new OrgScopeAssignmentDO().setRevokedAt(LocalDateTime.now()),
                Wrappers.lambdaUpdate(OrgScopeAssignmentDO.class).eq(OrgScopeAssignmentDO::getId, id)
                        .isNull(OrgScopeAssignmentDO::getRevokedAt));
    }

    private LocalDateTime validateGrant(Long roleId, String permission, LocalDate expiresOn, List<String> permissions) {
        RoleDO role = roles.getRole(roleId);
        if (role == null || !RoleTypeEnum.CUSTOM.getType().equals(role.getType())
                || !CommonStatusEnum.ENABLE.getStatus().equals(role.getStatus())
                || !permissions.contains(permission) || !authorization.roleHasPermission(roleId, permission)
                || (expiresOn != null && (expiresOn.isBefore(LocalDate.now()) || expiresOn.getYear() > 9998))) {
            throw exception(INVALID_GRANT);
        }
        return expiresOn == null ? null : expiresOn.plusDays(1).atStartOfDay();
    }
}
