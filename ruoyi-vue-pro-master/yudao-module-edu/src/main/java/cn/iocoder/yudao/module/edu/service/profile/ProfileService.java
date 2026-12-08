package cn.iocoder.yudao.module.edu.service.profile;

import cn.iocoder.yudao.module.edu.service.EducationCode;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.edu.controller.admin.vo.DepartmentOptionVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ProfileVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.AdminClassDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.OrgUnitDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.ProfileDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.ProfileHistoryDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.StudentProfileDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.TeacherProfileDO;
import cn.iocoder.yudao.module.edu.dal.mysql.AdminClassMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.OrgUnitMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.ProfileHistoryMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.StudentProfileMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.TeacherProfileMapper;
import cn.iocoder.yudao.module.edu.enums.ProfileKind;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationAuthorizationService;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationScope;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserPageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.DeptDO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.service.dept.DeptService;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;
import static cn.iocoder.yudao.module.edu.enums.ProfileKind.STUDENT;
import static cn.iocoder.yudao.module.edu.enums.ProfileKind.TEACHER;
import static cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService.denied;

@Service
@RequiredArgsConstructor
public class ProfileService {
    private static final int ACTIVE = 0;
    private static final int DISABLED = 1;
    private static final int ARCHIVED = 2;

    private final TeacherProfileMapper teachers;
    private final StudentProfileMapper students;
    private final ProfileHistoryMapper history;
    private final OrgUnitMapper units;
    private final AdminClassMapper classes;
    private final AdminUserService users;
    private final DeptService departments;
    private final OrganizationAuthorizationService authorization;

    public PageResult<ProfileVO.Record> page(ProfileKind kind, ProfileVO.Filter filter) {
        return scopedPage(kind, filter, authorization.scope(PROFILE_LIST));
    }

    public long count(ProfileKind kind) {
        OrganizationScope scope = authorization.scope(PROFILE_LIST);
        if (kind == ProfileKind.TEACHER) {
            LambdaQueryWrapper<TeacherProfileDO> query = Wrappers.lambdaQuery(TeacherProfileDO.class);
            scope.restrict(query, TeacherProfileDO::getCollegeId);
            return teachers.selectCount(query);
        }
        LambdaQueryWrapper<StudentProfileDO> query = Wrappers.lambdaQuery(StudentProfileDO.class);
        scope.restrict(query, StudentProfileDO::getCollegeId);
        return students.selectCount(query);
    }

    public PageResult<ProfileVO.Record> scopedPage(ProfileKind kind, ProfileVO.Filter filter, OrganizationScope scope) {
        return kind == TEACHER ? page(filter, scope, teachers, TeacherProfileDO.class)
                : page(filter, scope, students, StudentProfileDO.class);
    }

    private <T extends ProfileDO> PageResult<ProfileVO.Record> page(ProfileVO.Filter filter, OrganizationScope scope,
            BaseMapperX<T> mapper, Class<T> type) {
        LambdaQueryWrapper<T> query = Wrappers.lambdaQuery(type)
                .eq(filter.getUserId() != null, ProfileDO::getUserId, filter.getUserId())
                .like(filter.getCode() != null && !filter.getCode().isEmpty(), ProfileDO::getCode, filter.getCode())
                .eq(filter.getCollegeId() != null, ProfileDO::getCollegeId, filter.getCollegeId())
                .eq(filter.getStatus() != null, ProfileDO::getStatus, filter.getStatus())
                .orderByDesc(ProfileDO::getId);
        scope.restrict(query, ProfileDO::getCollegeId);
        PageResult<T> page = mapper.selectPage(filter, query);
        return new PageResult<>(present(page.getList()), page.getTotal());
    }

    public ProfileVO.Record get(ProfileKind kind, Long id) {
        ProfileDO row = find(kind, id, authorization.scope(PROFILE_QUERY), false);
        return present(Collections.singletonList(row)).get(0);
    }

