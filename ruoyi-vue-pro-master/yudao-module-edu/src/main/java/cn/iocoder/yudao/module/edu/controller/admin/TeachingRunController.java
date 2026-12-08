package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.excel.core.util.ExcelUtils;
import cn.iocoder.yudao.module.edu.controller.admin.vo.TeachingRunVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.TeachingClassMemberHistoryDO;
import cn.iocoder.yudao.module.edu.service.course.TeachingRunService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import javax.validation.constraints.*;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.EXPORT_LIMIT;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@RestController
@RequestMapping("/edu/runs")
@Validated
@RequiredArgsConstructor
public class TeachingRunController {
    private final TeachingRunService service;

    @GetMapping("/offerings")
    @PreAuthorize("@ss.hasPermission('" + OFFERING_LIST + "')")
    public CommonResult<List<TeachingRunVO.Offering>> offerings(@RequestParam @Positive Long courseId,
            @RequestParam(required = false) @Positive Long semesterId) {
        return success(service.list(courseId, semesterId));
    }

    @GetMapping("/semesters")
    @PreAuthorize("@ss.hasPermission('" + OFFERING_EDIT + "')")
    public CommonResult<List<TeachingRunVO.Semester>> semesters(@RequestParam @Positive Long courseId) {
        return success(service.semesterOptions(courseId));
    }

    @GetMapping("/staff")
    @PreAuthorize("@ss.hasAnyPermissions('" + OFFERING_EDIT + "','" + CLASS_EDIT + "')")
    public CommonResult<Map<Long, String>> staff(@RequestParam @Positive Long courseId,
            @RequestParam(required = false) @Positive Long offeringId) {
        return success(service.staff(courseId, offeringId));
    }

    @PostMapping("/offerings")
    @PreAuthorize("@ss.hasPermission('" + OFFERING_EDIT + "')")
    public CommonResult<Long> saveOffering(@RequestParam @Positive Long courseId,
            @RequestParam(required = false) @Positive Long id, @Valid @RequestBody TeachingRunVO.OfferingForm form) {
        return success(service.saveOffering(courseId, id, form));
    }

    @PutMapping("/offerings/state")
    @PreAuthorize("@ss.hasPermission('" + OFFERING_STATE + "')")
    public CommonResult<Boolean> offeringState(@RequestParam @Positive Long id, @RequestParam @Min(0) @Max(3) int status) {
        service.changeOffering(id, status);
        return success(true);
    }

    @GetMapping("/classes")
    @PreAuthorize("@ss.hasPermission('" + CLASS_LIST + "')")
    public CommonResult<List<TeachingRunVO.ClassRecord>> classes(@RequestParam @Positive Long offeringId) {
        return success(service.listClasses(offeringId));
    }

    @GetMapping("/classes/mine")
    @PreAuthorize("@ss.hasPermission('" + WORKSPACE_TEACHING + "') and @ss.hasPermission('" + CLASS_LIST + "')")
    public CommonResult<PageResult<TeachingRunVO.MyClass>> myClasses(@Valid PageParam page,
            @RequestParam(required = false) @Positive Long semesterId) {
        return success(service.myClasses(page, semesterId));
    }

    @GetMapping("/classes/mine/semesters")
    @PreAuthorize("@ss.hasPermission('" + WORKSPACE_TEACHING + "') and @ss.hasPermission('" + CLASS_LIST + "')")
    public CommonResult<List<TeachingRunVO.Semester>> mySemesters() {
        return success(service.mySemesters());
    }

    @GetMapping("/offerings/mine")
    @PreAuthorize("@ss.hasPermission('" + WORKSPACE_TEACHING + "') and @ss.hasPermission('" + CLASS_LIST + "')")
    public CommonResult<PageResult<TeachingRunVO.AssignedOffering>> myOfferings(@Valid PageParam page,
            @RequestParam @Positive Long semesterId) {
        return success(service.myOfferings(page, semesterId));
    }

    @PostMapping("/classes")
    @PreAuthorize("@ss.hasPermission('" + CLASS_EDIT + "')")
    public CommonResult<Long> saveClass(@RequestParam @Positive Long offeringId,
            @RequestParam(required = false) @Positive Long id, @Valid @RequestBody TeachingRunVO.ClassForm form) {
        return success(service.saveClass(offeringId, id, form));
    }

    @PutMapping("/classes/state")
    @PreAuthorize("@ss.hasPermission('" + CLASS_EDIT + "')")
    public CommonResult<Boolean> classState(@RequestParam @Positive Long id, @RequestParam @Min(0) @Max(2) int status) {
        service.changeClass(id, status);
        return success(true);
    }

