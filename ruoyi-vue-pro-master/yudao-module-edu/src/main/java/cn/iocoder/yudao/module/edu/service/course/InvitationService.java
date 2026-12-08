package cn.iocoder.yudao.module.edu.service.course;

import cn.hutool.crypto.digest.DigestUtil;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.edu.controller.admin.vo.InvitationVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.TeachingRunVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.*;
import cn.iocoder.yudao.module.edu.dal.mysql.*;
import cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils.getLoginUserId;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
public class InvitationService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int PENDING = 0;
    private static final int APPROVED = 1;
    private static final int REJECTED = 2;

    private final CourseInvitationMapper invitations;
    private final JoinApplicationMapper applications;
    private final TeachingClassMemberMapper members;
    private final StudentProfileMapper students;
    private final SemesterMapper semesters;
    private final AdminUserService users;
    private final TeachingRunService runs;
    private final EducationAuthorizationService authorization;

    public PageResult<InvitationVO.Record> invitations(Long classId, PageParam page) {
        runs.context(classId, INVITE_LIST, false);
        PageResult<CourseInvitationDO> result = invitations.selectPage(page, Wrappers.lambdaQuery(CourseInvitationDO.class)
                .eq(CourseInvitationDO::getTeachingClassId, classId).orderByDesc(CourseInvitationDO::getId));
        return BeanUtils.toBean(result, InvitationVO.Record.class);
    }

    public InvitationVO.Record issue(Long classId, InvitationVO.Create form, Long replaces) {
        TeachingRunService.ClassContext context = runs.context(classId, INVITE_EDIT, true);
        requirePublished(context);
        if (replaces != null) {
            CourseInvitationDO old = invitations.selectById(replaces);
            if (old == null || !classId.equals(old.getTeachingClassId())) throw exception(RECORD_NOT_FOUND);
            invitations.updateById(new CourseInvitationDO().setId(old.getId()).setStatus(1));
        }
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        CourseInvitationDO row = new CourseInvitationDO().setTeachingClassId(classId).setCodeDigest(DigestUtil.sha256Hex(code))
                .setExpiresAt(LocalDateTime.now().withNano(0).plusHours(form.getHours()))
                .setUseLimit(form.getUseLimit()).setUsedCount(0).setApprovalRequired(form.isApprovalRequired()).setStatus(0);
        invitations.insert(row);
        return BeanUtils.toBean(row, InvitationVO.Record.class).setCode(code);
    }

    public void disable(Long classId, Long ref) {
        runs.context(classId, INVITE_EDIT, true);
        CourseInvitationDO row = invitations.selectById(ref);
        if (row == null || !classId.equals(row.getTeachingClassId())) throw exception(RECORD_NOT_FOUND);
        invitations.updateById(new CourseInvitationDO().setId(ref).setStatus(1));
    }

    public InvitationVO.LearningCourse preview(String code) {
        requireLearner();
        CourseInvitationDO invitation = fromCode(code, false);
        TeachingRunService.ClassContext context = runs.uncheckedContext(invitation.getTeachingClassId(), false);
        requireUsable(invitation, context);
        return learning(context, false).setApprovalRequired(Boolean.TRUE.equals(invitation.getApprovalRequired()));
    }

    public String join(String code) {
        StudentProfileDO student = requireLearner();
        CourseInvitationDO hint = fromCode(code, false);
        TeachingRunService.ClassContext context = runs.uncheckedContext(hint.getTeachingClassId(), true);
        Long classId = context.row.getId();
        Long userId = student.getUserId();
        if (members.exists(Wrappers.lambdaQuery(TeachingClassMemberDO.class)
                .eq(TeachingClassMemberDO::getTeachingClassId, classId).eq(TeachingClassMemberDO::getUserId, userId)
                .eq(TeachingClassMemberDO::getStatus, 0))) return "JOINED";
        if (applications.exists(Wrappers.lambdaQuery(JoinApplicationDO.class)
                .eq(JoinApplicationDO::getTeachingClassId, classId).eq(JoinApplicationDO::getUserId, userId)
                .eq(JoinApplicationDO::getStatus, PENDING))) return "PENDING";
        CourseInvitationDO invitation = fromCode(code, true);
        requireUsable(invitation, context);
        String result;
        if (Boolean.TRUE.equals(invitation.getApprovalRequired())) {
            applications.insert(new JoinApplicationDO().setTeachingClassId(classId).setInvitationId(invitation.getId())
                    .setUserId(userId).setStatus(PENDING));
            result = "PENDING";
        } else {
            runs.enroll(context, Collections.singletonList(student), "INVITE");
            result = "JOINED";
        }
        invitations.updateById(new CourseInvitationDO().setId(invitation.getId()).setUsedCount(invitation.getUsedCount() + 1));
        return result;
    }

    public PageResult<InvitationVO.Application> queue(Long classId, PageParam page) {
        TeachingRunService.ClassContext context = runs.context(classId, INVITE_APPROVE, false);
        PageResult<JoinApplicationDO> result = applications.selectPage(page, Wrappers.lambdaQuery(JoinApplicationDO.class)
                .eq(JoinApplicationDO::getTeachingClassId, classId).orderByAsc(JoinApplicationDO::getStatus)
                .orderByDesc(JoinApplicationDO::getId));
        Map<Long, AdminUserDO> accounts = users.getUserMap(result.getList().stream().map(JoinApplicationDO::getUserId)
                .collect(Collectors.toSet()));
        return new PageResult<>(result.getList().stream().map(row -> {
            AdminUserDO user = accounts.get(row.getUserId());
            return application(row, context).setStudentName(user == null ? "账号 #" + row.getUserId() : user.getNickname());
        }).collect(Collectors.toList()), result.getTotal());
    }

    public void decide(Long classId, Long id, boolean approve) {
        TeachingRunService.ClassContext context = runs.context(classId, INVITE_APPROVE, true);
        JoinApplicationDO pending = applications.selectOne(Wrappers.lambdaQuery(JoinApplicationDO.class)
                .eq(JoinApplicationDO::getId, id).eq(JoinApplicationDO::getTeachingClassId, classId).last("FOR UPDATE"));
        if (pending == null) throw exception(RECORD_NOT_FOUND);
        if (pending.getStatus() != PENDING) throw exception(INVALID_STATE);
        if (approve) {
            requirePublished(context);
            runs.enroll(context, Collections.singletonList(student(pending.getUserId())), "INVITE");
        }
        applications.updateById(new JoinApplicationDO().setId(id).setStatus(approve ? APPROVED : REJECTED)
                .setDecidedBy(getLoginUserId()).setDecidedAt(LocalDateTime.now().withNano(0)));
    }

    public PageResult<InvitationVO.Application> myApplications(PageParam page, Long semesterId) {
        requireLearner();
        PageResult<JoinApplicationDO> result = applications.selectPage(page, Wrappers.lambdaQuery(JoinApplicationDO.class)
                .eq(JoinApplicationDO::getUserId, getLoginUserId())
                .apply(semesterId != null, "EXISTS (SELECT 1 FROM edu_teaching_class tc JOIN edu_course_offering eo"
                        + " ON eo.id=tc.offering_id AND eo.tenant_id=tc.tenant_id AND eo.deleted=0"
                        + " WHERE tc.id=edu_join_application.teaching_class_id AND tc.tenant_id=edu_join_application.tenant_id"
                        + " AND tc.deleted=0 AND eo.semester_id={0})", semesterId)
                .orderByDesc(JoinApplicationDO::getId));
        return new PageResult<>(result.getList().stream()
                .map(row -> application(row, runs.uncheckedContext(row.getTeachingClassId(), false)))
                .collect(Collectors.toList()), result.getTotal());
    }

    public List<TeachingRunVO.Semester> mySemesters() {
        authorization.requireFunction(WORKSPACE_LEARNING);
        return BeanUtils.toBean(semesters.selectList(Wrappers.lambdaQuery(SemesterDO.class)
                .eq(SemesterDO::getCurrentFlag, true).or().apply(
                        "EXISTS (SELECT 1 FROM edu_course_offering eo JOIN edu_teaching_class tc"
                        + " ON tc.offering_id=eo.id AND tc.tenant_id=eo.tenant_id AND tc.deleted=0"
                        + " JOIN edu_teaching_class_member cm ON cm.teaching_class_id=tc.id AND cm.tenant_id=tc.tenant_id"
                        + " AND cm.deleted=0 AND cm.status=0 AND cm.user_id={0}"
                        + " WHERE eo.tenant_id=edu_semester.tenant_id AND eo.semester_id=edu_semester.id AND eo.deleted=0)",
                        getLoginUserId()).or().apply(
                        "EXISTS (SELECT 1 FROM edu_course_offering eo JOIN edu_teaching_class tc"
                        + " ON tc.offering_id=eo.id AND tc.tenant_id=eo.tenant_id AND tc.deleted=0"
                        + " JOIN edu_join_application ja ON ja.teaching_class_id=tc.id AND ja.tenant_id=tc.tenant_id"
                        + " AND ja.deleted=0 AND ja.user_id={0}"
                        + " WHERE eo.tenant_id=edu_semester.tenant_id AND eo.semester_id=edu_semester.id AND eo.deleted=0)",
                        getLoginUserId()).orderByDesc(SemesterDO::getStartsAt, SemesterDO::getId)), TeachingRunVO.Semester.class);
    }

    public PageResult<InvitationVO.LearningCourse> myCourses(PageParam page, Boolean history, Long semesterId) {
        authorization.requireFunction(WORKSPACE_LEARNING);
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TeachingClassMemberDO> query =
                Wrappers.lambdaQuery(TeachingClassMemberDO.class)
                .eq(TeachingClassMemberDO::getUserId, getLoginUserId()).eq(TeachingClassMemberDO::getStatus, 0)
                .orderByDesc(TeachingClassMemberDO::getJoinedAt, TeachingClassMemberDO::getId);
        if (history != null || semesterId != null) {
            query.apply("EXISTS (SELECT 1 FROM edu_teaching_class tc JOIN edu_course_offering eo"
                    + " ON eo.id=tc.offering_id AND eo.tenant_id=tc.tenant_id AND eo.deleted=0"
                    + " WHERE tc.id=edu_teaching_class_member.teaching_class_id"
                    + " AND tc.tenant_id=edu_teaching_class_member.tenant_id AND tc.deleted=0"
                    + (history == null ? "" : history ? " AND eo.status IN (2,3)" : " AND eo.status IN (0,1)")
                    + (semesterId == null ? "" : " AND eo.semester_id={0}") + ")",
                    semesterId == null ? new Object[0] : new Object[]{semesterId});
        }
        PageResult<TeachingClassMemberDO> result = members.selectPage(page, query);
        return new PageResult<>(result.getList().stream()
                .map(row -> learning(runs.uncheckedContext(row.getTeachingClassId(), false), true))
                .collect(Collectors.toList()), result.getTotal());
    }

    public InvitationVO.LearningCourse myCourse(Long classId) {
        authorization.requireFunction(WORKSPACE_LEARNING);
        if (!members.exists(Wrappers.lambdaQuery(TeachingClassMemberDO.class)
                .eq(TeachingClassMemberDO::getTeachingClassId, classId).eq(TeachingClassMemberDO::getUserId, getLoginUserId())
                .eq(TeachingClassMemberDO::getStatus, 0))) throw exception(RECORD_NOT_FOUND);
        return learning(runs.uncheckedContext(classId, false), true);
    }

    private StudentProfileDO requireLearner() {
        authorization.requireFunction(WORKSPACE_LEARNING);
        authorization.requireFunction(INVITE_JOIN);
        return student(getLoginUserId());
    }

    private StudentProfileDO student(Long userId) {
        StudentProfileDO student = students.selectOne(Wrappers.lambdaQuery(StudentProfileDO.class)
                .eq(StudentProfileDO::getUserId, userId).eq(StudentProfileDO::getStatus, 0));
        if (student == null) throw exception(PROFILE_INPUT);
        return student;
    }

    private CourseInvitationDO fromCode(String code, boolean lock) {
        CourseInvitationDO row = invitations.selectOne(Wrappers.lambdaQuery(CourseInvitationDO.class)
                .eq(CourseInvitationDO::getCodeDigest, DigestUtil.sha256Hex(code)).last(lock, "FOR UPDATE"));
        if (row == null) throw exception(INVITE_UNAVAILABLE);
        return row;
    }

    private void requirePublished(TeachingRunService.ClassContext context) {
        runs.requireOpenClass(context);
        if (context.offering.getStatus() != 0) throw exception(INVALID_STATE);
    }

    private void requireUsable(CourseInvitationDO invitation, TeachingRunService.ClassContext context) {
        if (invitation.getStatus() != 0 || invitation.getUsedCount() >= invitation.getUseLimit()
                || !invitation.getExpiresAt().isAfter(LocalDateTime.now())
                || context.row.getStatus() != 0 || context.offering.getStatus() != 0 || context.course.getStatus() != 0) {
            throw exception(INVITE_UNAVAILABLE);
        }
    }

    private InvitationVO.LearningCourse learning(TeachingRunService.ClassContext context, boolean details) {
        SemesterDO semester = semesters.selectById(context.offering.getSemesterId());
        AdminUserDO teacher = users.getUser(context.row.getTeacherId());
        return new InvitationVO.LearningCourse().setClassId(context.row.getId()).setClassName(context.row.getName())
                .setCourseCode(context.course.getCode()).setCourseName(context.course.getName())
                .setOfferingName(context.offering.getName()).setSemesterName(semester.getName()).setSemesterId(semester.getId())
                .setTeacherName(teacher == null ? null : teacher.getNickname()).setStatus(context.offering.getStatus())
                .setDescription(details ? context.course.getDescription() : null)
                .setCoverUrl(details ? context.course.getCoverUrl() : null);
    }

    private static InvitationVO.Application application(JoinApplicationDO row, TeachingRunService.ClassContext context) {
        return BeanUtils.toBean(row, InvitationVO.Application.class).setClassId(context.row.getId())
                .setClassName(context.row.getName()).setCourseName(context.course.getName());
    }
}