    public PageResult<ProfileVO.History> history(ProfileKind kind, Long id, PageParam page) {
        OrganizationScope scope = authorization.scope(PROFILE_QUERY);
        find(kind, id, scope, false);
        LambdaQueryWrapper<ProfileHistoryDO> query = Wrappers.lambdaQuery(ProfileHistoryDO.class)
                .eq(ProfileHistoryDO::getKind, kind).eq(ProfileHistoryDO::getProfileId, id)
                .orderByDesc(ProfileHistoryDO::getId);
        if (!scope.isTenantWide()) {
            query.in(ProfileHistoryDO::getToCollegeId, scope.getCollegeIds())
                    .and(q -> q.isNull(ProfileHistoryDO::getFromCollegeId)
                            .or().in(ProfileHistoryDO::getFromCollegeId, scope.getCollegeIds()));
        }
        PageResult<ProfileHistoryDO> result = history.selectPage(page, query);
        return new PageResult<>(BeanUtils.toBean(result.getList(), ProfileVO.History.class), result.getTotal());
    }

    public Map<String, OrganizationScope> capabilities() {
        authorization.scope(PROFILE_LIST);
        Map<String, OrganizationScope> result = new LinkedHashMap<>();
        for (String action : Arrays.asList(PROFILE_ADD, PROFILE_QUERY, PROFILE_EDIT, PROFILE_TRANSFER, PROFILE_STATE)) {
            try {
                result.put(action, authorization.scope(action));
            } catch (AccessDeniedException ignored) {
                // 按当前角色动作生成页面操作能力。
            }
        }
        return result;
    }

    public List<DepartmentOptionVO> colleges(String permission, String keyword) {
        if (!Arrays.asList(PROFILE_LIST, PROFILE_ADD, PROFILE_TRANSFER, BATCH_VALIDATE, BATCH_EXPORT).contains(permission)) {
            throw denied();
        }
        OrganizationScope scope = authorization.scope(permission);
        LambdaQueryWrapper<OrgUnitDO> query = Wrappers.lambdaQuery(OrgUnitDO.class).isNull(OrgUnitDO::getParentId)
                .eq(!PROFILE_LIST.equals(permission) && !BATCH_EXPORT.equals(permission), OrgUnitDO::getStatus, ACTIVE)
                .like(keyword != null && !keyword.isEmpty(), OrgUnitDO::getName, keyword)
                .orderByAsc(OrgUnitDO::getName, OrgUnitDO::getId).last("LIMIT 50");
        scope.restrict(query, OrgUnitDO::getId);
        return units.selectList(query).stream().map(row -> new DepartmentOptionVO(row.getId(), row.getName()))
                .collect(Collectors.toList());
    }

    public List<DepartmentOptionVO> unitOptions(ProfileKind kind, Long collegeId, String permission, String keyword) {
        if (!Arrays.asList(PROFILE_ADD, PROFILE_TRANSFER, BATCH_VALIDATE).contains(permission)) {
            throw denied();
        }
        requireCollege(collegeId, authorization.scope(permission), false, true);
        boolean search = keyword != null && !keyword.isEmpty();
        if (kind == TEACHER) {
            return units.selectList(Wrappers.lambdaQuery(OrgUnitDO.class).eq(OrgUnitDO::getParentId, collegeId)
                            .eq(OrgUnitDO::getStatus, ACTIVE).like(search, OrgUnitDO::getName, keyword)
                            .orderByAsc(OrgUnitDO::getName, OrgUnitDO::getId).last("LIMIT 50"))
                    .stream().map(row -> new DepartmentOptionVO(row.getId(), row.getName())).collect(Collectors.toList());
        }
        return classes.selectList(Wrappers.lambdaQuery(AdminClassDO.class).eq(AdminClassDO::getCollegeId, collegeId)
                        .eq(AdminClassDO::getStatus, ACTIVE)
                        .and(search, q -> q.like(AdminClassDO::getName, keyword).or().like(AdminClassDO::getCode, keyword))
                        .orderByAsc(AdminClassDO::getName, AdminClassDO::getId).last("LIMIT 50"))
                .stream().map(row -> new DepartmentOptionVO(row.getId(), row.getName() + "（" + row.getCode() + "）"))
                .collect(Collectors.toList());
    }