    @GetMapping("/members")
    @PreAuthorize("@ss.hasPermission('" + CLASS_MEMBERS + "')")
    public CommonResult<PageResult<TeachingRunVO.Member>> members(@RequestParam @Positive Long classId,
            @Valid TeachingRunVO.MemberFilter filter) {
        return success(service.roster(classId, filter, CLASS_MEMBERS));
    }

    @GetMapping("/members/history")
    @PreAuthorize("@ss.hasPermission('" + CLASS_MEMBERS + "')")
    public CommonResult<List<TeachingClassMemberHistoryDO>> history(@RequestParam @Positive Long classId) {
        return success(service.history(classId));
    }

    @GetMapping("/members/sources")
    @PreAuthorize("@ss.hasPermission('" + CLASS_ROSTER + "')")
    public CommonResult<Map<Long, String>> sources(@RequestParam @Positive Long classId) {
        return success(service.sourceClasses(classId));
    }

    @GetMapping("/members/candidates")
    @PreAuthorize("@ss.hasPermission('" + CLASS_ROSTER + "')")
    public CommonResult<PageResult<TeachingRunVO.Member>> candidates(@RequestParam @Positive Long classId,
            @Valid TeachingRunVO.MemberFilter filter) {
        return success(service.sourceStudents(classId, filter));
    }

    @PostMapping("/members")
    @PreAuthorize("@ss.hasPermission('" + CLASS_ROSTER + "')")
    public CommonResult<Integer> addMembers(@RequestParam @Positive Long classId,
            @Valid @RequestBody TeachingRunVO.RosterChange form) {
        return success(service.addStudents(classId, form));
    }

    @DeleteMapping("/members")
    @PreAuthorize("@ss.hasPermission('" + CLASS_ROSTER + "')")
    public CommonResult<Integer> removeMembers(@RequestParam @Positive Long classId,
            @RequestParam @Size(max = 1000) List<@Positive Long> ids) {
        return success(service.removeStudents(classId, ids));
    }

    @GetMapping("/adjustments/targets")
    @PreAuthorize("@ss.hasAnyPermissions('" + CLASS_TRANSFER + "', '" + CLASS_MERGE + "')")
    public CommonResult<Map<Long, String>> adjustmentTargets(@RequestParam @Positive Long classId,
            @RequestParam(defaultValue = "false") boolean merge) {
        return success(service.adjustmentTargets(classId, merge));
    }

    @GetMapping("/adjustments/history")
    @PreAuthorize("@ss.hasPermission('" + CLASS_MEMBERS + "')")
    public CommonResult<List<TeachingRunVO.Adjustment>> adjustments(@RequestParam @Positive Long classId) {
        return success(service.adjustmentHistory(classId));
    }

    @PostMapping("/adjustments/transfer")
    @PreAuthorize("@ss.hasPermission('" + CLASS_TRANSFER + "')")
    public CommonResult<TeachingRunVO.Adjustment> transfer(@RequestParam @Positive Long classId,
            @Valid @RequestBody TeachingRunVO.AdjustmentForm form) {
        return success(service.adjust(classId, form, false));
    }

    @PostMapping("/adjustments/merge")
    @PreAuthorize("@ss.hasPermission('" + CLASS_MERGE + "')")
    public CommonResult<TeachingRunVO.Adjustment> merge(@RequestParam @Positive Long classId,
            @Valid @RequestBody TeachingRunVO.AdjustmentForm form) {
        return success(service.adjust(classId, form, true));
    }

    @GetMapping("/members/export")
    @PreAuthorize("@ss.hasPermission('" + CLASS_EXPORT + "')")
    public void export(@RequestParam @Positive Long classId, @Valid TeachingRunVO.MemberFilter filter,
            HttpServletResponse response) throws IOException {
        filter.setPageNo(1).setPageSize(5001);
        PageResult<TeachingRunVO.Member> result = service.roster(classId, filter, CLASS_EXPORT);
        if (result.getTotal() > 5000) throw exception(EXPORT_LIMIT);
        List<List<String>> columns = Arrays.asList("学号", "姓名", "行政班", "加入时间", "加入方式", "状态")
                .stream().map(Collections::singletonList).collect(Collectors.toList());
        List<List<Object>> rows = result.getList().stream()
                .map(row -> Arrays.<Object>asList(row.getStudentCode(), row.getName(), row.getAdminClassName(),
                        row.getJoinedAt().toString(), row.getJoinMethod(), row.getStatus() == 0 ? "在班" : "已移除"))
                .collect(Collectors.toList());
        ExcelUtils.write(response, "教学班学生名单.xlsx", "学生名单", columns, rows);
    }
}
