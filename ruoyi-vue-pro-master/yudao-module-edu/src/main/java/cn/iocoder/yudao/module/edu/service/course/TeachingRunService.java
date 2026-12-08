package cn.iocoder.yudao.module.edu.service.course;

import cn.iocoder.yudao.module.edu.service.EducationCode;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.edu.controller.admin.vo.TeachingRunVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ChapterVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.*;
import cn.iocoder.yudao.module.edu.dal.mysql.*;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationAuthorizationService;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationScope;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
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
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils.getLoginUserId;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;
import static cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService.denied;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
public class TeachingRunService {
    public static final int ACTIVE = 0;
    public static final int DRAFT = 1;
    public static final int ENDED = 2;
    public static final int ARCHIVED = 3;
    private final CourseService catalog;
    private final CourseMapper courses;
    private final CourseMemberMapper courseMembers;
    private final CourseOfferingMapper offerings;
    private final SemesterMapper semesters;
    private final TeachingClassMapper classes;
    private final TeachingClassMemberMapper members;
    private final TeachingClassMemberHistoryMapper histories;
    private final TeachingClassAdjustmentMapper adjustments;
    private final StudentProfileMapper students;
    private final AdminClassMapper adminClasses;
    private final AdminUserService users;
    private final OrganizationAuthorizationService authorization;

    public Map<String, Object> overview() {
        List<Long> ids = catalog.offeringCourseIds();
        Map<String, Object> summary = new LinkedHashMap<>();
        if (ids.isEmpty()) {
            summary.put("total", 0L);
            summary.put("recent", Collections.emptyList());
            return summary;
        }
        summary.put("total", offerings.selectCount(Wrappers.lambdaQuery(CourseOfferingDO.class)
                .in(CourseOfferingDO::getCourseId, ids)));
        List<CourseOfferingDO> recent = offerings.selectList(Wrappers.lambdaQuery(CourseOfferingDO.class)
                .in(CourseOfferingDO::getCourseId, ids).orderByDesc(CourseOfferingDO::getCreateTime, CourseOfferingDO::getId)
                .last("LIMIT 5"));
        summary.put("recent", recent.stream().map(row -> new TeachingRunVO.Offering().setId(row.getId())
                .setCourseId(row.getCourseId()).setStatus(row.getStatus()).setName(row.getName()))
                .collect(Collectors.toList()));
        return summary;
    }

    public long classCount() {
        OrganizationScope scope = authorization.scope(CLASS_LIST);
        if (scope.isTenantWide()) return classes.selectCount();
        Long actor = getLoginUserId();
        List<Long> courseIds = catalog.classManagerCourseIds(scope);
        List<Long> managed = offerings.selectList(Wrappers.lambdaQuery(CourseOfferingDO.class)
                .select(CourseOfferingDO::getId).and(q -> {
                    q.eq(CourseOfferingDO::getOwnerId, actor);
                    if (!courseIds.isEmpty()) q.or().in(CourseOfferingDO::getCourseId, courseIds);
                })).stream().map(CourseOfferingDO::getId).collect(Collectors.toList());
        List<Long> staffCourses = courseMembers.selectList(Wrappers.lambdaQuery(CourseMemberDO.class)
                .select(CourseMemberDO::getCourseId).eq(CourseMemberDO::getUserId, actor)
                .eq(CourseMemberDO::getStatus, ACTIVE)).stream().map(CourseMemberDO::getCourseId).collect(Collectors.toList());
        List<Long> staffOfferings = staffCourses.isEmpty() ? Collections.emptyList() : offerings.selectList(
                Wrappers.lambdaQuery(CourseOfferingDO.class).select(CourseOfferingDO::getId)
                        .in(CourseOfferingDO::getCourseId, staffCourses)).stream().map(CourseOfferingDO::getId)
                .collect(Collectors.toList());
        if (managed.isEmpty() && staffOfferings.isEmpty()) return 0L;
        return classes.selectCount(Wrappers.lambdaQuery(TeachingClassDO.class).and(q -> {
            if (!managed.isEmpty()) q.in(TeachingClassDO::getOfferingId, managed);
            if (!staffOfferings.isEmpty()) {
                if (!managed.isEmpty()) q.or();
                q.nested(staff -> staff.in(TeachingClassDO::getOfferingId, staffOfferings)
                        .and(owner -> owner.eq(TeachingClassDO::getTeacherId, actor)
                                .or().eq(TeachingClassDO::getAssistantId, actor)));
            }
        }));
    }

