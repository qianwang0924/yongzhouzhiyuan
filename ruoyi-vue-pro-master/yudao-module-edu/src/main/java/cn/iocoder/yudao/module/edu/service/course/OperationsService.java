package cn.iocoder.yudao.module.edu.service.course;

import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OperationsVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.SemesterDO;
import cn.iocoder.yudao.module.edu.dal.mysql.OperationsMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.SemesterMapper;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationAuthorizationService;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationScope;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Set;

import static cn.iocoder.yudao.module.edu.enums.EduPermission.OPERATIONS_QUERY;

@Service
@RequiredArgsConstructor
public class OperationsService {
    private final OrganizationAuthorizationService authorization;
    private final OperationsMapper operations;
    private final SemesterMapper semesters;

    public OperationsVO.Report report(Long collegeId, Long majorId, Long semesterId) {
        OrganizationScope scope = authorization.scope(OPERATIONS_QUERY);
        OperationsVO.Report report = new OperationsVO.Report();
        if (scope.getCollegeIds().isEmpty() || (collegeId != null && !scope.covers(collegeId))) return report;
        Long tenantId = TenantContextHolder.getRequiredTenantId();
        Set<Long> colleges = scope.isTenantWide() ? null : scope.getCollegeIds();
        return report.setTotals(operations.totals(tenantId, colleges, collegeId, majorId, semesterId))
                .setGroups(operations.groups(tenantId, colleges, collegeId, majorId, semesterId))
                .setTeachers(operations.teachers(tenantId, colleges, collegeId, majorId, semesterId))
                .setSizes(operations.sizes(tenantId, colleges, collegeId, majorId, semesterId));
    }

    public OperationsVO.Overview overview() {
        OrganizationScope scope = authorization.scope(OPERATIONS_QUERY);
        if (scope.getCollegeIds().isEmpty()) return null;
        SemesterDO term = semesters.selectOne(Wrappers.lambdaQuery(SemesterDO.class)
                .eq(SemesterDO::getCurrentFlag, true).eq(SemesterDO::getStatus, 0));
        Long semesterId = term == null ? null : term.getId();
        return new OperationsVO.Overview().setSemesterId(semesterId).setSemesterName(term == null ? null : term.getName())
                .setTotals(operations.totals(TenantContextHolder.getRequiredTenantId(),
                        scope.isTenantWide() ? null : scope.getCollegeIds(), null, null, semesterId));
    }
}
