package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.edu.controller.admin.vo.*;
import cn.iocoder.yudao.module.edu.service.academic.CalendarService;
import cn.iocoder.yudao.module.edu.service.permission.CalendarScope;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Positive;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@Tag(name = "管理后台 - 教学日历")
@RestController
@RequestMapping("/edu/calendar")
@Validated
@RequiredArgsConstructor
public class CalendarController {
    private final CalendarService service;

    @GetMapping("/years/page")
    @PreAuthorize("@ss.hasPermission('" + LIST + "')")
    @Operation(summary = "学年分页")
    public CommonResult<PageResult<CalendarRespVO>> pageYears(@Valid CalendarPageReqVO request) {
        return success(BeanUtils.toBean(service.pageYears(request), CalendarRespVO.class));
    }

    @GetMapping("/semesters/page")
    @PreAuthorize("@ss.hasPermission('" + LIST + "')")
    @Operation(summary = "学期分页")
    public CommonResult<PageResult<CalendarRespVO>> pageSemesters(@Valid CalendarPageReqVO request) {
        return success(BeanUtils.toBean(service.pageSemesters(request), CalendarRespVO.class));
    }

    @GetMapping("/years/get")
    @PreAuthorize("@ss.hasPermission('" + QUERY + "')")
    @Operation(summary = "学年详情")
    public CommonResult<CalendarRespVO> getYear(@RequestParam @Positive Long id) {
        return success(BeanUtils.toBean(service.getYear(id), CalendarRespVO.class));
    }

    @GetMapping("/semesters/get")
    @PreAuthorize("@ss.hasPermission('" + QUERY + "')")
    @Operation(summary = "学期详情")
    public CommonResult<CalendarRespVO> getSemester(@RequestParam @Positive Long id) {
        return success(BeanUtils.toBean(service.getSemester(id), CalendarRespVO.class));
    }

    @GetMapping("/capabilities")
    @PreAuthorize("@ss.hasPermission('" + LIST + "')")
    @Operation(summary = "教学日历操作范围")
    public CommonResult<Map<String, CalendarScope>> capabilities() {
        return success(service.capabilities());
    }

    @PostMapping("/years/create")
    @PreAuthorize("@ss.hasPermission('" + ADD + "')")
    @Operation(summary = "新增学年")
    public CommonResult<Long> createYear(@Valid @RequestBody CalendarSaveReqVO request) {
        return success(service.createYear(request));
    }

    @PostMapping("/semesters/create")
    @PreAuthorize("@ss.hasPermission('" + ADD + "')")
    @Operation(summary = "新增学期")
    public CommonResult<Long> createSemester(@Valid @RequestBody SemesterCreateReqVO request) {
        return success(service.createSemester(request));
    }

    @PutMapping("/years/update")
    @PreAuthorize("@ss.hasPermission('" + EDIT + "')")
    @Operation(summary = "更新学年")
    public CommonResult<Boolean> updateYear(@RequestParam @Positive Long id, @Valid @RequestBody CalendarSaveReqVO request) {
        service.updateYear(id, request);
        return success(true);
    }

    @PutMapping("/semesters/update")
    @PreAuthorize("@ss.hasPermission('" + EDIT + "')")
    @Operation(summary = "更新学期")
    public CommonResult<Boolean> updateSemester(@RequestParam @Positive Long id, @Valid @RequestBody CalendarSaveReqVO request) {
        service.updateSemester(id, request);
        return success(true);
    }

    @PutMapping("/years/archive")
    @PreAuthorize("@ss.hasPermission('" + ARCHIVE + "')")
    @Operation(summary = "归档学年")
    public CommonResult<Boolean> archiveYear(@RequestParam @Positive Long id) {
        service.archiveYear(id);
        return success(true);
    }

    @PutMapping("/semesters/archive")
    @PreAuthorize("@ss.hasPermission('" + ARCHIVE + "')")
    @Operation(summary = "归档学期")
    public CommonResult<Boolean> archiveSemester(@RequestParam @Positive Long id) {
        service.archiveSemester(id);
        return success(true);
    }

    @PutMapping("/semesters/enabled")
    @PreAuthorize("@ss.hasPermission('" + ACTIVATE + "')")
    @Operation(summary = "启用或停用学期")
    public CommonResult<Boolean> setEnabled(@RequestParam @Positive Long id, @RequestParam boolean enabled) {
        service.setEnabled(id, enabled);
        return success(true);
    }

    @PutMapping("/semesters/current")
    @PreAuthorize("@ss.hasPermission('" + ACTIVATE + "')")
    @Operation(summary = "设置当前学期")
    public CommonResult<Boolean> setCurrent(@RequestParam @Positive Long id) {
        service.setCurrent(id);
        return success(true);
    }
}
