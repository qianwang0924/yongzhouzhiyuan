package cn.iocoder.yudao.module.edu.service.academic;

import cn.iocoder.yudao.module.edu.service.EducationCode;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.edu.controller.admin.vo.CalendarPageReqVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.CalendarSaveReqVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.SemesterCreateReqVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.AcademicYearDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.CourseOfferingDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.SemesterDO;
import cn.iocoder.yudao.module.edu.dal.mysql.AcademicYearMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.CourseOfferingMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.SemesterMapper;
import cn.iocoder.yudao.module.edu.service.permission.CalendarScope;
import cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;
import static cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService.denied;

@Service
@RequiredArgsConstructor
public class CalendarService {
    static final int ENABLED = 0;
    static final int DISABLED = 1;
    static final int ARCHIVED = 2;

    private final AcademicYearMapper years;
    private final SemesterMapper semesters;
    private final CourseOfferingMapper offerings;
    private final EducationAuthorizationService authorization;

    public PageResult<AcademicYearDO> pageYears(CalendarPageReqVO request) {
        LambdaQueryWrapper<AcademicYearDO> query = Wrappers.lambdaQuery(AcademicYearDO.class)
                .eq(request.getStatus() != null, AcademicYearDO::getStatus, request.getStatus())
                .orderByDesc(AcademicYearDO::getStartsAt, AcademicYearDO::getId);
        if (hasKeyword(request)) {
            query.and(q -> q.like(AcademicYearDO::getName, request.getKeyword())
                    .or().like(AcademicYearDO::getCode, request.getKeyword()));
        }
        authorization.calendarScope(LIST).restrict(query, AcademicYearDO::getId);
        return years.selectPage(request, query);
    }

    public PageResult<SemesterDO> pageSemesters(CalendarPageReqVO request) {
        LambdaQueryWrapper<SemesterDO> query = Wrappers.lambdaQuery(SemesterDO.class)
                .eq(request.getAcademicYearId() != null, SemesterDO::getAcademicYearId, request.getAcademicYearId())
                .eq(request.getStatus() != null, SemesterDO::getStatus, request.getStatus())
                .orderByDesc(SemesterDO::getCurrentFlag, SemesterDO::getStartsAt, SemesterDO::getId);
        if (hasKeyword(request)) {
            query.and(q -> q.like(SemesterDO::getName, request.getKeyword())
                    .or().like(SemesterDO::getCode, request.getKeyword()));
        }
        authorization.calendarScope(LIST).restrict(query, SemesterDO::getAcademicYearId);
        return semesters.selectPage(request, query);
    }

    public AcademicYearDO getYear(Long id) {
        return findYear(authorization.calendarScope(QUERY), id, false);
    }

    public SemesterDO getSemester(Long id) {
        return findSemester(authorization.calendarScope(QUERY), id);
    }

