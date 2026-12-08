package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.edu.controller.admin.vo.CourseVO;
import cn.iocoder.yudao.module.edu.service.course.CourseService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@RestController
@RequestMapping("/edu/courses")
@Validated
@RequiredArgsConstructor
public class CourseController {
    private final CourseService courses;

    @GetMapping("/page")
    @PreAuthorize("@ss.hasPermission('" + COURSE_LIST + "')")
    public CommonResult<PageResult<CourseVO.Record>> page(@Valid CourseVO.Filter filter) {
        return success(courses.page(filter));
    }

    @GetMapping("/filters")
    @PreAuthorize("@ss.hasPermission('" + COURSE_LIST + "')")
    public CommonResult<Map<String, Map<Long, String>>> filters(@RequestParam(required = false) @Positive Long collegeId) {
        return success(courses.filterOptions(collegeId));
    }

    @GetMapping("/get")
    @PreAuthorize("@ss.hasPermission('" + COURSE_QUERY + "')")
    public CommonResult<CourseVO.Record> get(@RequestParam @Positive Long id) {
        return success(courses.get(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermission('" + COURSE_ADD + "')")
    public CommonResult<Long> create(@Valid @RequestBody CourseVO.Form form) {
        return success(courses.create(form));
    }

    @PutMapping
    @PreAuthorize("@ss.hasPermission('" + COURSE_EDIT + "')")
    public CommonResult<Boolean> edit(@RequestParam @Positive Long id, @Valid @RequestBody CourseVO.Form form) {
        courses.edit(id, form);
        return success(true);
    }

    @PostMapping("/copy")
    @PreAuthorize("@ss.hasPermission('" + COURSE_COPY + "')")
    public CommonResult<Long> copy(@RequestParam @Positive Long id, @Valid @RequestBody CourseVO.Copy form) {
        return success(courses.copy(id, form));
    }

    @PutMapping("/state")
    @PreAuthorize("@ss.hasAnyPermissions('" + COURSE_ARCHIVE + "','" + COURSE_EDIT + "')")
    public CommonResult<Boolean> state(@RequestParam @Positive Long id, @RequestParam @Min(0) @Max(2) int status) {
        courses.state(id, status);
        return success(true);
    }

    @GetMapping("/options")
    @PreAuthorize("@ss.hasAnyPermissions('" + COURSE_ADD + "','" + COURSE_EDIT + "')")
    public CommonResult<Map<String, Map<Long, String>>> options(@RequestParam(required = false) @Positive Long id,
            @RequestParam(required = false) @Positive Long collegeId) {
        return success(courses.options(id, collegeId));
    }

    @GetMapping("/accounts")
    @PreAuthorize("@ss.hasAnyPermissions('" + COURSE_ADD + "','" + COURSE_TEAM + "')")
    public CommonResult<Map<Long, String>> accounts(@RequestParam(required = false) @Positive Long id,
            @RequestParam(required = false) @Positive Long collegeId, @RequestParam(required = false) @Size(max = 30) String keyword) {
        return success(courses.accounts(id, collegeId, keyword));
    }

    @GetMapping("/team")
    @PreAuthorize("@ss.hasPermission('" + COURSE_QUERY + "')")
    public CommonResult<List<CourseVO.MemberRecord>> team(@RequestParam @Positive Long id) {
        return success(courses.team(id));
    }

    @PutMapping("/team")
    @PreAuthorize("@ss.hasPermission('" + COURSE_TEAM + "')")
    public CommonResult<Boolean> saveMember(@RequestParam @Positive Long id, @Valid @RequestBody CourseVO.Member form) {
        courses.saveMember(id, form);
        return success(true);
    }

    @DeleteMapping("/team")
    @PreAuthorize("@ss.hasPermission('" + COURSE_TEAM + "')")
    public CommonResult<Boolean> removeMember(@RequestParam @Positive Long id, @RequestParam @Positive Long userId) {
        courses.removeMember(id, userId);
        return success(true);
    }

    @PutMapping("/owner")
    @PreAuthorize("@ss.hasPermission('" + COURSE_TEAM + "')")
    public CommonResult<Boolean> transfer(@RequestParam @Positive Long id, @RequestParam @Positive Long userId) {
        courses.transfer(id, userId);
        return success(true);
    }

    @PutMapping("/favorite")
    @PreAuthorize("@ss.hasPermission('" + COURSE_FAVORITE + "')")
    public CommonResult<Boolean> favorite(@RequestParam @Positive Long id, @RequestParam boolean favorite) {
        courses.favorite(id, favorite);
        return success(true);
    }

    @PostMapping("/cover")
    @PreAuthorize("@ss.hasPermission('" + COURSE_EDIT + "')")
    public CommonResult<String> upload(@RequestParam @Positive Long id, @RequestParam MultipartFile file) throws IOException {
        return success(courses.uploadCover(id, file));
    }
}
