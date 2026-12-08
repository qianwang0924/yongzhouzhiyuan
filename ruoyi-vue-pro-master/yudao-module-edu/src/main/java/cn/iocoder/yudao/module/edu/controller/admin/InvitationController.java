package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.edu.controller.admin.vo.InvitationVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.TeachingRunVO;
import cn.iocoder.yudao.module.edu.service.course.InvitationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Positive;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@RestController
@RequestMapping("/edu/invitations")
@Validated
@RequiredArgsConstructor
public class InvitationController {
    private final InvitationService service;

    @GetMapping("/page")
    @PreAuthorize("@ss.hasPermission('" + INVITE_LIST + "')")
    public CommonResult<PageResult<InvitationVO.Record>> page(@RequestParam @Positive Long classId, @Valid PageParam page) {
        return success(service.invitations(classId, page));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermission('" + INVITE_EDIT + "')")
    public CommonResult<InvitationVO.Record> issue(@RequestParam @Positive Long classId,
            @RequestParam(required = false) @Positive Long replaces, @Valid @RequestBody InvitationVO.Create form) {
        return success(service.issue(classId, form, replaces));
    }

    @PutMapping("/disable")
    @PreAuthorize("@ss.hasPermission('" + INVITE_EDIT + "')")
    public CommonResult<Boolean> disable(@RequestParam @Positive Long classId, @RequestParam @Positive Long id) {
        service.disable(classId, id);
        return success(true);
    }

    @GetMapping("/queue")
    @PreAuthorize("@ss.hasPermission('" + INVITE_APPROVE + "')")
    public CommonResult<PageResult<InvitationVO.Application>> queue(@RequestParam @Positive Long classId, @Valid PageParam page) {
        return success(service.queue(classId, page));
    }

    @PutMapping("/decide")
    @PreAuthorize("@ss.hasPermission('" + INVITE_APPROVE + "')")
    public CommonResult<Boolean> decide(@RequestParam @Positive Long classId, @RequestParam @Positive Long id,
            @RequestParam boolean approve) {
        service.decide(classId, id, approve);
        return success(true);
    }

    @PostMapping("/preview")
    @PreAuthorize("@ss.hasPermission('" + INVITE_JOIN + "')")
    @ApiAccessLog(requestEnable = false, sanitizeKeys = "code")
    public CommonResult<InvitationVO.LearningCourse> preview(@Valid @RequestBody InvitationVO.Code form) {
        return success(service.preview(form.getCode()));
    }

    @PostMapping("/join")
    @PreAuthorize("@ss.hasPermission('" + INVITE_JOIN + "')")
    @ApiAccessLog(requestEnable = false, sanitizeKeys = "code")
    public CommonResult<String> join(@Valid @RequestBody InvitationVO.Code form) {
        return success(service.join(form.getCode()));
    }

    @GetMapping("/mine")
    @PreAuthorize("@ss.hasPermission('" + INVITE_JOIN + "')")
    public CommonResult<PageResult<InvitationVO.Application>> applications(@Valid PageParam page,
            @RequestParam(required = false) @Positive Long semesterId) {
        return success(service.myApplications(page, semesterId));
    }

    @GetMapping("/learning")
    @PreAuthorize("@ss.hasPermission('" + WORKSPACE_LEARNING + "')")
    public CommonResult<PageResult<InvitationVO.LearningCourse>> learning(@Valid PageParam page,
            @RequestParam(required = false) Boolean history, @RequestParam(required = false) @Positive Long semesterId) {
        return success(service.myCourses(page, history, semesterId));
    }

    @GetMapping("/learning/semesters")
    @PreAuthorize("@ss.hasPermission('" + WORKSPACE_LEARNING + "')")
    public CommonResult<java.util.List<TeachingRunVO.Semester>> semesters() {
        return success(service.mySemesters());
    }

    @GetMapping("/learning/detail")
    @PreAuthorize("@ss.hasPermission('" + WORKSPACE_LEARNING + "')")
    public CommonResult<InvitationVO.LearningCourse> learningDetail(@RequestParam @Positive Long classId) {
        return success(service.myCourse(classId));
    }
}
