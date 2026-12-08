package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.edu.controller.admin.vo.AnnouncementVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ChapterVO;
import cn.iocoder.yudao.module.edu.service.course.AnnouncementService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Positive;
import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@RestController
@RequestMapping("/edu/announcements")
@RequiredArgsConstructor
@Validated
public class AnnouncementController {
    private final AnnouncementService service;

    @GetMapping
    @PreAuthorize("@ss.hasPermission('" + ANNOUNCEMENT_QUERY + "')")
    public CommonResult<PageResult<AnnouncementVO.Record>> list(@RequestParam @Positive Long courseId, @Valid PageParam page) {
        return success(service.page(courseId, page));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermission('" + ANNOUNCEMENT_EDIT + "')")
    public CommonResult<Long> save(@RequestParam @Positive Long courseId, @RequestParam(required = false) @Positive Long id,
            @RequestBody @Valid AnnouncementVO.Draft form) {
        return success(service.save(courseId, id, form));
    }

    @GetMapping("/classes")
    @PreAuthorize("@ss.hasPermission('" + ANNOUNCEMENT_QUERY + "')")
    public CommonResult<List<ChapterVO.ClassOption>> classes(@RequestParam @Positive Long courseId,
            @RequestParam(defaultValue = "false") boolean stats) {
        return success(service.classes(courseId, stats));
    }

    @PostMapping("/publish")
    @PreAuthorize("@ss.hasPermission('" + ANNOUNCEMENT_PUBLISH + "')")
    public CommonResult<Integer> publish(@RequestParam @Positive Long courseId, @RequestParam @Positive Long id,
            @RequestBody @Valid AnnouncementVO.Publish form) {
        return success(service.publish(courseId, id, form));
    }

    @PutMapping("/withdraw")
    @PreAuthorize("@ss.hasPermission('" + ANNOUNCEMENT_PUBLISH + "')")
    public CommonResult<Boolean> withdraw(@RequestParam @Positive Long courseId, @RequestParam @Positive Long id,
            @RequestBody @Valid ChapterVO.Audience form) {
        service.withdraw(courseId, id, form);
        return success(true);
    }

    @GetMapping("/stats")
    @PreAuthorize("@ss.hasPermission('" + ANNOUNCEMENT_STATS + "')")
    public CommonResult<AnnouncementVO.Stats> stats(@RequestParam @Positive Long courseId, @RequestParam @Positive Long id,
            @RequestParam @Positive Long classId) {
        return success(service.stats(courseId, id, classId));
    }

    @GetMapping("/learn")
    @PreAuthorize("@ss.hasPermission('" + ANNOUNCEMENT_READ + "')")
    public CommonResult<PageResult<AnnouncementVO.StudentNotice>> learnerList(@RequestParam @Positive Long classId, @Valid PageParam page) {
        return success(service.learnerPage(classId, page));
    }

    @PutMapping("/learn/read")
    @PreAuthorize("@ss.hasPermission('" + ANNOUNCEMENT_READ + "')")
    public CommonResult<AnnouncementVO.StudentNotice> read(@RequestParam @Positive Long classId, @RequestParam @Positive Long id) {
        return success(service.read(classId, id));
    }
}