    public PageResult<TeachingRunVO.MyClass> myClasses(PageParam page, Long semesterId) {
        Long actor = getLoginUserId();
        LambdaQueryWrapper<TeachingClassDO> query = myClassQuery(semesterId)
                .orderByDesc(TeachingClassDO::getUpdateTime, TeachingClassDO::getId);
        PageResult<TeachingClassDO> rows = classes.selectPage(page, query);
        if (rows.getList().isEmpty()) return new PageResult<>(Collections.emptyList(), rows.getTotal());

        Set<Long> offeringIds = rows.getList().stream().map(TeachingClassDO::getOfferingId).collect(Collectors.toSet());
        Map<Long, CourseOfferingDO> runById = offerings.selectByIds(offeringIds).stream()
                .collect(Collectors.toMap(CourseOfferingDO::getId, item -> item));
        Map<Long, CourseDO> courseById = courses.selectByIds(runById.values().stream()
                .map(CourseOfferingDO::getCourseId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(CourseDO::getId, item -> item));
        Map<Long, String> semesterNames = semesters.selectByIds(runById.values().stream()
                .map(CourseOfferingDO::getSemesterId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(SemesterDO::getId, SemesterDO::getName));
        Map<Long, Long> counts = classHeadcounts(rows.getList());
        OrganizationScope read = scopeOrNull(CLASS_MEMBERS);
        OrganizationScope write = scopeOrNull(CLASS_ROSTER);
        OrganizationScope export = scopeOrNull(CLASS_EXPORT);
        OrganizationScope transfer = scopeOrNull(CLASS_TRANSFER);
        OrganizationScope merge = scopeOrNull(CLASS_MERGE);
        List<TeachingRunVO.MyClass> result = rows.getList().stream().map(row -> {
            CourseOfferingDO offering = runById.get(row.getOfferingId());
            CourseDO course = courseById.get(offering.getCourseId());
            return BeanUtils.toBean(row, TeachingRunVO.MyClass.class)
                    .setCourseId(course.getId()).setCourseName(course.getName()).setOfferingName(offering.getName())
                    .setSemesterId(offering.getSemesterId()).setSemesterName(semesterNames.get(offering.getSemesterId()))
                    .setStudentCount(counts.getOrDefault(row.getId(), 0L))
                    .setRosterVisible(mayUseClass(read, CLASS_MEMBERS, course, offering, row, actor, true))
                    .setRosterEditable(isOpen(offering) && row.getStatus() == ACTIVE
                            && mayUseClass(write, CLASS_ROSTER, course, offering, row, actor, true))
                    .setRosterExportable(mayUseClass(export, CLASS_EXPORT, course, offering, row, actor, true))
                    .setTransferable(canAdjust(transfer, CLASS_TRANSFER, course, offering, row, actor, true))
                    .setMergeable(canAdjust(merge, CLASS_MERGE, course, offering, row, actor, true));
        }).collect(Collectors.toList());
        return new PageResult<>(result, rows.getTotal());
    }

    public List<TeachingRunVO.Semester> mySemesters() {
        Set<Long> ids = offerings.selectList(myOfferingQuery(null).select(CourseOfferingDO::getSemesterId)
                .groupBy(CourseOfferingDO::getSemesterId)).stream()
                .map(CourseOfferingDO::getSemesterId).collect(Collectors.toSet());
        return workspaceSemesters(ids);
    }

    public List<TeachingRunVO.Semester> workspaceSemesters(Set<Long> ids) {
        LambdaQueryWrapper<SemesterDO> query = Wrappers.lambdaQuery(SemesterDO.class).eq(SemesterDO::getCurrentFlag, true);
        if (!ids.isEmpty()) query.or().in(SemesterDO::getId, ids);
        return BeanUtils.toBean(semesters.selectList(query.orderByDesc(SemesterDO::getStartsAt, SemesterDO::getId)),
                TeachingRunVO.Semester.class);
    }

    public PageResult<TeachingRunVO.AssignedOffering> myOfferings(PageParam page, Long semesterId) {
        PageResult<CourseOfferingDO> result = offerings.selectPage(page, myOfferingQuery(semesterId)
                .orderByDesc(CourseOfferingDO::getStartsAt, CourseOfferingDO::getId));
        if (result.getList().isEmpty()) return new PageResult<>(Collections.emptyList(), result.getTotal());
        Map<Long, CourseDO> catalog = courses.selectByIds(result.getList().stream().map(CourseOfferingDO::getCourseId)
                .collect(Collectors.toSet())).stream().collect(Collectors.toMap(CourseDO::getId, row -> row));
        return new PageResult<>(result.getList().stream().map(row -> {
            CourseDO course = catalog.get(row.getCourseId());
            return BeanUtils.toBean(row, TeachingRunVO.AssignedOffering.class)
                    .setCourseName(course.getName()).setCoverUrl(course.getCoverUrl());
        }).collect(Collectors.toList()), result.getTotal());
    }

    private LambdaQueryWrapper<CourseOfferingDO> myOfferingQuery(Long semesterId) {
        authorization.scope(CLASS_LIST);
        Long actor = getLoginUserId();
        return Wrappers.lambdaQuery(CourseOfferingDO.class)
                .eq(semesterId != null, CourseOfferingDO::getSemesterId, semesterId)
                .apply("EXISTS (SELECT 1 FROM edu_course c WHERE c.tenant_id=edu_course_offering.tenant_id"
                        + " AND c.id=edu_course_offering.course_id AND c.deleted=0)")
                .and(q -> q.eq(CourseOfferingDO::getOwnerId, actor).or().apply(
                        "EXISTS (SELECT 1 FROM edu_teaching_class tc JOIN edu_course_member cm"
                        + " ON cm.tenant_id=tc.tenant_id AND cm.course_id=edu_course_offering.course_id"
                        + " AND cm.user_id={0} AND cm.status=0 AND cm.deleted=0"
                        + " WHERE tc.tenant_id=edu_course_offering.tenant_id AND tc.deleted=0"
                        + " AND tc.offering_id=edu_course_offering.id AND (tc.teacher_id={0} OR tc.assistant_id={0}))", actor));
    }

    private LambdaQueryWrapper<TeachingClassDO> myClassQuery(Long semesterId) {
        authorization.scope(CLASS_LIST);
        Long actor = getLoginUserId();
        String managedOrAssigned = "EXISTS (SELECT 1 FROM edu_course_offering run"
                + " INNER JOIN edu_course course ON course.id=run.course_id AND course.tenant_id=run.tenant_id"
                + " AND course.deleted=0 LEFT JOIN edu_course_member staff ON staff.tenant_id=run.tenant_id"
                + " AND staff.course_id=course.id AND staff.user_id={0} AND staff.status=0 AND staff.deleted=0"
                + " WHERE run.tenant_id=edu_teaching_class.tenant_id AND run.id=edu_teaching_class.offering_id"
                + " AND run.deleted=0 AND (run.owner_id={0}"
                + " OR staff.user_id={0} AND (edu_teaching_class.teacher_id={0} OR edu_teaching_class.assistant_id={0}))";
        LambdaQueryWrapper<TeachingClassDO> query = Wrappers.lambdaQuery(TeachingClassDO.class);
        return semesterId == null ? query.apply(managedOrAssigned + ")", actor)
                : query.apply(managedOrAssigned + " AND run.semester_id={1})", actor, semesterId);
    }

    public List<TeachingRunVO.Offering> list(Long courseId, Long semesterId) {
        CourseDO course = catalog.requireCourse(courseId, OFFERING_LIST, false);
        List<CourseOfferingDO> rows = offerings.selectList(Wrappers.lambdaQuery(CourseOfferingDO.class)
                .eq(CourseOfferingDO::getCourseId, courseId)
                .eq(semesterId != null, CourseOfferingDO::getSemesterId, semesterId)
                .orderByDesc(CourseOfferingDO::getStartsAt, CourseOfferingDO::getId));
        Set<Long> semesterIds = rows.stream().map(CourseOfferingDO::getSemesterId).collect(Collectors.toSet());
        Map<Long, String> names = semesterIds.isEmpty() ? Collections.emptyMap() : semesters.selectByIds(semesterIds).stream()
                .collect(Collectors.toMap(SemesterDO::getId, SemesterDO::getName));
        Map<Long, AdminUserDO> owners = users.getUserMap(rows.stream().map(CourseOfferingDO::getOwnerId).collect(Collectors.toSet()));
        return rows.stream().map(row -> BeanUtils.toBean(row, TeachingRunVO.Offering.class)
                .setSemesterName(names.get(row.getSemesterId())).setOwnerName(displayName(row.getOwnerId(), owners))
                .setEditable(row.getStatus() == DRAFT && can(() -> requireRun(course, row, OFFERING_EDIT)))
                .setCanChangeState(row.getStatus() != ARCHIVED && can(() -> requireRun(course, row, OFFERING_STATE)))
                .setCanViewClasses(can(() -> requireRun(course, row, CLASS_LIST)))
                .setCanCreateClass(isOpen(row) && can(() -> requireRun(course, row, CLASS_EDIT))))
                .collect(Collectors.toList());
    }

    public List<TeachingRunVO.Semester> semesterOptions(Long courseId) {
        catalog.requireCourse(courseId, OFFERING_EDIT, false);
        return BeanUtils.toBean(semesters.selectList(Wrappers.lambdaQuery(SemesterDO.class)
                .eq(SemesterDO::getStatus, ACTIVE).orderByDesc(SemesterDO::getStartsAt, SemesterDO::getId)),
                TeachingRunVO.Semester.class);
    }

    public Map<Long, String> staff(Long courseId, Long offeringId) {
        CourseDO course;
        if (offeringId == null) {
            course = catalog.requireCourse(courseId, OFFERING_EDIT, false);
        } else {
            CourseOfferingDO offering = offering(offeringId, false);
            course = course(offering.getCourseId(), false);
            requireRun(course, offering, CLASS_EDIT);
        }
        Set<Long> ids = courseMembers.selectList(Wrappers.lambdaQuery(CourseMemberDO.class)
                .eq(CourseMemberDO::getCourseId, course.getId()).eq(CourseMemberDO::getStatus, ACTIVE))
                .stream().map(CourseMemberDO::getUserId).collect(Collectors.toCollection(LinkedHashSet::new));
        ids.add(course.getOwnerId());
        return users.getUserMap(ids).values().stream().filter(account -> account.getStatus() == ACTIVE)
                .collect(Collectors.toMap(AdminUserDO::getId, AdminUserDO::getNickname));
    }

    public Long saveOffering(Long courseId, Long id, TeachingRunVO.OfferingForm form) {
        CourseDO course = id == null ? catalog.requireCourse(courseId, OFFERING_EDIT, true) : course(courseId, true);
        if (course.getStatus() != ACTIVE) throw exception(INVALID_STATE);
        CourseOfferingDO row = id == null ? null : offering(id, true);
        if (row != null) {
            if (!row.getCourseId().equals(courseId)) throw exception(RECORD_NOT_FOUND);
            requireRun(course, row, OFFERING_EDIT);
            if (row.getStatus() != DRAFT) throw exception(INVALID_STATE);
        }
        verifyWindow(form.getSemesterId(), form.getStartsAt(), form.getEndsAt());
        Long owner = form.getOwnerId() == null ? course.getOwnerId() : form.getOwnerId();
        requireStaff(course, owner);
        CourseOfferingDO saved = BeanUtils.toBean(form, CourseOfferingDO.class);
        saved.setCourseId(courseId).setOwnerId(owner).setName(form.getName().trim()).setStatus(DRAFT);
        return persist(() -> {
            if (row == null) offerings.insert(saved.setCode(EducationCode.issue(form.getCode(), "RUN")));
            else offerings.updateById(saved.setId(row.getId()));
            return saved.getId();
        });
    }

    public void changeOffering(Long id, int next) {
        CourseOfferingDO hint = offering(id, false);
        CourseDO course = course(hint.getCourseId(), true);
        CourseOfferingDO row = offering(id, true);
        requireRun(course, row, OFFERING_STATE);
        int status = row.getStatus();
        if (next == ACTIVE && status == DRAFT) {
            if (course.getStatus() != ACTIVE) throw exception(INVALID_STATE);
            verifyWindow(row.getSemesterId(), row.getStartsAt(), row.getEndsAt());
            if (!classes.exists(Wrappers.lambdaQuery(TeachingClassDO.class)
                    .eq(TeachingClassDO::getOfferingId, id).eq(TeachingClassDO::getStatus, ACTIVE))) {
                throw exception(INVALID_STATE);
            }
        } else if (next == ENDED && status == ACTIVE) {
            // 结束后所有教学班名册随开课只读。
        } else if (next == ARCHIVED && status == ENDED) {
            // 归档保留开课、教学班及成员历史。
        } else {
            throw exception(INVALID_STATE);
        }
        offerings.updateById(new CourseOfferingDO().setId(id).setStatus(next));
    }

    public List<TeachingRunVO.ClassRecord> listClasses(Long offeringId) {
        CourseOfferingDO offering = offering(offeringId, false);
        CourseDO course = course(offering.getCourseId(), false);
        OrganizationScope scope = authorization.scope(CLASS_LIST);
        Long actor = getLoginUserId();
        boolean activeMember = isActiveCourseMember(course.getId(), actor);
        LambdaQueryWrapper<TeachingClassDO> query = Wrappers.lambdaQuery(TeachingClassDO.class)
                .eq(TeachingClassDO::getOfferingId, offeringId).orderByAsc(TeachingClassDO::getName, TeachingClassDO::getId);
        if (!isManager(scope, course, offering, actor)) {
            if (!activeMember) return Collections.emptyList();
            query.and(q -> q.eq(TeachingClassDO::getTeacherId, actor).or().eq(TeachingClassDO::getAssistantId, actor));
        }
        List<TeachingClassDO> rows = classes.selectList(query);
        Set<Long> staff = rows.stream().flatMap(row -> java.util.stream.Stream.of(row.getTeacherId(), row.getAssistantId()))
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, AdminUserDO> accounts = users.getUserMap(staff);
        Map<Long, Long> counts = classHeadcounts(rows);
        OrganizationScope edit = scopeOrNull(CLASS_EDIT);
        OrganizationScope view = scopeOrNull(CLASS_MEMBERS);
        OrganizationScope roster = scopeOrNull(CLASS_ROSTER);
        OrganizationScope export = scopeOrNull(CLASS_EXPORT);
        OrganizationScope invites = scopeOrNull(INVITE_LIST);
        OrganizationScope issue = scopeOrNull(INVITE_EDIT);
        OrganizationScope approve = scopeOrNull(INVITE_APPROVE);
        OrganizationScope transfer = scopeOrNull(CLASS_TRANSFER);
        OrganizationScope merge = scopeOrNull(CLASS_MERGE);
        return rows.stream().map(row -> BeanUtils.toBean(row, TeachingRunVO.ClassRecord.class)
                .setTeacherName(displayName(row.getTeacherId(), accounts)).setAssistantName(displayName(row.getAssistantId(), accounts))
                .setStudentCount(counts.getOrDefault(row.getId(), 0L)).setEditable(isOpen(offering) && row.getStatus() != 2
                        && mayUseClass(edit, CLASS_EDIT, course, offering, row, actor, activeMember))
                .setRosterVisible(mayUseClass(view, CLASS_MEMBERS, course, offering, row, actor, activeMember))
                .setRosterEditable(isOpen(offering) && row.getStatus() == ACTIVE
                        && mayUseClass(roster, CLASS_ROSTER, course, offering, row, actor, activeMember))
                .setRosterExportable(mayUseClass(export, CLASS_EXPORT, course, offering, row, actor, activeMember))
                .setTransferable(canAdjust(transfer, CLASS_TRANSFER, course, offering, row, actor, activeMember))
                .setMergeable(canAdjust(merge, CLASS_MERGE, course, offering, row, actor, activeMember))
                .setInvitationsVisible(mayUseClass(invites, INVITE_LIST, course, offering, row, actor, activeMember))
                .setInvitationsEditable(offering.getStatus() == ACTIVE && row.getStatus() == ACTIVE
                        && mayUseClass(issue, INVITE_EDIT, course, offering, row, actor, activeMember))
                .setApprovable(mayUseClass(approve, INVITE_APPROVE, course, offering, row, actor, activeMember))).collect(Collectors.toList());
    }

    public Long saveClass(Long offeringId, Long id, TeachingRunVO.ClassForm form) {
        CourseOfferingDO hint = offering(offeringId, false);
        CourseDO course = course(hint.getCourseId(), true);
        CourseOfferingDO offering = offering(offeringId, true);
        requireRun(course, offering, CLASS_EDIT);
        if (!isOpen(offering) || course.getStatus() != ACTIVE) throw exception(INVALID_STATE);
        TeachingClassDO existing = id == null ? null : teachingClass(id, true);
        if (existing != null && (!existing.getOfferingId().equals(offeringId) || existing.getStatus() == 2)) {
            throw exception(INVALID_STATE);
        }
        Long teacher = form.getTeacherId() == null ? offering.getOwnerId() : form.getTeacherId();
        requireStaff(course, teacher);
        if (form.getAssistantId() != null) {
            if (form.getAssistantId().equals(teacher)) throw exception(INVALID_STATE);
            requireStaff(course, form.getAssistantId());
        }
        if (existing != null && headcount(id) > form.getCapacity()) throw exception(CLASS_CAPACITY);
        TeachingClassDO row = BeanUtils.toBean(form, TeachingClassDO.class).setOfferingId(offeringId)
                .setTeacherId(teacher).setName(form.getName().trim()).setStatus(ACTIVE);
        return persist(() -> {
            if (existing == null) classes.insert(row.setCode(EducationCode.issue(form.getCode(), "CLS")));
            else classes.update(null, Wrappers.lambdaUpdate(TeachingClassDO.class).eq(TeachingClassDO::getId, id)
                    .set(TeachingClassDO::getName, row.getName())
                    .set(row.getCode() != null, TeachingClassDO::getCode, row.getCode())
                    .set(TeachingClassDO::getTeacherId, teacher).set(TeachingClassDO::getAssistantId, form.getAssistantId())
                    .set(TeachingClassDO::getCapacity, form.getCapacity()));
            return existing == null ? row.getId() : id;
        });
    }

    public void changeClass(Long id, int status) {
        ClassContext context = context(id, CLASS_EDIT, true);
        if (context.row.getStatus() == 2 || !isOpen(context.offering)) throw exception(INVALID_STATE);
        classes.updateById(new TeachingClassDO().setId(id).setStatus(status));
    }

    public PageResult<TeachingRunVO.Member> roster(Long classId, TeachingRunVO.MemberFilter filter, String permission) {
        context(classId, permission, false);
        LambdaQueryWrapper<TeachingClassMemberDO> query = Wrappers.lambdaQuery(TeachingClassMemberDO.class)
                .eq(TeachingClassMemberDO::getTeachingClassId, classId)
                .eq(filter.getAdminClassId() != null, TeachingClassMemberDO::getAdminClassId, filter.getAdminClassId())
                .orderByAsc(TeachingClassMemberDO::getStatus, TeachingClassMemberDO::getId);
        if (filter.getKeyword() != null && !filter.getKeyword().trim().isEmpty()) {
            String keyword = filter.getKeyword().trim();
            // 仅在当前教学班成员中查找可见的姓名或学号。
            List<TeachingClassMemberDO> enrolled = members.selectList(query);
            Set<Long> ids = matchingMembers(enrolled, keyword).stream().map(TeachingClassMemberDO::getId)
                    .collect(Collectors.toSet());
            if (ids.isEmpty()) return PageResult.empty();
            query.in(TeachingClassMemberDO::getId, ids);
        }
        PageResult<TeachingClassMemberDO> page = members.selectPage(filter, query);
        return new PageResult<>(displayMembers(page.getList()), page.getTotal());
    }

    public Map<Long, String> sourceClasses(Long classId) {
        ClassContext context = context(classId, CLASS_ROSTER, false);
        OrganizationScope scope = authorization.scope(CLASS_ROSTER);
        LambdaQueryWrapper<AdminClassDO> query = Wrappers.lambdaQuery(AdminClassDO.class)
                .eq(AdminClassDO::getStatus, ACTIVE).orderByAsc(AdminClassDO::getName);
        if (!scope.isTenantWide()) {
            Set<Long> allowed = new HashSet<>(scope.getCollegeIds());
            allowed.add(context.course.getCollegeId());
            query.in(AdminClassDO::getCollegeId, allowed);
        }
        return adminClasses.selectList(query).stream()
                .collect(Collectors.toMap(AdminClassDO::getId, AdminClassDO::getName, (a, b) -> a, LinkedHashMap::new));
    }

    public PageResult<TeachingRunVO.Member> sourceStudents(Long classId, TeachingRunVO.MemberFilter filter) {
        ClassContext context = context(classId, CLASS_ROSTER, false);
        if (filter.getAdminClassId() == null) return PageResult.empty();
        source(context, filter.getAdminClassId());
        String keyword = filter.getKeyword();
        List<StudentProfileDO> rows = students.selectList(Wrappers.lambdaQuery(StudentProfileDO.class)
                .eq(StudentProfileDO::getAdminClassId, filter.getAdminClassId()).eq(StudentProfileDO::getStatus, ACTIVE)
                .orderByAsc(StudentProfileDO::getCode));
        Map<Long, AdminUserDO> accounts = userMapForStudents(rows);
        List<TeachingRunVO.Member> result = rows.stream().filter(student -> matches(student, accounts, keyword))
                .map(student -> new TeachingRunVO.Member().setStudentId(student.getId()).setUserId(student.getUserId())
                        .setStudentCode(student.getCode()).setName(displayName(student.getUserId(), accounts)))
                .collect(Collectors.toList());
        int offset = (int) Math.min(((long) filter.getPageNo() - 1) * filter.getPageSize(), result.size());
        return new PageResult<>(result.subList(offset, Math.min(offset + filter.getPageSize(), result.size())), (long) result.size());
    }

    public int addStudents(Long classId, TeachingRunVO.RosterChange form) {
        ClassContext context = context(classId, CLASS_ROSTER, true);
        requireOpenClass(context);
        Long adminClassId = form.getAdminClassId();
        if (adminClassId == null) throw exception(PROFILE_INPUT);
        source(context, adminClassId);
        List<Long> requested = form.getStudentIds();
        if (requested != null && requested.isEmpty()) return 0;
        LambdaQueryWrapper<StudentProfileDO> query = Wrappers.lambdaQuery(StudentProfileDO.class)
                .eq(StudentProfileDO::getAdminClassId, adminClassId).eq(StudentProfileDO::getStatus, ACTIVE);
        if (requested != null && !requested.isEmpty()) query.in(StudentProfileDO::getId, requested);
        List<StudentProfileDO> selected = students.selectList(query);
        if (requested != null && !requested.isEmpty() && new HashSet<>(requested).size() != selected.size()) {
            throw exception(PROFILE_INPUT);
        }
        return enroll(context, selected, requested == null ? "ADMIN_CLASS" : "MANUAL");
    }

    public int removeStudents(Long classId, List<Long> ids) {
        ClassContext context = context(classId, CLASS_ROSTER, true);
        requireOpenClass(context);
        if (ids.isEmpty()) return 0;
        List<TeachingClassMemberDO> selected = members.selectList(Wrappers.lambdaQuery(TeachingClassMemberDO.class)
                .in(TeachingClassMemberDO::getId, ids).eq(TeachingClassMemberDO::getTeachingClassId, classId));
        if (selected.size() != new HashSet<>(ids).size()) throw exception(RECORD_NOT_FOUND);
        int removed = 0;
        for (TeachingClassMemberDO member : selected) {
            if (member.getStatus() != ACTIVE) continue;
            members.updateById(new TeachingClassMemberDO().setId(member.getId()).setStatus(1));
            event(classId, member.getUserId(), "REMOVE", member.getJoinMethod());
            removed++;
        }
        return removed;
    }

    public List<ChapterVO.ClassOption> courseClassOptions(Long courseId, String permission, boolean openOnly) {
        OrganizationScope scope = authorization.scope(permission);
        CourseDO course = course(courseId, false);
        Long actor = getLoginUserId();
        boolean member = isActiveCourseMember(courseId, actor);
        LambdaQueryWrapper<CourseOfferingDO> query = Wrappers.lambdaQuery(CourseOfferingDO.class)
                .eq(CourseOfferingDO::getCourseId, courseId).orderByDesc(CourseOfferingDO::getId);
        if (openOnly) query.in(CourseOfferingDO::getStatus, ACTIVE, DRAFT);
        Map<Long, CourseOfferingDO> available = offerings.selectList(query).stream()
                .collect(Collectors.toMap(CourseOfferingDO::getId, row -> row));
        if (available.isEmpty()) return Collections.emptyList();
        return classes.selectList(Wrappers.lambdaQuery(TeachingClassDO.class).in(TeachingClassDO::getOfferingId, available.keySet())
                        .eq(openOnly, TeachingClassDO::getStatus, ACTIVE)
                        .orderByDesc(TeachingClassDO::getOfferingId).orderByAsc(TeachingClassDO::getName)).stream()
                .filter(row -> mayUseClass(scope, permission, course, available.get(row.getOfferingId()), row, actor, member))
                .map(row -> new ChapterVO.ClassOption().setId(row.getId()).setName(row.getName())
                        .setOffering(available.get(row.getOfferingId()).getName()))
                .collect(Collectors.toList());
    }

    public Map<Long, String> adjustmentTargets(Long classId, boolean merge) {
        String permission = merge ? CLASS_MERGE : CLASS_TRANSFER;
        ClassContext source = context(classId, permission, false);
        requireOpenClass(source);
        Long actor = getLoginUserId();
        OrganizationScope scope = authorization.scope(permission);
        boolean activeStaff = isActiveCourseMember(source.course.getId(), actor);
        return classes.selectList(Wrappers.lambdaQuery(TeachingClassDO.class)
                        .eq(TeachingClassDO::getOfferingId, source.offering.getId())
                        .eq(TeachingClassDO::getStatus, ACTIVE).ne(TeachingClassDO::getId, classId)
                        .orderByAsc(TeachingClassDO::getName, TeachingClassDO::getId)).stream()
                .filter(row -> mayUseClass(scope, permission, source.course, source.offering, row, actor, activeStaff))
                .collect(Collectors.toMap(TeachingClassDO::getId, TeachingClassDO::getName, (a, b) -> a, LinkedHashMap::new));
    }

    public TeachingRunVO.Adjustment adjust(Long classId, TeachingRunVO.AdjustmentForm form, boolean merge) {
        String permission = merge ? CLASS_MERGE : CLASS_TRANSFER;
        ClassContext source = context(classId, permission, true);
        requireOpenClass(source);
        if (classId.equals(form.getTargetClassId())) throw exception(PROFILE_INPUT);
        TeachingClassDO targetHint = teachingClass(form.getTargetClassId(), false);
        if (!source.offering.getId().equals(targetHint.getOfferingId())) throw exception(RECORD_NOT_FOUND);
        // The common course and offering are already locked, including during reverse transfers.
        ClassContext target = context(targetHint.getId(), permission, true);
        requireOpenClass(target);
        List<Long> requested = form.getMemberIds();
        if (merge ? requested != null : requested == null || requested.isEmpty()) throw exception(PROFILE_INPUT);
        LambdaQueryWrapper<TeachingClassMemberDO> query = Wrappers.lambdaQuery(TeachingClassMemberDO.class)
                .eq(TeachingClassMemberDO::getTeachingClassId, classId).eq(TeachingClassMemberDO::getStatus, ACTIVE);
        if (!merge) query.in(TeachingClassMemberDO::getId, requested);
        List<TeachingClassMemberDO> selected = members.selectList(query);
        if (!merge && selected.size() != new HashSet<>(requested).size()) throw exception(RECORD_NOT_FOUND);
        Set<Long> studentIds = selected.stream().map(TeachingClassMemberDO::getStudentId).collect(Collectors.toSet());
        List<StudentProfileDO> profiles = studentIds.isEmpty() ? Collections.emptyList() : students.selectByIds(studentIds);
        if (profiles.size() != studentIds.size()) throw exception(PROFILE_INPUT);

        TeachingClassAdjustmentDO adjustment = new TeachingClassAdjustmentDO().setSourceClassId(classId)
                .setTargetClassId(target.row.getId()).setOperation(merge ? "MERGE" : "TRANSFER")
                .setReason(form.getReason().trim()).setMovedCount(selected.size()).setDuplicateCount(0);
        adjustments.insert(adjustment);
        int added = enroll(target, profiles, "MANUAL", merge ? "MERGE_IN" : "MOVE_IN", adjustment.getId());
        for (TeachingClassMemberDO member : selected) {
            members.updateById(new TeachingClassMemberDO().setId(member.getId()).setStatus(1));
            event(classId, member.getUserId(), merge ? "MERGE_OUT" : "MOVE_OUT", member.getJoinMethod(), adjustment.getId());
        }
        adjustment.setDuplicateCount(selected.size() - added);
        adjustments.updateById(adjustment);
        if (merge) classes.updateById(new TeachingClassDO().setId(classId).setStatus(2));
        return describeAdjustment(adjustment, source.row, target.row);
    }

    public List<TeachingRunVO.Adjustment> adjustmentHistory(Long classId) {
        ClassContext context = context(classId, CLASS_MEMBERS, false);
        Long actor = getLoginUserId();
        OrganizationScope scope = authorization.scope(CLASS_MEMBERS);
        boolean activeStaff = isActiveCourseMember(context.course.getId(), actor);
        List<TeachingClassAdjustmentDO> history = adjustments.selectList(Wrappers.lambdaQuery(TeachingClassAdjustmentDO.class)
                .and(q -> q.eq(TeachingClassAdjustmentDO::getSourceClassId, classId)
                        .or().eq(TeachingClassAdjustmentDO::getTargetClassId, classId))
                .orderByDesc(TeachingClassAdjustmentDO::getId).last("LIMIT 200"));
        if (history.isEmpty()) return Collections.emptyList();
        Set<Long> ids = new HashSet<>();
        history.forEach(item -> {
            ids.add(item.getSourceClassId());
            ids.add(item.getTargetClassId());
        });
        Map<Long, TeachingClassDO> visible = classes.selectByIds(ids).stream()
                .filter(row -> mayUseClass(scope, CLASS_MEMBERS, context.course, context.offering, row, actor, activeStaff))
                .collect(Collectors.toMap(TeachingClassDO::getId, row -> row));
        return history.stream().filter(row -> visible.containsKey(row.getSourceClassId())
                        && visible.containsKey(row.getTargetClassId()))
                .map(row -> describeAdjustment(row, visible.get(row.getSourceClassId()), visible.get(row.getTargetClassId())))
                .collect(Collectors.toList());
    }

    private static TeachingRunVO.Adjustment describeAdjustment(TeachingClassAdjustmentDO adjustment,
            TeachingClassDO source, TeachingClassDO target) {
        return BeanUtils.toBean(adjustment, TeachingRunVO.Adjustment.class)
                .setSourceName(source.getName()).setTargetName(target.getName());
    }

    public List<TeachingClassMemberHistoryDO> history(Long classId) {
        context(classId, CLASS_MEMBERS, false);
        return histories.selectList(Wrappers.lambdaQuery(TeachingClassMemberHistoryDO.class)
                .eq(TeachingClassMemberHistoryDO::getTeachingClassId, classId).orderByDesc(TeachingClassMemberHistoryDO::getId)
                .last("LIMIT 200"));
    }

    public ClassContext context(Long classId, String permission, boolean lock) {
        OrganizationScope scope = authorization.scope(permission);
        TeachingClassDO hint = teachingClass(classId, false);
        CourseOfferingDO run = offering(hint.getOfferingId(), false);
        CourseDO course = course(run.getCourseId(), lock);
        CourseOfferingDO offering = lock ? offering(run.getId(), true) : run;
        TeachingClassDO row = lock ? teachingClass(classId, true) : hint;
        Long actor = getLoginUserId();
        boolean member = isActiveCourseMember(course.getId(), actor);
        if (!mayUseClass(scope, permission, course, offering, row, actor, member)) throw exception(RECORD_NOT_FOUND);
        return new ClassContext(course, offering, row);
    }

    public ClassContext uncheckedContext(Long classId, boolean lock) {
        TeachingClassDO hint = teachingClass(classId, false);
        CourseOfferingDO run = offering(hint.getOfferingId(), false);
        return new ClassContext(course(run.getCourseId(), lock), lock ? offering(run.getId(), true) : run,
                lock ? teachingClass(classId, true) : hint);
    }

    public ClassContext learnerContext(Long classId, boolean lock) {
        LambdaQueryWrapper<TeachingClassMemberDO> membership = Wrappers.lambdaQuery(TeachingClassMemberDO.class)
                .eq(TeachingClassMemberDO::getTeachingClassId, classId).eq(TeachingClassMemberDO::getUserId, getLoginUserId())
                .eq(TeachingClassMemberDO::getStatus, ACTIVE);
        if (!members.exists(membership)) throw exception(RECORD_NOT_FOUND);
        ClassContext context = uncheckedContext(classId, lock);
        if (context.offering.getStatus() == DRAFT || (lock && !members.exists(membership))) throw exception(RECORD_NOT_FOUND);
        return context;
    }

    public int enroll(ClassContext context, List<StudentProfileDO> selected, String method) {
        return enroll(context, selected, method, "JOIN", null);
    }

    private int enroll(ClassContext context, List<StudentProfileDO> selected, String method, String action, Long adjustmentId) {
        if (selected.isEmpty()) return 0;
        // 租户 SQL 改写会重排 ORDER BY 与 FOR UPDATE，此处只按档案主键加锁。
        Map<Long, StudentProfileDO> currentProfiles = students.selectList(Wrappers.lambdaQuery(StudentProfileDO.class)
                .in(StudentProfileDO::getId, selected.stream().map(StudentProfileDO::getId).collect(Collectors.toSet()))
                .last("FOR UPDATE")).stream()
                .collect(Collectors.toMap(StudentProfileDO::getId, row -> row));
        Map<Long, AdminUserDO> accounts = userMapForStudents(selected);
        if (selected.stream().anyMatch(student -> {
            AdminUserDO account = accounts.get(student.getUserId());
            StudentProfileDO current = currentProfiles.get(student.getId());
            return account == null || account.getStatus() != ACTIVE || current == null || current.getStatus() != ACTIVE
                    || !current.getAdminClassId().equals(student.getAdminClassId());
        })) throw exception(PROFILE_INPUT);
        Long classId = context.row.getId();
        Set<Long> ids = selected.stream().map(StudentProfileDO::getUserId).collect(Collectors.toSet());
        Map<Long, TeachingClassMemberDO> existing = members.selectList(Wrappers.lambdaQuery(TeachingClassMemberDO.class)
                .eq(TeachingClassMemberDO::getTeachingClassId, classId).in(TeachingClassMemberDO::getUserId, ids))
                .stream().collect(Collectors.toMap(TeachingClassMemberDO::getUserId, member -> member));
        List<StudentProfileDO> remaining = selected.stream().filter(student -> {
            TeachingClassMemberDO member = existing.get(student.getUserId());
            return member == null || member.getStatus() != ACTIVE;
        }).collect(Collectors.toList());
        if (headcount(classId) + remaining.size() > context.row.getCapacity()) throw exception(CLASS_CAPACITY);
        for (StudentProfileDO student : remaining) {
            TeachingClassMemberDO previous = existing.get(student.getUserId());
            TeachingClassMemberDO member = new TeachingClassMemberDO().setTeachingClassId(classId).setUserId(student.getUserId())
                    .setStudentId(student.getId()).setAdminClassId(student.getAdminClassId()).setJoinMethod(method)
                    .setStatus(ACTIVE).setJoinedAt(LocalDateTime.now().withNano(0));
            if (previous == null) members.insert(member);
            else members.updateById(member.setId(previous.getId()));
            event(classId, student.getUserId(), action, method, adjustmentId);
        }
        return remaining.size();
    }

    public void requireOpenClass(ClassContext context) {
        if (!isOpen(context.offering) || context.row.getStatus() != ACTIVE || context.course.getStatus() != ACTIVE) {
            throw exception(INVALID_STATE);
        }
    }

    @RequiredArgsConstructor
    public static class ClassContext {
        public final CourseDO course;
        public final CourseOfferingDO offering;
        public final TeachingClassDO row;
    }

    private void source(ClassContext target, Long id) {
        AdminClassDO row = adminClasses.selectById(id);
        if (row == null || row.getStatus() != ACTIVE || (!row.getCollegeId().equals(target.course.getCollegeId())
                && !authorization.scope(CLASS_ROSTER).covers(row.getCollegeId()))) throw exception(RECORD_NOT_FOUND);
    }

    private List<TeachingClassMemberDO> matchingMembers(List<TeachingClassMemberDO> records, String keyword) {
        Map<Long, StudentProfileDO> profiles = studentMap(records);
        Map<Long, AdminUserDO> accounts = users.getUserMap(records.stream().map(TeachingClassMemberDO::getUserId).collect(Collectors.toSet()));
        return records.stream().filter(record -> matches(profiles.get(record.getStudentId()), accounts, keyword))
                .collect(Collectors.toList());
    }

    private static boolean matches(StudentProfileDO student, Map<Long, AdminUserDO> accounts, String keyword) {
        if (keyword == null || keyword.isEmpty()) return true;
        if (student == null) return false;
        String needle = keyword.trim().toLowerCase(Locale.ROOT);
        return student.getCode().toLowerCase(Locale.ROOT).contains(needle)
                || displayName(student.getUserId(), accounts).toLowerCase(Locale.ROOT).contains(needle);
    }

    private List<TeachingRunVO.Member> displayMembers(List<TeachingClassMemberDO> rows) {
        Map<Long, StudentProfileDO> profiles = studentMap(rows);
        Map<Long, AdminUserDO> accounts = users.getUserMap(rows.stream().map(TeachingClassMemberDO::getUserId).collect(Collectors.toSet()));
        Set<Long> classes = rows.stream().map(TeachingClassMemberDO::getAdminClassId).collect(Collectors.toSet());
        Map<Long, String> names = classes.isEmpty() ? Collections.emptyMap() : adminClasses.selectByIds(classes).stream()
                .collect(Collectors.toMap(AdminClassDO::getId, AdminClassDO::getName));
        return rows.stream().map(row -> BeanUtils.toBean(row, TeachingRunVO.Member.class)
                .setName(displayName(row.getUserId(), accounts)).setAdminClassName(names.get(row.getAdminClassId()))
                .setStudentCode(profiles.containsKey(row.getStudentId()) ? profiles.get(row.getStudentId()).getCode() : null))
                .collect(Collectors.toList());
    }

    private Map<Long, StudentProfileDO> studentMap(List<TeachingClassMemberDO> rows) {
        Set<Long> ids = rows.stream().map(TeachingClassMemberDO::getStudentId).collect(Collectors.toSet());
        return ids.isEmpty() ? Collections.emptyMap() : students.selectByIds(ids).stream()
                .collect(Collectors.toMap(StudentProfileDO::getId, row -> row));
    }

    private Map<Long, AdminUserDO> userMapForStudents(List<StudentProfileDO> rows) {
        return users.getUserMap(rows.stream().map(StudentProfileDO::getUserId).collect(Collectors.toSet()));
    }

    private void requireRun(CourseDO course, CourseOfferingDO offering, String permission) {
        OrganizationScope scope = authorization.scope(permission);
        Long actor = getLoginUserId();
        if (isManager(scope, course, offering, actor)) return;
        if (CLASS_LIST.equals(permission) && isActiveCourseMember(course.getId(), actor)
                && classes.exists(Wrappers.lambdaQuery(TeachingClassDO.class)
                .eq(TeachingClassDO::getOfferingId, offering.getId())
                .and(q -> q.eq(TeachingClassDO::getTeacherId, actor).or().eq(TeachingClassDO::getAssistantId, actor)))) return;
        throw denied();
    }

    private static boolean mayUseClass(OrganizationScope scope, String permission, CourseDO course,
                                       CourseOfferingDO offering, TeachingClassDO row, Long actor, boolean member) {
        if (scope == null) return false;
        if (isManager(scope, course, offering, actor)) return true;
        if (CLASS_EDIT.equals(permission) || CLASS_MERGE.equals(permission)) return false;
        return member && (actor.equals(row.getTeacherId()) || actor.equals(row.getAssistantId()));
    }

    private static boolean canAdjust(OrganizationScope scope, String permission, CourseDO course,
            CourseOfferingDO offering, TeachingClassDO row, Long actor, boolean member) {
        return isOpen(offering) && course.getStatus() == ACTIVE && row.getStatus() == ACTIVE
                && mayUseClass(scope, permission, course, offering, row, actor, member);
    }

    private OrganizationScope scopeOrNull(String permission) {
        try { return authorization.scope(permission); }
        catch (AccessDeniedException ignored) { return null; }
    }

    private static boolean isManager(OrganizationScope scope, CourseDO course, CourseOfferingDO run, Long actor) {
        return scope.covers(course.getCollegeId()) || actor.equals(course.getOwnerId()) || actor.equals(run.getOwnerId());
    }

    private void requireStaff(CourseDO course, Long accountId) {
        if (accountId.equals(course.getOwnerId())) return;
        AdminUserDO account = users.getUser(accountId);
        if (account == null || account.getStatus() != ACTIVE || !isActiveCourseMember(course.getId(), accountId)) {
            throw exception(COURSE_OWNER);
        }
    }

    private boolean isActiveCourseMember(Long courseId, Long accountId) {
        return courseMembers.exists(Wrappers.lambdaQuery(CourseMemberDO.class).eq(CourseMemberDO::getCourseId, courseId)
                .eq(CourseMemberDO::getUserId, accountId).eq(CourseMemberDO::getStatus, ACTIVE));
    }

    private void verifyWindow(Long id, java.time.LocalDate start, java.time.LocalDate end) {
        SemesterDO semester = semesters.selectOne(Wrappers.lambdaQuery(SemesterDO.class)
                .eq(SemesterDO::getId, id).last("FOR UPDATE"));
        if (semester == null || semester.getStatus() != ACTIVE) throw exception(INVALID_STATE);
        if (start.isAfter(end) || start.isBefore(semester.getStartsAt()) || end.isAfter(semester.getEndsAt())) {
            throw exception(DATE_RANGE);
        }
    }

    private long headcount(Long classId) {
        return members.selectCount(Wrappers.lambdaQuery(TeachingClassMemberDO.class)
                .eq(TeachingClassMemberDO::getTeachingClassId, classId).eq(TeachingClassMemberDO::getStatus, ACTIVE));
    }

    private Map<Long, Long> classHeadcounts(List<TeachingClassDO> rows) {
        List<Long> ids = rows.stream().map(TeachingClassDO::getId).collect(Collectors.toList());
        if (ids.isEmpty()) return Collections.emptyMap();
        return members.selectList(Wrappers.lambdaQuery(TeachingClassMemberDO.class)
                .select(TeachingClassMemberDO::getTeachingClassId).in(TeachingClassMemberDO::getTeachingClassId, ids)
                .eq(TeachingClassMemberDO::getStatus, ACTIVE)).stream()
                .collect(Collectors.groupingBy(TeachingClassMemberDO::getTeachingClassId, Collectors.counting()));
    }

    private void event(Long classId, Long userId, String action, String method) {
        event(classId, userId, action, method, null);
    }

    private void event(Long classId, Long userId, String action, String method, Long adjustmentId) {
        histories.insert(new TeachingClassMemberHistoryDO().setTeachingClassId(classId).setUserId(userId)
                .setAction(action).setMethod(method).setAdjustmentId(adjustmentId));
    }

    private CourseDO course(Long id, boolean lock) {
        CourseDO row = courses.selectOne(Wrappers.lambdaQuery(CourseDO.class).eq(CourseDO::getId, id).last(lock, "FOR UPDATE"));
        if (row == null) throw exception(RECORD_NOT_FOUND);
        return row;
    }

    private CourseOfferingDO offering(Long id, boolean lock) {
        CourseOfferingDO row = offerings.selectOne(Wrappers.lambdaQuery(CourseOfferingDO.class)
                .eq(CourseOfferingDO::getId, id).last(lock, "FOR UPDATE"));
        if (row == null) throw exception(RECORD_NOT_FOUND);
        return row;
    }

    private TeachingClassDO teachingClass(Long id, boolean lock) {
        TeachingClassDO row = classes.selectOne(Wrappers.lambdaQuery(TeachingClassDO.class)
                .eq(TeachingClassDO::getId, id).last(lock, "FOR UPDATE"));
        if (row == null) throw exception(RECORD_NOT_FOUND);
        return row;
    }

    private static boolean isOpen(CourseOfferingDO offering) {
        return offering.getStatus() == ACTIVE || offering.getStatus() == DRAFT;
    }

    private static boolean can(Runnable action) {
        try { action.run(); return true; }
        catch (AccessDeniedException ignored) { return false; }
    }

    private static String displayName(Long id, Map<Long, AdminUserDO> accounts) {
        if (id == null) return null;
        AdminUserDO user = accounts.get(id);
        return user == null ? "账号 #" + id : user.getNickname();
    }

    private static Long persist(Supplier<Long> operation) {
        try { return operation.get(); }
        catch (DuplicateKeyException e) { throw exception(DUPLICATE); }
    }
}
