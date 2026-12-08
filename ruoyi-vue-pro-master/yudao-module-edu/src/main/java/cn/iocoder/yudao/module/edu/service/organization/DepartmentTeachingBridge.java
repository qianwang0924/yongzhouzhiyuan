package cn.iocoder.yudao.module.edu.service.organization;

import cn.iocoder.yudao.module.edu.dal.dataobject.OrgUnitDO;
import cn.iocoder.yudao.module.edu.dal.mysql.OrgUnitMapper;
import cn.iocoder.yudao.module.edu.enums.OrganizationKind;
import cn.iocoder.yudao.module.system.controller.admin.dept.vo.dept.DeptSaveReqVO;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;

@Aspect
@Component
@RequiredArgsConstructor
public class DepartmentTeachingBridge {
    private final OrgUnitMapper units;
    private final OrganizationService organizations;

    @Around("execution(* cn.iocoder.yudao.module.system.service.dept.DeptServiceImpl.updateDept(..))")
    @Transactional(rollbackFor = Exception.class)
    public Object update(ProceedingJoinPoint invocation) throws Throwable {
        DeptSaveReqVO form = (DeptSaveReqVO) invocation.getArgs()[0];
        OrgUnitDO linked = units.selectOne(Wrappers.lambdaQuery(OrgUnitDO.class).eq(OrgUnitDO::getDeptId, form.getId()));
        if (linked != null) {
            if (linked.getKind() == 2) {
                OrgUnitDO college = units.selectById(linked.getParentId());
                if (college == null || !Objects.equals(college.getDeptId(), form.getParentId())) {
                    throw exception(ORGANIZATION_DEPT);
                }
            }
            if (!Objects.equals(linked.getStatus(), form.getStatus()) && form.getStatus() != 0) {
                organizations.setEnabled(linked.getKind() == 1 ? OrganizationKind.COLLEGE : OrganizationKind.OFFICE,
                        linked.getId(), form.getStatus() == 0);
            }
        }
        Object result = invocation.proceed();
        if (linked != null) {
            if (!Objects.equals(linked.getStatus(), form.getStatus()) && form.getStatus() == 0) {
                organizations.setEnabled(linked.getKind() == 1 ? OrganizationKind.COLLEGE : OrganizationKind.OFFICE,
                        linked.getId(), true);
            }
            units.updateById(new OrgUnitDO().setId(linked.getId()).setName(form.getName()));
        }
        return result;
    }

    @Around("execution(* cn.iocoder.yudao.module.system.service.dept.DeptServiceImpl.deleteDept(..))"
            + " || execution(* cn.iocoder.yudao.module.system.service.dept.DeptServiceImpl.deleteDeptList(..))")
    @Transactional(rollbackFor = Exception.class)
    public Object delete(ProceedingJoinPoint invocation) throws Throwable {
        Object argument = invocation.getArgs()[0];
        Collection<?> ids = argument instanceof Collection ? (Collection<?>) argument : Collections.singleton(argument);
        if (!ids.isEmpty() && units.selectCount(Wrappers.lambdaQuery(OrgUnitDO.class).in(OrgUnitDO::getDeptId, ids)) > 0) {
            throw exception(ORGANIZATION_DEPENDENCY);
        }
        return invocation.proceed();
    }
}
