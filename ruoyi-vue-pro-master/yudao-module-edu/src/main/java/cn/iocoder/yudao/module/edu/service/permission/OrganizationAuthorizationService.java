package cn.iocoder.yudao.module.edu.service.permission;

import cn.iocoder.yudao.module.edu.dal.dataobject.OrgScopeAssignmentDO;
import cn.iocoder.yudao.module.edu.dal.mysql.OrgScopeAssignmentMapper;
import cn.iocoder.yudao.module.edu.enums.EduPermission;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService.denied;

@Service
@RequiredArgsConstructor
public class OrganizationAuthorizationService {
    private final EducationAuthorizationService authorization;
    private final OrgScopeAssignmentMapper assignments;

    public OrganizationScope scope(String permission) {
        if (!EduPermission.COLLEGE_SCOPED.contains(permission)) {
            throw denied();
        }
        return new OrganizationScope(authorization.resolveScope(permission, roleIds -> assignments.selectList(
                Wrappers.lambdaQuery(OrgScopeAssignmentDO.class)
                        .in(OrgScopeAssignmentDO::getRoleId, roleIds)
                        .eq(OrgScopeAssignmentDO::getPermission, permission)
                        .isNull(OrgScopeAssignmentDO::getRevokedAt)
                        .and(q -> q.isNull(OrgScopeAssignmentDO::getExpiresAt)
                                .or().gt(OrgScopeAssignmentDO::getExpiresAt, LocalDateTime.now())))
                .stream().map(OrgScopeAssignmentDO::getCollegeId).collect(Collectors.toSet())));
    }
}