    public List<DepartmentOptionVO> accountOptions(Long collegeId, String username) {
        OrganizationScope scope = authorization.scope(PROFILE_ADD);
        OrgUnitDO college = requireCollege(collegeId, scope, false, true);
        UserPageReqVO filter = new UserPageReqVO();
        filter.setPageSize(25);
        filter.setStatus(ACTIVE);
        filter.setUsername(username);
        if (!scope.isTenantWide()) {
            filter.setDeptId(college.getDeptId());
        }
        return users.getUserPage(filter).getList().stream()
                .map(user -> new DepartmentOptionVO(user.getId(), user.getNickname() + "（" + user.getUsername() + "）"))
                .collect(Collectors.toList());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Long create(ProfileKind kind, ProfileVO.Create request) {
        return createForScope(kind, request, authorization.scope(PROFILE_ADD));
    }

    Long createForScope(ProfileKind kind, ProfileVO.Create request, OrganizationScope scope) {
        Destination target = destination(kind, request.getCollegeId(), request.getUnitId(), scope, true, true);
        AdminUserDO user = users.getUser(request.getUserId());
        if (!canBindAccount(user, target.college, scope)) {
            throw exception(PROFILE_ACCOUNT);
        }
        ProfileDO profile;
        validateFields(kind, request);
        if (kind == TEACHER) {
            TeacherProfileDO teacher = new TeacherProfileDO();
            teacher.setOfficeId(target.unitId);
            teacher.setTitle(cleanTitle(request.getTitle()));
            profile = teacher;
        } else {
            StudentProfileDO student = new StudentProfileDO();
            student.setAdminClassId(target.unitId);
            profile = student;
        }
        profile.setUserId(user.getId());
        profile.setCollegeId(target.college.getId());
        profile.setCode(EducationCode.issue(request.getCode(), kind == TEACHER ? "TCH" : "STU"));
        profile.setStatus(ACTIVE);
        try {
            if (kind == TEACHER) {
                teachers.insert((TeacherProfileDO) profile);
            } else {
                students.insert((StudentProfileDO) profile);
            }
        } catch (DuplicateKeyException e) {
            throw exception(PROFILE_DUPLICATE);
        }
        addHistory(kind, profile.getId(), "CREATE", null, null, target, ACTIVE, null);
        return profile.getId();
    }

    OrgUnitDO checkImportTarget(ProfileKind kind, Long collegeId, Long unitId, OrganizationScope scope, boolean lock) {
        return destination(kind, collegeId, unitId, scope, true, lock).college;
    }

    boolean canBindAccount(AdminUserDO user, OrgUnitDO college, OrganizationScope scope) {
        return user != null && user.getStatus() == ACTIVE && (scope.isTenantWide() || isInDepartment(user, college));
    }

    boolean profileExists(ProfileKind kind, String code, Long userId) {
        if (kind == TEACHER) {
            return teachers.exists(Wrappers.lambdaQuery(TeacherProfileDO.class).eq(TeacherProfileDO::getCode, code)
                    .or(userId != null).eq(userId != null, TeacherProfileDO::getUserId, userId));
        }
        return students.exists(Wrappers.lambdaQuery(StudentProfileDO.class).eq(StudentProfileDO::getCode, code)
                .or(userId != null).eq(userId != null, StudentProfileDO::getUserId, userId));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void edit(ProfileKind kind, Long id, ProfileVO.Fields request) {
        ProfileDO profile = find(kind, id, authorization.scope(PROFILE_EDIT), true);
        requireStatus(profile, ACTIVE);
        validateFields(kind, request);
        try {
            if (kind == TEACHER) {
                teachers.update(new TeacherProfileDO(), Wrappers.lambdaUpdate(TeacherProfileDO.class)
                        .eq(TeacherProfileDO::getId, id)
                        .set(request.getCode() != null, TeacherProfileDO::getCode, request.getCode())
                        .set(TeacherProfileDO::getTitle, cleanTitle(request.getTitle())));
            } else if (request.getCode() != null) {
                StudentProfileDO updated = new StudentProfileDO();
                updated.setId(id);
                updated.setCode(request.getCode());
                students.updateById(updated);
            }
        } catch (DuplicateKeyException e) {
            throw exception(PROFILE_DUPLICATE);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void transfer(ProfileKind kind, Long id, ProfileVO.Transfer request) {
        OrganizationScope scope = authorization.scope(PROFILE_TRANSFER);
        ProfileDO profile = find(kind, id, scope, true);
        requireStatus(profile, ACTIVE);
        Destination target = destination(kind, request.getCollegeId(), request.getUnitId(), scope, true, true);
        if (profile.getCollegeId().equals(target.college.getId()) && Objects.equals(unitId(profile), target.unitId)) {
            throw exception(PROFILE_INPUT);
        }
        Destination former = destination(kind, profile.getCollegeId(), unitId(profile), scope, false, false);
        if (kind == TEACHER) {
            teachers.update(new TeacherProfileDO(), Wrappers.lambdaUpdate(TeacherProfileDO.class)
                    .eq(TeacherProfileDO::getId, id).set(TeacherProfileDO::getCollegeId, target.college.getId())
                    .set(TeacherProfileDO::getOfficeId, target.unitId));
        } else {
            StudentProfileDO updated = new StudentProfileDO();
            updated.setId(id);
            updated.setCollegeId(target.college.getId());
            updated.setAdminClassId(target.unitId);
            students.updateById(updated);
        }
        addHistory(kind, id, "TRANSFER", former, ACTIVE, target, ACTIVE, request.getReason().trim());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void changeState(ProfileKind kind, Long id, ProfileVO.StateChange request) {
        OrganizationScope scope = authorization.scope(PROFILE_STATE);
        ProfileDO profile = find(kind, id, scope, true);
        int next;
        switch (request.getAction()) {
            case ENABLE:
                if (kind != TEACHER) {
                    throw exception(INVALID_STATE);
                }
                requireStatus(profile, DISABLED);
                next = ACTIVE;
                break;
            case DISABLE:
                if (kind != TEACHER) {
                    throw exception(INVALID_STATE);
                }
                requireStatus(profile, ACTIVE);
                next = DISABLED;
                break;
            case ARCHIVE:
                if (kind != STUDENT) {
                    throw exception(INVALID_STATE);
                }
                requireStatus(profile, ACTIVE);
                next = ARCHIVED;
                break;
            default:
                throw exception(INVALID_STATE);
        }
        Destination target = destination(kind, profile.getCollegeId(), unitId(profile), scope, next == ACTIVE, next == ACTIVE);
        if (kind == TEACHER) {
            TeacherProfileDO updated = new TeacherProfileDO();
            updated.setId(id);
            updated.setStatus(next);
            teachers.updateById(updated);
        } else {
            StudentProfileDO updated = new StudentProfileDO();
            updated.setId(id);
            updated.setStatus(next);
            students.updateById(updated);
        }
        addHistory(kind, id, request.getAction().name(), target, profile.getStatus(), target, next, request.getReason().trim());
    }

    private ProfileDO find(ProfileKind kind, Long id, OrganizationScope scope, boolean lock) {
        ProfileDO row = kind == TEACHER ? find(id, scope, lock, teachers, TeacherProfileDO.class)
                : find(id, scope, lock, students, StudentProfileDO.class);
        if (row == null) {
            throw exception(RECORD_NOT_FOUND);
        }
        return row;
    }

    private static <T extends ProfileDO> T find(Long id, OrganizationScope scope, boolean lock,
            BaseMapperX<T> mapper, Class<T> type) {
        LambdaQueryWrapper<T> query = Wrappers.lambdaQuery(type).eq(ProfileDO::getId, id).last(lock, "FOR UPDATE");
        scope.restrict(query, ProfileDO::getCollegeId);
        return mapper.selectOne(query);
    }

    private Destination destination(ProfileKind kind, Long collegeId, Long unitId, OrganizationScope scope,
                                    boolean active, boolean lock) {
        if (collegeId == null || (kind == STUDENT && unitId == null)) {
            throw exception(PROFILE_INPUT);
        }
        OrgUnitDO college = requireCollege(collegeId, scope, lock, active);
        if (unitId == null) {
            return new Destination(college, null, null);
        }
        if (kind == TEACHER) {
            OrgUnitDO office = units.selectOne(Wrappers.lambdaQuery(OrgUnitDO.class).eq(OrgUnitDO::getId, unitId)
                    .eq(OrgUnitDO::getParentId, collegeId).eq(active, OrgUnitDO::getStatus, ACTIVE));
            if (office != null) {
                return new Destination(college, unitId, office.getName());
            }
        } else {
            AdminClassDO adminClass = classes.selectOne(Wrappers.lambdaQuery(AdminClassDO.class).eq(AdminClassDO::getId, unitId)
                    .eq(AdminClassDO::getCollegeId, collegeId).eq(active, AdminClassDO::getStatus, ACTIVE));
            if (adminClass != null) {
                return new Destination(college, unitId, adminClass.getName());
            }
        }
        throw exception(ORGANIZATION_PARENT);
    }

    private OrgUnitDO requireCollege(Long id, OrganizationScope scope, boolean lock, boolean active) {
        if (!scope.covers(id)) {
            throw denied();
        }
        OrgUnitDO college = units.selectOne(Wrappers.lambdaQuery(OrgUnitDO.class).eq(OrgUnitDO::getId, id)
                .isNull(OrgUnitDO::getParentId).eq(active, OrgUnitDO::getStatus, ACTIVE).last(lock, "FOR UPDATE"));
        if (college == null) {
            throw exception(ORGANIZATION_PARENT);
        }
        return college;
    }

    private boolean isInDepartment(AdminUserDO user, OrgUnitDO college) {
        Long dept = user.getDeptId();
        return dept != null && (dept.equals(college.getDeptId()) || departments.getParentDeptList(dept).stream()
                .map(DeptDO::getId).anyMatch(college.getDeptId()::equals));
    }

    private static void validateFields(ProfileKind kind, ProfileVO.Fields request) {
        if (kind == STUDENT && request.getTitle() != null) {
            throw exception(PROFILE_INPUT);
        }
    }

    private static String cleanTitle(String title) {
        return title == null || title.trim().isEmpty() ? null : title.trim();
    }

    private static void requireStatus(ProfileDO profile, int expected) {
        if (profile.getStatus() != expected) {
            throw exception(INVALID_STATE);
        }
    }

    private void addHistory(ProfileKind kind, Long id, String action, Destination from, Integer prior,
                            Destination to, int next, String reason) {
        ProfileHistoryDO item = new ProfileHistoryDO();
        item.setKind(kind).setProfileId(id).setEvent(action)
                .setFromCollegeId(from == null ? null : from.college.getId()).setToCollegeId(to.college.getId())
                .setFromOrgId(from == null ? null : from.unitId).setToOrgId(to.unitId)
                .setFromStatus(prior).setToStatus(next).setOrgBefore(from == null ? null : from.label())
                .setOrgAfter(to.label()).setEffectiveAt(LocalDateTime.now()).setReason(reason);
        history.insert(item);
    }

    private List<ProfileVO.Record> present(List<? extends ProfileDO> rows) {
        Set<Long> accountIds = rows.stream().map(ProfileDO::getUserId).collect(Collectors.toSet());
        Map<Long, AdminUserDO> accounts = users.getUserMap(accountIds);
        Map<Long, String> collegeNames = unitNames(rows.stream().map(ProfileDO::getCollegeId).collect(Collectors.toSet()));
        Set<Long> offices = rows.stream().filter(TeacherProfileDO.class::isInstance).map(ProfileService::unitId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> officeNames = unitNames(offices);
        Set<Long> classIds = rows.stream().filter(StudentProfileDO.class::isInstance).map(ProfileService::unitId)
                .collect(Collectors.toSet());
        Map<Long, String> classNames = classIds.isEmpty() ? Collections.emptyMap() : classes.selectByIds(classIds).stream()
                .collect(Collectors.toMap(AdminClassDO::getId, AdminClassDO::getName));
        return rows.stream().map(row -> {
            ProfileVO.Record view = BeanUtils.toBean(row, ProfileVO.Record.class);
            AdminUserDO account = accounts.get(row.getUserId());
            if (account != null) {
                view.setUsername(account.getUsername()).setNickname(account.getNickname());
            }
            Long unitId = unitId(row);
            view.setCollegeName(collegeNames.get(row.getCollegeId())).setUnitId(unitId);
            if (row instanceof TeacherProfileDO) {
                view.setTitle(((TeacherProfileDO) row).getTitle()).setUnitName(officeNames.get(unitId));
            } else {
                view.setUnitName(classNames.get(unitId));
            }
            return view;
        }).collect(Collectors.toList());
    }

    private Map<Long, String> unitNames(Set<Long> ids) {
        return ids.isEmpty() ? Collections.emptyMap() : units.selectByIds(ids).stream()
                .collect(Collectors.toMap(OrgUnitDO::getId, OrgUnitDO::getName));
    }

    private static Long unitId(ProfileDO row) {
        return row instanceof TeacherProfileDO ? ((TeacherProfileDO) row).getOfficeId()
                : ((StudentProfileDO) row).getAdminClassId();
    }

    @RequiredArgsConstructor
    private static class Destination {
        private final OrgUnitDO college;
        private final Long unitId;
        private final String name;

        private String label() {
            return name == null ? college.getName() : college.getName() + " / " + name;
        }
    }
}
