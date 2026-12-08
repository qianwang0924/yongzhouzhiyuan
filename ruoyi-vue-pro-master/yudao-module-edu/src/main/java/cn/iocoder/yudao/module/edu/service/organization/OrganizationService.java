package cn.iocoder.yudao.module.edu.service.organization;

import cn.iocoder.yudao.module.edu.service.EducationCode;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.edu.controller.admin.vo.DepartmentOptionVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OrganizationPageReqVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OrganizationRespVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OrganizationSaveReqVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.AdminClassDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.GradeLevelDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.MajorDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.OrgUnitDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.OrganizationRecordDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.StudentProfileDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.TeacherProfileDO;
import cn.iocoder.yudao.module.edu.dal.mysql.AdminClassMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.GradeLevelMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.MajorMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.OrgUnitMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.StudentProfileMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.TeacherProfileMapper;
import cn.iocoder.yudao.module.edu.enums.OrganizationKind;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationAuthorizationService;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationScope;
import cn.iocoder.yudao.module.system.controller.admin.dept.vo.dept.DeptListReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.DeptDO;
import cn.iocoder.yudao.module.system.service.dept.DeptService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;
import static cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService.denied;

@Service
@RequiredArgsConstructor
public class OrganizationService {
    private static final int COLLEGE = 1;
    private static final int OFFICE = 2;
    private static final int ACTIVE = 0;

    private final OrgUnitMapper units;
    private final MajorMapper majors;
    private final GradeLevelMapper grades;
    private final AdminClassMapper classes;
    private final StudentProfileMapper students;
    private final TeacherProfileMapper teachers;
    private final DeptService departments;
    private final OrganizationAuthorizationService authorization;

    public PageResult<OrganizationRespVO> page(OrganizationKind kind, OrganizationPageReqVO request) {
        return scopedPage(kind, request, authorization.scope(ORG_LIST));
    }

    public PageResult<OrganizationRespVO> scopedPage(OrganizationKind kind, OrganizationPageReqVO request,
                                                     OrganizationScope scope) {
        switch (kind) {
            case COLLEGE:
            case OFFICE:
                LambdaQueryWrapper<OrgUnitDO> unitQuery = unitQuery(kind, scope)
                        .eq(request.getCollegeId() != null, kind == OrganizationKind.COLLEGE
                                ? OrgUnitDO::getId : OrgUnitDO::getParentId, request.getCollegeId());
                return map(units.selectPage(request, filter(unitQuery, request,
                        OrgUnitDO::getName, OrgUnitDO::getCode, OrgUnitDO::getStatus, OrgUnitDO::getId)));
            case MAJOR:
                return map(majors.selectPage(request, filter(majorQuery(scope)
                                .eq(request.getCollegeId() != null, MajorDO::getCollegeId, request.getCollegeId()), request,
                        MajorDO::getName, MajorDO::getCode, MajorDO::getStatus, MajorDO::getId)));
            case GRADE:
                return map(grades.selectPage(request, filter(gradeQuery(scope), request,
                        GradeLevelDO::getName, null, GradeLevelDO::getStatus, GradeLevelDO::getId)));
            case ADMIN_CLASS:
                return map(classes.selectPage(request, filter(classQuery(scope)
                                .eq(request.getCollegeId() != null, AdminClassDO::getCollegeId, request.getCollegeId()), request,
                        AdminClassDO::getName, AdminClassDO::getCode, AdminClassDO::getStatus, AdminClassDO::getId)));
            default:
                throw exception(ORGANIZATION_INPUT);
        }
    }

    public OrganizationRespVO get(OrganizationKind kind, Long id) {
        return enrich(Collections.singletonList(find(kind, authorization.scope(ORG_QUERY), id))).get(0);
    }

    public Map<String, OrganizationScope> capabilities() {
        authorization.scope(ORG_LIST);
        Map<String, OrganizationScope> result = new LinkedHashMap<>();
        for (String action : Arrays.asList(ORG_QUERY, ORG_ADD, ORG_EDIT, ORG_DISABLE)) {
            try {
                result.put(action, authorization.scope(action));
            } catch (AccessDeniedException ignored) {
                // 页面仅展示当前用户具有的能力。
            }
        }
        return result;
    }

