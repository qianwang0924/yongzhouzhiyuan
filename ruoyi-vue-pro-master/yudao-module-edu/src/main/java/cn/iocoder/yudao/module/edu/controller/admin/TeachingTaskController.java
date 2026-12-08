package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.excel.core.util.ExcelUtils;
import cn.iocoder.yudao.module.edu.controller.admin.vo.TeachingTaskVO.*;
import cn.iocoder.yudao.module.edu.service.task.TeachingTaskService;
import cn.iocoder.yudao.module.edu.service.task.TeachingTaskService.Decision;
import cn.iocoder.yudao.module.edu.service.task.TeachingTaskService.OptionKind;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@RestController
@RequestMapping("/edu/teaching-tasks")
@Validated
@RequiredArgsConstructor
public class TeachingTaskController {
    private static final List<String> STATUS = Arrays.asList("草稿", "待审核", "已审核", "已退回");
    private final TeachingTaskService service;

    @GetMapping
    @PreAuthorize("@ss.hasPermission('" + TEACHING_TASK_QUERY + "')")
    public CommonResult<PageResult<Row>> page(@Valid Filter filter) {
        return success(service.page(filter));
    }

    @GetMapping("/options")
    @PreAuthorize("@ss.hasAnyPermissions('" + TEACHING_TASK_QUERY + "','" + TEACHING_TASK_EDIT + "')")
    public CommonResult<List<Option>> options(@RequestParam OptionKind kind,
            @RequestParam(required = false) @Size(max = 120) String keyword,
            @RequestParam(required = false) @Positive Long unitId,
            @RequestParam(defaultValue = "false") boolean edit) {
        return success(service.options(kind, keyword, unitId, edit));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermission('" + TEACHING_TASK_EDIT + "')")
    public CommonResult<Long> save(@RequestParam(required = false) @Positive Long id, @RequestBody @Valid Form form) {
        return success(service.save(id, form));
    }

    @PutMapping("/submit")
    @PreAuthorize("@ss.hasPermission('" + TEACHING_TASK_SUBMIT + "')")
    public CommonResult<Boolean> submit(@RequestParam @Positive Long id, @RequestBody @Valid Step step) {
        service.transition(id, Decision.SUBMIT, step);
        return success(true);
    }

    @PutMapping("/approve")
    @PreAuthorize("@ss.hasPermission('" + TEACHING_TASK_REVIEW + "')")
    public CommonResult<Boolean> approve(@RequestParam @Positive Long id, @RequestBody @Valid Step step) {
        service.transition(id, Decision.APPROVE, step);
        return success(true);
    }

    @PutMapping("/return")
    @PreAuthorize("@ss.hasPermission('" + TEACHING_TASK_REVIEW + "')")
    public CommonResult<Boolean> returnTask(@RequestParam @Positive Long id, @RequestBody @Valid Step step) {
        service.transition(id, Decision.RETURN, step);
        return success(true);
    }

    @GetMapping("/history")
    @PreAuthorize("@ss.hasPermission('" + TEACHING_TASK_QUERY + "')")
    public CommonResult<PageResult<Event>> history(@RequestParam @Positive Long id, @Valid PageParam page) {
        return success(service.history(id, page));
    }

    @GetMapping("/export")
    @PreAuthorize("@ss.hasPermission('" + TEACHING_TASK_EXPORT + "')")
    public void export(@Valid Filter filter, HttpServletResponse response) throws IOException {
        List<List<String>> columns = Arrays.asList("任务编号", "学期", "标准课程", "开课学院", "负责组织", "行政班", "任课教师",
                        "周课时", "计划总课时", "起始周", "结束周", "状态", "原始备注")
                .stream().map(Collections::singletonList).collect(Collectors.toList());
        List<List<Object>> rows = service.export(filter).stream().map(row -> Arrays.<Object>asList(
                row.getCode(), row.getSemesterName(), row.getCourseName(), row.getCollegeName(), row.getUnitName(),
                row.getClassName(), row.getTeachers().stream().map(Option::getLabel).collect(Collectors.joining("、")),
                row.getWeeklyHours(), row.getPlannedHours(), row.getStartWeek(), row.getEndWeek(),
                STATUS.get(row.getStatus()), row.getRemark())).collect(Collectors.toList());
        ExcelUtils.write(response, "学期教学任务.xlsx", "教学任务", columns, rows);
    }
}