    public Map<String, CalendarScope> capabilities() {
        authorization.calendarScope(LIST);
        Map<String, CalendarScope> result = new LinkedHashMap<>();
        for (String action : Arrays.asList(ADD, EDIT, ACTIVATE, ARCHIVE)) {
            try {
                result.put(action, authorization.calendarScope(action));
            } catch (AccessDeniedException ignored) {
                // 缺失的能力不会出现在页面操作栏。
            }
        }
        return result;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long createYear(CalendarSaveReqVO request) {
        requireTenant(ADD);
        validateDates(request.getStartsAt(), request.getEndsAt());
        AcademicYearDO year = new AcademicYearDO().setStatus(ENABLED)
                .setCode(EducationCode.issue(request.getCode(), "AY"));
        fillYear(year, request);
        save(() -> years.insert(year));
        return year.getId();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateYear(Long id, CalendarSaveReqVO request) {
        AcademicYearDO year = findYear(authorization.calendarScope(EDIT), id, true);
        requireWritable(year.getStatus());
        validateDates(request.getStartsAt(), request.getEndsAt());
        long outside = semesters.selectCount(Wrappers.lambdaQuery(SemesterDO.class)
                .eq(SemesterDO::getAcademicYearId, id)
                .and(q -> q.lt(SemesterDO::getStartsAt, request.getStartsAt())
                        .or().gt(SemesterDO::getEndsAt, request.getEndsAt())));
        if (outside != 0) {
            throw exception(DATE_RANGE);
        }
        fillYear(year, request);
        save(() -> years.updateById(year));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void archiveYear(Long id) {
        AcademicYearDO year = findYear(authorization.calendarScope(ARCHIVE), id, true);
        if (year.getStatus() == ARCHIVED) {
            return;
        }
        if (semesters.selectCount(Wrappers.lambdaQuery(SemesterDO.class)
                .eq(SemesterDO::getAcademicYearId, id).ne(SemesterDO::getStatus, ARCHIVED)) > 0) {
            throw exception(YEAR_HAS_TERMS);
        }
        years.updateById(new AcademicYearDO().setId(id).setStatus(ARCHIVED));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long createSemester(SemesterCreateReqVO request) {
        CalendarScope scope = authorization.calendarScope(ADD);
        if (request.getAcademicYearId() == null) {
            validateDates(request.getStartsAt(), request.getEndsAt());
            java.util.List<AcademicYearDO> matching = years.selectList(Wrappers.lambdaQuery(AcademicYearDO.class)
                    .le(AcademicYearDO::getStartsAt, request.getStartsAt())
                    .ge(AcademicYearDO::getEndsAt, request.getEndsAt()).ne(AcademicYearDO::getStatus, ARCHIVED));
            java.util.List<AcademicYearDO> visible = matching.stream().filter(y -> scope.coversYear(y.getId()))
                    .collect(java.util.stream.Collectors.toList());
            if (visible.size() == 1) {
                request.setAcademicYearId(visible.get(0).getId());
            } else if (!matching.isEmpty()) {
                throw exception(DATE_RANGE);
            } else {
                requireTenant(ADD);
                int entry = request.getStartsAt().getYear() - (request.getStartsAt().getMonthValue() < 8 ? 1 : 0);
                LocalDate start = LocalDate.of(entry, 8, 1);
                LocalDate end = start.plusYears(1).minusDays(1);
                if (request.getEndsAt().isAfter(end)) throw exception(DATE_RANGE);
                AcademicYearDO automatic = new AcademicYearDO().setName(entry + "-" + (entry + 1) + "学年")
                        .setCode("AUTO-AY-" + entry).setStartsAt(start).setEndsAt(end).setStatus(ENABLED);
                try { years.insert(automatic); }
                catch (DuplicateKeyException concurrent) {
                    automatic = years.selectOne(Wrappers.lambdaQuery(AcademicYearDO.class)
                            .eq(AcademicYearDO::getCode, "AUTO-AY-" + entry));
                    if (automatic == null) throw exception(DUPLICATE);
                }
                request.setAcademicYearId(automatic.getId());
            }
        }
        AcademicYearDO year = findYear(scope, request.getAcademicYearId(), true);
        requireWritable(year.getStatus());
        validateSemesterDates(year, request);
        SemesterDO semester = new SemesterDO().setAcademicYearId(year.getId()).setStatus(DISABLED).setCurrentFlag(false)
                .setCode(EducationCode.issue(request.getCode(), "SEM"));
        fillSemester(semester, request);
        save(() -> semesters.insert(semester));
        return semester.getId();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateSemester(Long id, CalendarSaveReqVO request) {
        CalendarScope scope = authorization.calendarScope(EDIT);
        SemesterDO semester = findSemester(scope, id);
        AcademicYearDO year = findYear(scope, semester.getAcademicYearId(), true);
        semester = findSemester(scope, id, true);
        requireWritable(year.getStatus());
        requireWritable(semester.getStatus());
        validateSemesterDates(year, request);
        if (offerings.exists(Wrappers.lambdaQuery(CourseOfferingDO.class)
                .eq(CourseOfferingDO::getSemesterId, id)
                .and(q -> q.lt(CourseOfferingDO::getStartsAt, request.getStartsAt())
                        .or().gt(CourseOfferingDO::getEndsAt, request.getEndsAt())))) throw exception(RUN_ACTIVE);
        fillSemester(semester, request);
        SemesterDO changed = semester;
        save(() -> semesters.updateById(changed));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setEnabled(Long id, boolean enabled) {
        transition(id, ACTIVATE, enabled ? ENABLED : DISABLED);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void archiveSemester(Long id) {
        transition(id, ARCHIVE, ARCHIVED);
    }

    private void transition(Long id, String permission, int status) {
        CalendarScope scope = authorization.calendarScope(permission);
        SemesterDO semester = findSemester(scope, id);
        AcademicYearDO year = findYear(scope, semester.getAcademicYearId(), true);
        semester = findSemester(scope, id, true);
        if (semester.getStatus() == status) {
            return;
        }
        requireWritable(year.getStatus());
        requireWritable(semester.getStatus());
        if (status != ENABLED && offerings.exists(Wrappers.lambdaQuery(CourseOfferingDO.class)
                .eq(CourseOfferingDO::getSemesterId, id).in(CourseOfferingDO::getStatus, 0, 1))) throw exception(RUN_ACTIVE);
        if (Boolean.TRUE.equals(semester.getCurrentFlag())) {
            // 只有租户级权限可改变租户当前学期。
            if (!scope.coversTenant()) {
                throw denied();
            }
        }
        semesters.updateById(new SemesterDO().setId(id).setStatus(status).setCurrentFlag(false));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setCurrent(Long id) {
        CalendarScope scope = requireTenant(ACTIVATE);
        SemesterDO semester = findSemester(scope, id);
        AcademicYearDO year = findYear(scope, semester.getAcademicYearId(), true);
        semester = findSemester(scope, id);
        requireWritable(year.getStatus());
        if (semester.getStatus() != ENABLED) {
            throw exception(INVALID_STATE);
        }
        if (Boolean.TRUE.equals(semester.getCurrentFlag())) {
            return;
        }
        semesters.update(new SemesterDO().setCurrentFlag(false), Wrappers.lambdaUpdate(SemesterDO.class)
                .eq(SemesterDO::getCurrentFlag, true));
        try {
            semesters.updateById(new SemesterDO().setId(id).setCurrentFlag(true));
        } catch (DuplicateKeyException e) {
            throw exception(CURRENT_CONFLICT);
        }
    }

    private CalendarScope requireTenant(String action) {
        CalendarScope scope = authorization.calendarScope(action);
        if (!scope.coversTenant()) {
            throw denied();
        }
        return scope;
    }

    private AcademicYearDO findYear(CalendarScope scope, Long id, boolean lock) {
        if (!scope.coversYear(id)) {
            throw denied();
        }
        LambdaQueryWrapper<AcademicYearDO> query = Wrappers.lambdaQuery(AcademicYearDO.class)
                .eq(AcademicYearDO::getId, id);
        if (lock) {
            query.last("FOR UPDATE");
        }
        AcademicYearDO year = years.selectOne(query);
        if (year == null) {
            throw exception(RECORD_NOT_FOUND);
        }
        return year;
    }

    private SemesterDO findSemester(CalendarScope scope, Long id) {
        return findSemester(scope, id, false);
    }

    private SemesterDO findSemester(CalendarScope scope, Long id, boolean lock) {
        LambdaQueryWrapper<SemesterDO> query = Wrappers.lambdaQuery(SemesterDO.class).eq(SemesterDO::getId, id)
                .last(lock, "FOR UPDATE");
        scope.restrict(query, SemesterDO::getAcademicYearId);
        SemesterDO semester = semesters.selectOne(query);
        if (semester == null) {
            throw exception(RECORD_NOT_FOUND);
        }
        return semester;
    }

    static void validateDates(LocalDate startsAt, LocalDate endsAt) {
        if (!startsAt.isBefore(endsAt)) {
            throw exception(DATE_RANGE);
        }
    }

    static void validateSemesterDates(AcademicYearDO year, CalendarSaveReqVO request) {
        validateDates(request.getStartsAt(), request.getEndsAt());
        if (request.getStartsAt().isBefore(year.getStartsAt()) || request.getEndsAt().isAfter(year.getEndsAt())) {
            throw exception(DATE_RANGE);
        }
    }

    static void requireWritable(int status) {
        if (status == ARCHIVED) {
            throw exception(INVALID_STATE);
        }
    }

    private static boolean hasKeyword(CalendarPageReqVO request) {
        return request.getKeyword() != null && !request.getKeyword().trim().isEmpty();
    }

    private static void fillYear(AcademicYearDO year, CalendarSaveReqVO request) {
        if (request.getCode() != null) year.setCode(request.getCode());
        year.setName(request.getName().trim())
                .setStartsAt(request.getStartsAt()).setEndsAt(request.getEndsAt());
    }

    private static void fillSemester(SemesterDO semester, CalendarSaveReqVO request) {
        if (request.getCode() != null) semester.setCode(request.getCode());
        semester.setName(request.getName().trim())
                .setStartsAt(request.getStartsAt()).setEndsAt(request.getEndsAt());
    }

    private static void save(Runnable operation) {
        try {
            operation.run();
        } catch (DuplicateKeyException e) {
            throw exception(DUPLICATE);
        }
    }
}
