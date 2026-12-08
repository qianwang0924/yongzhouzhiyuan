package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.edu.controller.admin.vo.StandardCourseVO;
import cn.iocoder.yudao.module.edu.service.course.StandardCourseService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Positive;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.STANDARD_COURSE_EDIT;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.STANDARD_COURSE_QUERY;

@RestController
@RequestMapping("/edu/standard-courses")
@Validated
@RequiredArgsConstructor
public class StandardCourseController {
    private final StandardCourseService service;

    @GetMapping
    @PreAuthorize("@ss.hasPermission('" + STANDARD_COURSE_QUERY + "')")
    public CommonResult<PageResult<StandardCourseVO.Record>> page(@Valid StandardCourseVO.Filter filter) {
        return success(service.page(filter));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermission('" + STANDARD_COURSE_EDIT + "')")
    public CommonResult<Long> save(@RequestParam(required = false) @Positive Long id, @RequestBody @Valid StandardCourseVO.Form form) {
        return success(service.save(id, form));
    }

    @PutMapping("/state")
    @PreAuthorize("@ss.hasPermission('" + STANDARD_COURSE_EDIT + "')")
    public CommonResult<Boolean> status(@RequestParam @Positive Long id, @RequestParam @Min(0) @Max(1) int status) {
        service.changeStatus(id, status);
        return success(true);
    }
}
