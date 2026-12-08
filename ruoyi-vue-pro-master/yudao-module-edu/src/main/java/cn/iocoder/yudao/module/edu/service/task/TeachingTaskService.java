package cn.iocoder.yudao.module.edu.service.task;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.datapermission.core.util.DataPermissionUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.edu.controller.admin.vo.TeachingTaskVO.*;
import cn.iocoder.yudao.module.edu.dal.dataobject.*;
import cn.iocoder.yudao.module.edu.dal.mysql.*;
import cn.iocoder.yudao.module.edu.service.EducationCode;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationScope;
import cn.iocoder.yudao.module.edu.service.permission.TeachingTaskAuthorization;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils.getLoginUserId;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;
import static cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService.denied;

@Service
@RequiredArgsConstructor
public class TeachingTaskService {
    private static final int ACTIVE = 0;
    private static final int COLLEGE = 1;
    private static final int OFFICE = 2;
    private static final int DRAFT = 0;
    private static final int IN_REVIEW = 1;
    private static final int APPROVED = 2;
    private static final int RETURNED = 3;

    private final TeachingTaskMapper tasks;
    private final TeachingTaskTeacherMapper assignments;
    private final TeachingTaskEventMapper events;
    private final OrgUnitMapper units;
    private final AdminClassMapper classes;
    private final MajorMapper majors;
    private final GradeLevelMapper grades;
    private final SemesterMapper semesters;
    private final StandardCourseMapper courses;
    private final TeacherProfileMapper teachers;
    private final AdminUserService users;
    private final TeachingTaskAuthorization authorization;

    public PageResult<Row> page(Filter filter) {
        PageResult<TeachingTaskDO> page = tasks.selectPage(filter, query(filter, TEACHING_TASK_QUERY));
        return new PageResult<>(rows(page.getList()), page.getTotal());
    }

    public List<Row> export(Filter filter) {
        List<TeachingTaskDO> records = tasks.selectList(query(filter, TEACHING_TASK_EXPORT).last("LIMIT 5001"));
        if (records.size() > 5000) throw exception(EXPORT_LIMIT);
        return rows(records);
    }

