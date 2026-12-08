package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.edu.controller.admin.vo.CalendarPageReqVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OperationsVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.SemesterDO;
import cn.iocoder.yudao.module.edu.enums.ProfileKind;
import cn.iocoder.yudao.module.edu.service.academic.CalendarService;
import cn.iocoder.yudao.module.edu.service.course.CourseService;
import cn.iocoder.yudao.module.edu.service.course.OperationsService;
import cn.iocoder.yudao.module.edu.service.course.TeachingRunService;
import cn.iocoder.yudao.module.edu.service.organization.OrganizationService;
import cn.iocoder.yudao.module.edu.service.profile.ProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.constraints.Positive;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.OPERATIONS_QUERY;

@RestController
@RequestMapping("/edu/management")
@RequiredArgsConstructor
@Validated
public class ManagementHomeController {
    private final CalendarService calendar;
    private final OrganizationService organizations;
    private final ProfileService profiles;
    private final CourseService courses;
    private final TeachingRunService runs;
    private final OperationsService operations;

    @GetMapping("/operations")
    @PreAuthorize("@ss.hasPermission('" + OPERATIONS_QUERY + "')")
    public CommonResult<OperationsVO.Report> operations(@RequestParam(required = false) @Positive Long collegeId,
            @RequestParam(required = false) @Positive Long majorId, @RequestParam(required = false) @Positive Long semesterId) {
        return success(operations.report(collegeId, majorId, semesterId));
    }

    @GetMapping("/overview")
    @PreAuthorize("isAuthenticated()")
    public CommonResult<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        addWhenAllowed(data, "calendar", () -> {
            CalendarPageReqVO page = new CalendarPageReqVO();
            page.setPageSize(1);
            return calendar.pageSemesters(page).getList().stream()
                    .filter(semester -> Boolean.TRUE.equals(semester.getCurrentFlag()))
                    .findFirst().map(ManagementHomeController::semesterSummary).orElse(null);
        });
        addWhenAllowed(data, "organizations", organizations::stats);
        addWhenAllowed(data, "courses", () -> java.util.Collections.singletonMap("total", courses.count()));
        addWhenAllowed(data, "offerings", runs::overview);
        addWhenAllowed(data, "classCount", runs::classCount);
        addWhenAllowed(data, "operations", operations::overview);
        addWhenAllowed(data, "profiles", () -> {
            Map<String, Long> counts = new LinkedHashMap<>();
            counts.put("TEACHER", profiles.count(ProfileKind.TEACHER));
            counts.put("STUDENT", profiles.count(ProfileKind.STUDENT));
            return counts;
        });
        return success(data);
    }

    private static Map<String, Object> semesterSummary(SemesterDO semester) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("name", semester.getName());
        info.put("startsAt", semester.getStartsAt());
        info.put("endsAt", semester.getEndsAt());
        return info;
    }

    private static void addWhenAllowed(Map<String, Object> data, String key, Supplier<?> supplier) {
        try {
            data.put(key, supplier.get());
        } catch (AccessDeniedException ignored) {
            // 首页各区块按照自己的业务权限显示。
        }
    }
}