    public Map<OrganizationKind, Long> stats() {
        OrganizationScope scope = authorization.scope(ORG_STATS);
        Map<OrganizationKind, Long> result = new EnumMap<>(OrganizationKind.class);
        result.put(OrganizationKind.COLLEGE, units.selectCount(unitQuery(OrganizationKind.COLLEGE, scope)));
        result.put(OrganizationKind.OFFICE, units.selectCount(unitQuery(OrganizationKind.OFFICE, scope)));
        result.put(OrganizationKind.MAJOR, majors.selectCount(majorQuery(scope)));
        result.put(OrganizationKind.GRADE, grades.selectCount(gradeQuery(scope)));
        result.put(OrganizationKind.ADMIN_CLASS, classes.selectCount(classQuery(scope)));
        return result;
    }

    public List<DepartmentOptionVO> departmentOptions(Long collegeId) {
        OrganizationScope scope = authorization.scope(ORG_ADD);
        Long parentDept = null;
        if (collegeId == null) {
            requireTenant(scope);
        } else {
            OrgUnitDO college = (OrgUnitDO) find(OrganizationKind.COLLEGE, scope, collegeId);
            requireActive(college);
            parentDept = college.getDeptId();
        }
        Long parent = parentDept;
        Set<Long> linked = units.selectList(Wrappers.lambdaQuery(OrgUnitDO.class).select(OrgUnitDO::getDeptId))
                .stream().map(OrgUnitDO::getDeptId).collect(Collectors.toSet());
        return departments.getDeptList(new DeptListReqVO().setStatus(ACTIVE)).stream()
                .filter(dept -> parent == null || parent.equals(dept.getParentId()))
                .filter(dept -> !linked.contains(dept.getId()))
                .map(dept -> new DepartmentOptionVO(dept.getId(), dept.getName())).collect(Collectors.toList());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Long create(OrganizationKind kind, OrganizationSaveReqVO request) {
        OrganizationScope scope = authorization.scope(ORG_ADD);
        switch (kind) {
            case COLLEGE:
                requireTenant(scope);
                validateDepartment(request.getDeptId(), null);
                request.setName(departments.getDept(request.getDeptId()).getName());
                OrgUnitDO college = new OrgUnitDO().setKind(COLLEGE).setDeptId(request.getDeptId());
                return insert(units, college.setCode(EducationCode.issue(request.getCode(), "COL")), request);
            case OFFICE:
                OrgUnitDO parent = lockCollege(scope, request.getCollegeId());
                requireActive(parent);
                validateDepartment(parent.getDeptId(), null);
                validateDepartment(request.getDeptId(), parent.getDeptId());
                request.setName(departments.getDept(request.getDeptId()).getName());
                OrgUnitDO office = new OrgUnitDO().setKind(OFFICE).setParentId(parent.getId()).setDeptId(request.getDeptId());
                return insert(units, office.setCode(EducationCode.issue(request.getCode(), "OFF")), request);
            case MAJOR:
                OrgUnitDO owner = lockCollege(scope, request.getCollegeId());
                requireActive(owner);
                return insert(majors, new MajorDO().setCollegeId(owner.getId()).setCode(EducationCode.issue(request.getCode(), "MAJ")), request);
            case GRADE:
                requireTenant(scope);
                if (request.getEntryYear() == null) {
                    throw exception(ORGANIZATION_INPUT);
                }
                return insert(grades, new GradeLevelDO().setEntryYear(request.getEntryYear()), request);
            case ADMIN_CLASS:
                if (request.getMajorId() == null || request.getGradeLevelId() == null) {
                    throw exception(ORGANIZATION_INPUT);
                }
                MajorDO major = (MajorDO) find(OrganizationKind.MAJOR, scope, request.getMajorId());
                OrgUnitDO actualCollege = lockCollege(scope, major.getCollegeId());
                MajorDO lockedMajor = lockMajor(major.getId());
                GradeLevelDO grade = lockGrade(request.getGradeLevelId());
                requireActive(actualCollege);
                requireActive(lockedMajor);
                requireActive(grade);
                AdminClassDO entry = new AdminClassDO().setMajorId(lockedMajor.getId()).setCollegeId(actualCollege.getId())
                        .setGradeLevelId(grade.getId()).setCode(EducationCode.issue(request.getCode(), "ADM"));
                return insert(classes, entry, request);
            default:
                throw exception(ORGANIZATION_INPUT);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void update(OrganizationKind kind, Long id, OrganizationSaveReqVO request) {
        OrganizationScope scope = authorization.scope(ORG_EDIT);
        if (kind == OrganizationKind.GRADE) {
            requireTenant(scope);
        }
        OrganizationRecordDO record = find(kind, scope, id);
        // 业务编码与名称可维护；已被引用的归属与部门映射保持稳定。
        if (request.getDeptId() != null || request.getCollegeId() != null || request.getMajorId() != null
                || request.getGradeLevelId() != null || request.getEntryYear() != null) {
            throw exception(ORGANIZATION_INPUT);
        }
        try {
            switch (kind) {
                case COLLEGE:
                case OFFICE:
                    request.setName(departments.getDept(((OrgUnitDO) record).getDeptId()).getName());
                    units.updateById(named(new OrgUnitDO().setCode(request.getCode()), record, request));
                    break;
                case MAJOR:
                    majors.updateById(named(new MajorDO().setCode(request.getCode()), record, request));
                    break;
                case GRADE:
                    grades.updateById(named(new GradeLevelDO(), record, request));
                    break;
                case ADMIN_CLASS:
                    classes.updateById(named(new AdminClassDO().setCode(request.getCode()), record, request));
                    break;
                default:
                    throw exception(ORGANIZATION_INPUT);
            }
        } catch (DuplicateKeyException e) {
            throw exception(DUPLICATE);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setEnabled(OrganizationKind kind, Long id, boolean enabled) {
        OrganizationScope scope = authorization.scope(ORG_DISABLE);
        if (kind == OrganizationKind.GRADE) {
            requireTenant(scope);
        }
        OrganizationRecordDO record = find(kind, scope, id);
        int status = enabled ? ACTIVE : CommonStatusEnum.DISABLE.getStatus();
        switch (kind) {
            case COLLEGE:
                OrgUnitDO college = lockCollege(scope, id);
                if (enabled) {
                    validateDepartment(college.getDeptId(), null);
                } else if (units.selectCount(Wrappers.lambdaQuery(OrgUnitDO.class).eq(OrgUnitDO::getParentId, id)
                        .eq(OrgUnitDO::getStatus, ACTIVE)) > 0
                        || majors.selectCount(Wrappers.lambdaQuery(MajorDO.class).eq(MajorDO::getCollegeId, id)
                        .eq(MajorDO::getStatus, ACTIVE)) > 0) {
                    throw exception(ORGANIZATION_DEPENDENCY);
                }
                if (!enabled && teachers.selectCount(Wrappers.lambdaQuery(TeacherProfileDO.class)
                        .eq(TeacherProfileDO::getCollegeId, id).eq(TeacherProfileDO::getStatus, ACTIVE)) > 0) {
                    throw exception(ORGANIZATION_PROFILE_DEPENDENCY);
                }
                units.updateById(status(new OrgUnitDO(), id, status));
                break;
            case OFFICE:
                OrgUnitDO office = (OrgUnitDO) record;
                OrgUnitDO parent = lockCollege(scope, office.getParentId());
                if (enabled) {
                    requireActive(parent);
                    validateDepartment(parent.getDeptId(), null);
                    validateDepartment(office.getDeptId(), parent.getDeptId());
                } else if (teachers.selectCount(Wrappers.lambdaQuery(TeacherProfileDO.class)
                        .eq(TeacherProfileDO::getOfficeId, id).eq(TeacherProfileDO::getStatus, ACTIVE)) > 0) {
                    throw exception(ORGANIZATION_PROFILE_DEPENDENCY);
                }
                units.updateById(status(new OrgUnitDO(), id, status));
                break;
            case MAJOR:
                MajorDO major = (MajorDO) record;
                OrgUnitDO owner = lockCollege(scope, major.getCollegeId());
                lockMajor(id);
                if (enabled) {
                    requireActive(owner);
                } else if (classes.selectCount(Wrappers.lambdaQuery(AdminClassDO.class).eq(AdminClassDO::getMajorId, id)
                        .eq(AdminClassDO::getStatus, ACTIVE)) > 0) {
                    throw exception(ORGANIZATION_DEPENDENCY);
                }
                majors.updateById(status(new MajorDO(), id, status));
                break;
            case GRADE:
                lockGrade(id);
                if (!enabled && classes.selectCount(Wrappers.lambdaQuery(AdminClassDO.class)
                        .eq(AdminClassDO::getGradeLevelId, id).eq(AdminClassDO::getStatus, ACTIVE)) > 0) {
                    throw exception(ORGANIZATION_DEPENDENCY);
                }
                grades.updateById(status(new GradeLevelDO(), id, status));
                break;
            case ADMIN_CLASS:
                AdminClassDO entry = (AdminClassDO) record;
                OrgUnitDO classCollege = lockCollege(scope, entry.getCollegeId());
                MajorDO classMajor = lockMajor(entry.getMajorId());
                GradeLevelDO classGrade = lockGrade(entry.getGradeLevelId());
                if (enabled) {
                    requireActive(classCollege);
                    requireActive(classMajor);
                    requireActive(classGrade);
                } else if (students.selectCount(Wrappers.lambdaQuery(StudentProfileDO.class)
                        .eq(StudentProfileDO::getAdminClassId, id).eq(StudentProfileDO::getStatus, ACTIVE)) > 0) {
                    throw exception(ORGANIZATION_PROFILE_DEPENDENCY);
                }
                classes.updateById(status(new AdminClassDO(), id, status));
                break;
            default:
                throw exception(ORGANIZATION_INPUT);
        }
    }

    private OrganizationRecordDO find(OrganizationKind kind, OrganizationScope scope, Long id) {
        OrganizationRecordDO row;
        switch (kind) {
            case COLLEGE:
            case OFFICE:
                row = units.selectOne(unitQuery(kind, scope).eq(OrgUnitDO::getId, id));
                break;
            case MAJOR:
                row = majors.selectOne(majorQuery(scope).eq(MajorDO::getId, id));
                break;
            case GRADE:
                row = grades.selectOne(gradeQuery(scope).eq(GradeLevelDO::getId, id));
                break;
            case ADMIN_CLASS:
                row = classes.selectOne(classQuery(scope).eq(AdminClassDO::getId, id));
                break;
            default:
                throw exception(ORGANIZATION_INPUT);
        }
        if (row == null) {
            throw exception(RECORD_NOT_FOUND);
        }
        return row;
    }

    private OrgUnitDO lockCollege(OrganizationScope scope, Long id) {
        if (!scope.covers(id)) {
            throw denied();
        }
        OrgUnitDO college = units.selectOne(unitQuery(OrganizationKind.COLLEGE, scope)
                .eq(OrgUnitDO::getId, id).last("FOR UPDATE"));
        if (college == null) {
            throw exception(ORGANIZATION_PARENT);
        }
        return college;
    }

    private MajorDO lockMajor(Long id) {
        MajorDO major = majors.selectOne(Wrappers.lambdaQuery(MajorDO.class).eq(MajorDO::getId, id).last("FOR UPDATE"));
        if (major == null) {
            throw exception(ORGANIZATION_PARENT);
        }
        return major;
    }

    private GradeLevelDO lockGrade(Long id) {
        GradeLevelDO grade = grades.selectOne(Wrappers.lambdaQuery(GradeLevelDO.class)
                .eq(GradeLevelDO::getId, id).last("FOR UPDATE"));
        if (grade == null) {
            throw exception(ORGANIZATION_PARENT);
        }
        return grade;
    }

    private void validateDepartment(Long id, Long parentDept) {
        DeptDO department = id == null ? null : departments.getDept(id);
        if (department == null || !Objects.equals(department.getStatus(), ACTIVE)
                || (parentDept != null && !parentDept.equals(department.getParentId()))) {
            throw exception(ORGANIZATION_DEPT);
        }
    }

    private static LambdaQueryWrapper<OrgUnitDO> unitQuery(OrganizationKind kind, OrganizationScope scope) {
        boolean root = kind == OrganizationKind.COLLEGE;
        LambdaQueryWrapper<OrgUnitDO> query = Wrappers.lambdaQuery(OrgUnitDO.class)
                .eq(OrgUnitDO::getKind, root ? COLLEGE : OFFICE);
        scope.restrict(query, root ? OrgUnitDO::getId : OrgUnitDO::getParentId);
        return query;
    }

    private static LambdaQueryWrapper<MajorDO> majorQuery(OrganizationScope scope) {
        LambdaQueryWrapper<MajorDO> query = Wrappers.lambdaQuery(MajorDO.class);
        scope.restrict(query, MajorDO::getCollegeId);
        return query;
    }

    private static LambdaQueryWrapper<GradeLevelDO> gradeQuery(OrganizationScope scope) {
        return Wrappers.lambdaQuery(GradeLevelDO.class).apply(!scope.canReadSharedGrades(), "1 = 0");
    }

    private static LambdaQueryWrapper<AdminClassDO> classQuery(OrganizationScope scope) {
        LambdaQueryWrapper<AdminClassDO> query = Wrappers.lambdaQuery(AdminClassDO.class);
        scope.restrict(query, AdminClassDO::getCollegeId);
        return query;
    }

    private static <T> LambdaQueryWrapper<T> filter(LambdaQueryWrapper<T> query, OrganizationPageReqVO request,
            SFunction<T, String> name, SFunction<T, String> code, SFunction<T, Integer> state, SFunction<T, Long> id) {
        if (request.getKeyword() != null && !request.getKeyword().trim().isEmpty()) {
            String keyword = request.getKeyword().trim();
            query.and(q -> {
                q.like(name, keyword);
                if (code != null) {
                    q.or().like(code, keyword);
                }
            });
        }
        return query.eq(request.getStatus() != null, state, request.getStatus()).orderByDesc(id);
    }

    private static void requireTenant(OrganizationScope scope) {
        if (!scope.isTenantWide()) {
            throw denied();
        }
    }

    private static void requireActive(OrganizationRecordDO record) {
        if (!Objects.equals(record.getStatus(), ACTIVE)) {
            throw exception(ORGANIZATION_PARENT);
        }
    }

    private static <T extends OrganizationRecordDO> T status(T target, Long id, int status) {
        target.setId(id);
        target.setStatus(status);
        return target;
    }

    private static <T extends OrganizationRecordDO> T named(T target, OrganizationRecordDO source,
                                                             OrganizationSaveReqVO request) {
        target.setId(source.getId());
        target.setName(request.getName().trim());
        return target;
    }

    private static <T extends OrganizationRecordDO> Long insert(BaseMapper<T> mapper, T record,
                                                               OrganizationSaveReqVO request) {
        record.setName(request.getName().trim());
        record.setStatus(ACTIVE);
        try {
            mapper.insert(record);
        } catch (DuplicateKeyException e) {
            throw exception(DUPLICATE);
        }
        return record.getId();
    }

    private PageResult<OrganizationRespVO> map(PageResult<? extends OrganizationRecordDO> source) {
        return new PageResult<>(enrich(source.getList()), source.getTotal());
    }

    private List<OrganizationRespVO> enrich(List<? extends OrganizationRecordDO> records) {
        List<OrganizationRespVO> result = new ArrayList<>(records.size());
        for (OrganizationRecordDO record : records) {
            OrganizationRespVO row = BeanUtils.toBean(record, OrganizationRespVO.class);
            if (record instanceof OrgUnitDO) {
                row.setCollegeId(((OrgUnitDO) record).getParentId());
            }
            result.add(row);
        }
        Map<Long, String> collegeNames = names(result, OrganizationRespVO::getCollegeId, units::selectByIds);
        Map<Long, String> majorNames = names(result, OrganizationRespVO::getMajorId, majors::selectByIds);
        Map<Long, String> gradeNames = names(result, OrganizationRespVO::getGradeLevelId, grades::selectByIds);
        Set<Long> deptIds = result.stream().map(OrganizationRespVO::getDeptId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, DeptDO> deptMap = deptIds.isEmpty() ? Collections.emptyMap() : departments.getDeptMap(deptIds);
        for (OrganizationRespVO row : result) {
            row.setCollegeName(collegeNames.get(row.getCollegeId())).setMajorName(majorNames.get(row.getMajorId()))
                    .setGradeName(gradeNames.get(row.getGradeLevelId()));
            DeptDO dept = deptMap.get(row.getDeptId());
            if (dept != null) {
                row.setDeptName(dept.getName());
            }
        }
        return result;
    }

    private static <T extends OrganizationRecordDO> Map<Long, String> names(List<OrganizationRespVO> records,
            Function<OrganizationRespVO, Long> key, Function<Collection<Long>, List<T>> load) {
        Set<Long> ids = records.stream().map(key).filter(Objects::nonNull).collect(Collectors.toSet());
        return ids.isEmpty() ? Collections.emptyMap() : load.apply(ids).stream()
                .collect(Collectors.toMap(OrganizationRecordDO::getId, OrganizationRecordDO::getName));
    }
}