    private LambdaQueryWrapper<TeachingTaskDO> query(Filter filter, String permission) {
        OrganizationScope scope = authorization.departments(permission);
        String keyword = normalize(filter.getKeyword());
        LambdaQueryWrapper<TeachingTaskDO> query = Wrappers.lambdaQuery(TeachingTaskDO.class)
                .eq(filter.getSemesterId() != null, TeachingTaskDO::getSemesterId, filter.getSemesterId())
                .eq(filter.getCollegeId() != null, TeachingTaskDO::getCollegeId, filter.getCollegeId())
                .eq(filter.getOfficeId() != null, TeachingTaskDO::getUnitId, filter.getOfficeId())
                .eq(filter.getAdminClassId() != null, TeachingTaskDO::getAdminClassId, filter.getAdminClassId())
                .eq(filter.getStatus() != null, TeachingTaskDO::getStatus, filter.getStatus())
                .orderByDesc(TeachingTaskDO::getId);
        restrictUnits(query, TeachingTaskDO::getUnitId, scope);
        if (Boolean.TRUE.equals(filter.getUnassigned())) {
            query.notExists("SELECT 1 FROM edu_teaching_task_teacher assigned"
                    + " WHERE assigned.task_id = edu_teaching_task.id"
                    + " AND assigned.tenant_id = edu_teaching_task.tenant_id AND assigned.deleted = 0");
        }
        if (filter.getMajorId() != null || filter.getGradeId() != null) {
            List<Long> classIds = ids(classes.selectList(Wrappers.lambdaQuery(AdminClassDO.class)
                    .select(AdminClassDO::getId)
                    .eq(filter.getMajorId() != null, AdminClassDO::getMajorId, filter.getMajorId())
                    .eq(filter.getGradeId() != null, AdminClassDO::getGradeLevelId, filter.getGradeId())), AdminClassDO::getId);
            restrict(query, TeachingTaskDO::getAdminClassId, classIds);
        }
        if (keyword != null) {
            List<Long> matching = ids(courses.selectList(Wrappers.lambdaQuery(StandardCourseDO.class)
                    .select(StandardCourseDO::getId).like(StandardCourseDO::getName, keyword)), StandardCourseDO::getId);
            query.and(q -> {
                q.like(TeachingTaskDO::getCode, keyword);
                if (!matching.isEmpty()) q.or().in(TeachingTaskDO::getStandardCourseId, matching);
            });
        }
        return query;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long save(Long id, Form form) {
        OrganizationScope scope = authorization.departments(TEACHING_TASK_EDIT);
        TeachingTaskDO previous = id == null ? null : find(id, scope, true);
        if (previous != null) {
            assertRevision(previous, form.getRevision());
            if (previous.getStatus() != DRAFT && previous.getStatus() != RETURNED) throw exception(INVALID_STATE);
        }
        TeachingTaskDO row = BeanUtils.toBean(form, TeachingTaskDO.class).setId(id)
                .setRemark(normalize(form.getRemark()))
                .setRevision(previous == null ? 1 : previous.getRevision() + 1)
                .setStatus(previous == null ? DRAFT : previous.getStatus());
        OrgUnitDO unit = unit(form.getUnitId(), scope);
        row.setCollegeId(collegeId(unit));
        AdminClassDO target = classes.selectById(form.getAdminClassId());
        if (target == null || (!scope.isTenantWide() && !row.getCollegeId().equals(target.getCollegeId()))) throw denied();
        validate(row, form.getTeacherIds());
        try {
            if (previous == null) {
                row.setCode(EducationCode.issue(null, "PLAN"));
                tasks.insert(row);
            } else {
                row.setCode(previous.getCode());
                tasks.updateById(row);
                assignments.clear(id, TenantContextHolder.getRequiredTenantId());
            }
        } catch (DuplicateKeyException ignored) {
            throw exception(TEACHING_TASK_DUPLICATE);
        }
        for (int index = 0; index < form.getTeacherIds().size(); index++) {
            assignments.insert(new TeachingTaskTeacherDO().setTaskId(row.getId())
                    .setTeacherId(form.getTeacherIds().get(index)).setPosition(index + 1));
        }
        append(row, previous == null ? "CREATE" : "EDIT", null);
        return row.getId();
    }

    public enum Decision {
        SUBMIT(DRAFT, IN_REVIEW, TEACHING_TASK_SUBMIT),
        APPROVE(IN_REVIEW, APPROVED, TEACHING_TASK_REVIEW),
        RETURN(IN_REVIEW, RETURNED, TEACHING_TASK_REVIEW);

        private final int from;
        private final int to;
        private final String permission;

        Decision(int from, int to, String permission) {
            this.from = from;
            this.to = to;
            this.permission = permission;
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long id, Decision decision, Step form) {
        TeachingTaskDO row = find(id, authorization.departments(decision.permission), true);
        assertRevision(row, form.getRevision());
        if (row.getStatus() != decision.from && !(decision == Decision.SUBMIT && row.getStatus() == RETURNED)) {
            throw exception(INVALID_STATE);
        }
        String reason = normalize(form.getReason());
        if (decision == Decision.RETURN && reason == null) throw exception(TEACHING_TASK_REASON);

        if (decision != Decision.RETURN) {
            List<Long> teacherIds = ids(assignmentsFor(Collections.singleton(id)), TeachingTaskTeacherDO::getTeacherId);
            if (teacherIds.isEmpty()) throw exception(TEACHING_TASK_UNASSIGNED);
            validate(row, teacherIds);
        }
        row.setRevision(row.getRevision() + 1).setStatus(decision.to);
        tasks.updateById(row);
        append(row, decision.name(), reason);
    }

    private void validate(TeachingTaskDO row, List<Long> teacherIds) {
        SemesterDO term = semesters.selectById(row.getSemesterId());
        StandardCourseDO course = courses.selectById(row.getStandardCourseId());
        AdminClassDO target = classes.selectById(row.getAdminClassId());
        OrgUnitDO unit = units.selectById(row.getUnitId());
        if (term == null || term.getStatus() != ACTIVE || course == null || course.getStatus() != ACTIVE
                || target == null || target.getStatus() != ACTIVE || unit == null || unit.getStatus() != ACTIVE) {
            throw exception(TEACHING_TASK_INPUT);
        }
        Integer first = row.getStartWeek();
        Integer last = row.getEndWeek();
        long termDays = ChronoUnit.DAYS.between(term.getStartsAt(), term.getEndsAt()) + 1;
        if ((first == null) != (last == null) || (first != null && (first > last || (last - 1L) * 7 >= termDays))) {
            throw exception(TEACHING_TASK_INPUT);
        }
        if (teacherIds.isEmpty()) return;
        Set<Long> distinct = new HashSet<>(teacherIds);
        List<TeacherProfileDO> records = teachers.selectByIds(distinct);
        Set<Long> active = accounts(ids(records, TeacherProfileDO::getUserId)).values().stream()
                .filter(account -> account.getStatus() == ACTIVE).map(AdminUserDO::getId).collect(Collectors.toSet());
        if (distinct.size() != teacherIds.size() || records.size() != distinct.size() || records.stream().anyMatch(profile ->
                profile.getStatus() != ACTIVE || !row.getCollegeId().equals(profile.getCollegeId())
                        || (unit.getKind() == OFFICE && !unit.getId().equals(profile.getOfficeId()))
                        || !active.contains(profile.getUserId()))) {
            throw exception(TEACHING_TASK_INPUT);
        }
    }

    public PageResult<Event> history(Long id, PageParam page) {
        OrganizationScope scope = authorization.departments(TEACHING_TASK_QUERY);
        find(id, scope, false);
        LambdaQueryWrapper<TeachingTaskEventDO> query = Wrappers.lambdaQuery(TeachingTaskEventDO.class)
                .eq(TeachingTaskEventDO::getTaskId, id).orderByDesc(TeachingTaskEventDO::getRevision);
        restrictUnits(query, TeachingTaskEventDO::getUnitId, scope);
        PageResult<TeachingTaskEventDO> records = events.selectPage(page, query);
        List<Event> result = records.getList().stream().map(event -> new Event()
                .setActorId(event.getActorId()).setRevision(event.getRevision()).setAction(event.getAction())
                .setReason(event.getReason()).setCreateTime(event.getCreateTime())
                .setSnapshot(JsonUtils.parseObject(event.getSnapshot(), Row.class))).collect(Collectors.toList());
        return new PageResult<>(result, records.getTotal());
    }

    private void append(TeachingTaskDO row, String action, String reason) {
        Row snapshot = rows(Collections.singletonList(row)).get(0);
        events.insert(new TeachingTaskEventDO().setTaskId(row.getId()).setUnitId(row.getUnitId())
                .setRevision(row.getRevision()).setAction(action).setActorId(getLoginUserId()).setReason(reason)
                .setSnapshot(JsonUtils.toJsonString(snapshot)));
    }

    private TeachingTaskDO find(Long id, OrganizationScope scope, boolean lock) {
        LambdaQueryWrapper<TeachingTaskDO> query = Wrappers.lambdaQuery(TeachingTaskDO.class).eq(TeachingTaskDO::getId, id);
        restrictUnits(query, TeachingTaskDO::getUnitId, scope);
        if (lock) query.last("FOR UPDATE");
        TeachingTaskDO row = tasks.selectOne(query);
        if (row == null) throw exception(RECORD_NOT_FOUND);
        return row;
    }

    private static void assertRevision(TeachingTaskDO row, Integer revision) {
        if (!row.getRevision().equals(revision)) throw exception(TEACHING_TASK_REVISION);
    }

    private List<Row> rows(List<TeachingTaskDO> records) {
        if (records.isEmpty()) return Collections.emptyList();
        Map<Long, String> termNames = labels(semesters.selectByIds(ids(records, TeachingTaskDO::getSemesterId)),
                SemesterDO::getId, SemesterDO::getName);
        Map<Long, String> courseNames = labels(courses.selectByIds(ids(records, TeachingTaskDO::getStandardCourseId)),
                StandardCourseDO::getId, StandardCourseDO::getName);
        Set<Long> unitIds = new HashSet<>(ids(records, TeachingTaskDO::getUnitId));
        unitIds.addAll(ids(records, TeachingTaskDO::getCollegeId));
        Map<Long, String> unitNames = labels(units.selectByIds(unitIds), OrgUnitDO::getId, OrgUnitDO::getName);
        Map<Long, String> classNames = labels(classes.selectByIds(ids(records, TeachingTaskDO::getAdminClassId)),
                AdminClassDO::getId, AdminClassDO::getName);
        List<TeachingTaskTeacherDO> assigned = assignmentsFor(ids(records, TeachingTaskDO::getId));
        Map<Long, List<TeachingTaskTeacherDO>> grouped = assigned.stream().collect(Collectors.groupingBy(TeachingTaskTeacherDO::getTaskId));
        Map<Long, Option> teacherLabels = assigned.isEmpty() ? Collections.emptyMap() :
                teacherOptions(teachers.selectByIds(ids(assigned, TeachingTaskTeacherDO::getTeacherId)))
                        .stream().collect(Collectors.toMap(Option::getId, Function.identity()));
        return records.stream().map(record -> {
            List<Long> teacherIds = ids(grouped.getOrDefault(record.getId(), Collections.emptyList()), TeachingTaskTeacherDO::getTeacherId);
            Row result = BeanUtils.toBean(record, Row.class);
            result.setTeacherIds(teacherIds);
            return result.setTeachers(teacherIds.stream()
                            .map(id -> teacherLabels.getOrDefault(id, new Option(id, "已停用教师档案", null))).collect(Collectors.toList()))
                    .setSemesterName(termNames.get(record.getSemesterId())).setCourseName(courseNames.get(record.getStandardCourseId()))
                    .setCollegeName(unitNames.get(record.getCollegeId())).setUnitName(unitNames.get(record.getUnitId()))
                    .setClassName(classNames.get(record.getAdminClassId()));
        }).collect(Collectors.toList());
    }

    private List<TeachingTaskTeacherDO> assignmentsFor(Collection<Long> taskIds) {
        return assignments.selectList(Wrappers.lambdaQuery(TeachingTaskTeacherDO.class)
                .in(TeachingTaskTeacherDO::getTaskId, taskIds).orderByAsc(TeachingTaskTeacherDO::getPosition));
    }

    public enum OptionKind { TERM, COURSE, COLLEGE, UNIT, OFFICE, MAJOR, GRADE, CLASS, TEACHER }

    public List<Option> options(OptionKind kind, String keyword, Long unitId, boolean edit) {
        OrganizationScope scope = authorization.departments(edit ? TEACHING_TASK_EDIT : TEACHING_TASK_QUERY);
        String search = normalize(keyword);
        Targets allowed = targets(scope);
        if (!allowed.all && allowed.colleges.isEmpty()) return Collections.emptyList();
        switch (kind) {
            case TERM:
                return semesters.selectList(optionQuery(SemesterDO.class, SemesterDO::getName, search)
                                .eq(edit, SemesterDO::getStatus, ACTIVE)
                                .orderByDesc(SemesterDO::getCurrentFlag, SemesterDO::getStartsAt).last("LIMIT 50"))
                        .stream().map(term -> new Option(term.getId(), term.getName(), null)).collect(Collectors.toList());
            case COURSE:
                return courses.selectList(optionQuery(StandardCourseDO.class, StandardCourseDO::getName, search)
                                .eq(edit, StandardCourseDO::getStatus, ACTIVE).orderByAsc(StandardCourseDO::getName).last("LIMIT 50"))
                        .stream().map(course -> new Option(course.getId(), course.getName(), null)).collect(Collectors.toList());
            case COLLEGE:
            case UNIT:
            case OFFICE:
                return unitOptions(kind, search, scope, allowed);
            case CLASS:
                LambdaQueryWrapper<AdminClassDO> classQuery = optionQuery(AdminClassDO.class, AdminClassDO::getName, search)
                        .eq(edit, AdminClassDO::getStatus, ACTIVE).orderByAsc(AdminClassDO::getName).last("LIMIT 50");
                if (edit && unitId != null && !allowed.all) {
                    classQuery.eq(AdminClassDO::getCollegeId, collegeId(unit(unitId, scope)));
                } else if (!allowed.all) {
                    restrict(classQuery, AdminClassDO::getCollegeId, allowed.colleges);
                }
                return classes.selectList(classQuery).stream()
                        .map(item -> option(item, item.getCollegeId())).collect(Collectors.toList());
            case MAJOR:
                LambdaQueryWrapper<MajorDO> majorQuery = optionQuery(MajorDO.class, MajorDO::getName, search)
                        .orderByAsc(MajorDO::getName).last("LIMIT 50");
                if (!allowed.all) restrict(majorQuery, MajorDO::getCollegeId, allowed.colleges);
                return majors.selectList(majorQuery).stream().map(item -> option(item, item.getCollegeId())).collect(Collectors.toList());
            case GRADE:
                return grades.selectList(optionQuery(GradeLevelDO.class, GradeLevelDO::getName, search)
                                .orderByDesc(GradeLevelDO::getEntryYear).last("LIMIT 50"))
                        .stream().map(item -> option(item, null)).collect(Collectors.toList());
            case TEACHER:
                if (!edit || unitId == null) return Collections.emptyList();
                return findTeachers(unit(unitId, scope), search);
            default:
                throw exception(TEACHING_TASK_INPUT);
        }
    }

    private List<Option> unitOptions(OptionKind kind, String search, OrganizationScope scope, Targets targets) {
        LambdaQueryWrapper<OrgUnitDO> query = optionQuery(OrgUnitDO.class, OrgUnitDO::getName, search)
                .eq(kind == OptionKind.COLLEGE, OrgUnitDO::getKind, COLLEGE)
                .eq(kind == OptionKind.OFFICE, OrgUnitDO::getKind, OFFICE)
                .eq(kind == OptionKind.UNIT, OrgUnitDO::getStatus, ACTIVE)
                .orderByAsc(OrgUnitDO::getKind, OrgUnitDO::getName).last("LIMIT 50");
        if (kind == OptionKind.COLLEGE) {
            if (!targets.all) restrict(query, OrgUnitDO::getId, targets.colleges);
        } else {
            scope.restrict(query, OrgUnitDO::getDeptId);
        }
        return units.selectList(query).stream().map(item -> option(item, item.getParentId())).collect(Collectors.toList());
    }

    private List<Option> findTeachers(OrgUnitDO unit, String search) {
        LambdaQueryWrapper<TeacherProfileDO> query = Wrappers.lambdaQuery(TeacherProfileDO.class)
                .eq(TeacherProfileDO::getCollegeId, collegeId(unit))
                .eq(unit.getKind() == OFFICE, TeacherProfileDO::getOfficeId, unit.getId())
                .eq(TeacherProfileDO::getStatus, ACTIVE).orderByAsc(TeacherProfileDO::getCode).last("LIMIT 50");
        if (search != null) {
            List<Long> userIds = ids(DataPermissionUtils.executeIgnore(() -> users.getUserListByNickname(search)), AdminUserDO::getId);
            query.and(q -> {
                q.like(TeacherProfileDO::getCode, search);
                if (!userIds.isEmpty()) q.or().in(TeacherProfileDO::getUserId, userIds);
            });
        }
        return teacherOptions(teachers.selectList(query));
    }

    private List<Option> teacherOptions(List<TeacherProfileDO> teacherProfiles) {
        Map<Long, AdminUserDO> users = accounts(ids(teacherProfiles, TeacherProfileDO::getUserId));
        return teacherProfiles.stream().map(teacher -> {
            AdminUserDO account = users.get(teacher.getUserId());
            String label = account == null ? teacher.getCode() : account.getNickname() + " · " + teacher.getCode();
            return new Option(teacher.getId(), label, teacher.getOfficeId());
        }).collect(Collectors.toList());
    }

    private Map<Long, AdminUserDO> accounts(Collection<Long> ids) {
        if (ids.isEmpty()) return Collections.emptyMap();
        return DataPermissionUtils.executeIgnore(() -> users.getUserList(ids)).stream()
                .collect(Collectors.toMap(AdminUserDO::getId, Function.identity()));
    }

    private OrgUnitDO unit(Long id, OrganizationScope scope) {
        OrgUnitDO unit = units.selectById(id);
        if (unit == null || !scope.covers(unit.getDeptId())) throw denied();
        return unit;
    }

    private Targets targets(OrganizationScope scope) {
        if (scope.isTenantWide()) return new Targets(true, Collections.emptySet());
        return new Targets(false, scopedUnits(scope).stream().map(TeachingTaskService::collegeId).collect(Collectors.toSet()));
    }

    private <T> void restrictUnits(LambdaQueryWrapper<T> query, SFunction<T, Long> column, OrganizationScope scope) {
        if (!scope.isTenantWide()) restrict(query, column, ids(scopedUnits(scope), OrgUnitDO::getId));
    }

    private List<OrgUnitDO> scopedUnits(OrganizationScope scope) {
        LambdaQueryWrapper<OrgUnitDO> query = Wrappers.lambdaQuery(OrgUnitDO.class)
                .select(OrgUnitDO::getId, OrgUnitDO::getKind, OrgUnitDO::getParentId);
        scope.restrict(query, OrgUnitDO::getDeptId);
        return units.selectList(query);
    }

    private static Long collegeId(OrgUnitDO unit) {
        return unit.getKind() == COLLEGE ? unit.getId() : unit.getParentId();
    }

    @lombok.AllArgsConstructor
    private static class Targets {
        private final boolean all;
        private final Set<Long> colleges;
    }

    private static <T> LambdaQueryWrapper<T> optionQuery(Class<T> type, SFunction<T, String> name, String keyword) {
        return Wrappers.lambdaQuery(type).like(keyword != null, name, keyword);
    }

    private static <T> void restrict(LambdaQueryWrapper<T> query, SFunction<T, Long> field, Collection<Long> ids) {
        if (ids.isEmpty()) query.apply("1 = 0");
        else query.in(field, ids);
    }

    private static Option option(OrganizationRecordDO row, Long parentId) {
        return new Option(row.getId(), row.getName(), parentId);
    }

    private static <T> Map<Long, String> labels(List<T> rows, Function<T, Long> id, Function<T, String> label) {
        return rows.stream().collect(Collectors.toMap(id, label));
    }

    private static <T> List<Long> ids(List<T> rows, Function<T, Long> id) {
        return rows.stream().map(id).distinct().collect(Collectors.toList());
    }

    private static String normalize(String input) {
        return input == null || input.trim().isEmpty() ? null : input.trim();
    }
}
