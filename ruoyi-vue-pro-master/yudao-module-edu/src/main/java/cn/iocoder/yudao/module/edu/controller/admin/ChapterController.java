package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ChapterVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.ResourceEntryDO;
import cn.iocoder.yudao.module.edu.service.course.ChapterService;
import cn.iocoder.yudao.module.edu.service.resource.ResourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Positive;
import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@RestController
@RequestMapping("/edu/chapters")
@RequiredArgsConstructor
@Validated
public class ChapterController {
    private static final String QUERY = "@ss.hasPermission('" + CHAPTER_QUERY + "')";
    private static final String EDIT = "@ss.hasPermission('" + CHAPTER_EDIT + "')";
    private static final String PUBLISH = "@ss.hasPermission('" + CHAPTER_PUBLISH + "')";
    private static final String LEARN = "@ss.hasPermission('" + CHAPTER_LEARN + "')";
    private static final String PROGRESS = "@ss.hasPermission('" + CHAPTER_PROGRESS + "')";
    private final ChapterService chapters;
    private final ResourceService resources;

    @GetMapping
    @PreAuthorize(QUERY)
    public CommonResult<List<ChapterVO.Node>> list(@RequestParam @Positive Long courseId) {
        return success(chapters.list(courseId));
    }

    @GetMapping("/detail")
    @PreAuthorize(QUERY)
    public CommonResult<ChapterVO.Detail> detail(@RequestParam @Positive Long courseId, @RequestParam @Positive Long id) {
        return success(chapters.detail(courseId, id));
    }

    @PostMapping
    @PreAuthorize(EDIT)
    public CommonResult<Long> save(@RequestParam @Positive Long courseId, @RequestParam(required = false) @Positive Long id,
            @RequestBody @Valid ChapterVO.Draft form) {
        return success(chapters.save(courseId, id, form));
    }

    @DeleteMapping
    @PreAuthorize(EDIT)
    public CommonResult<Boolean> remove(@RequestParam @Positive Long courseId, @RequestParam @Positive Long id) {
        chapters.remove(courseId, id);
        return success(true);
    }

    @PostMapping("/copy")
    @PreAuthorize(EDIT)
    public CommonResult<Long> copy(@RequestParam @Positive Long courseId, @RequestParam @Positive Long id) {
        return success(chapters.copy(courseId, id));
    }

    @PutMapping("/move")
    @PreAuthorize(EDIT)
    public CommonResult<Boolean> move(@RequestParam @Positive Long courseId, @RequestParam @Positive Long id,
            @RequestBody @Valid ChapterVO.Move form) {
        chapters.move(courseId, id, form);
        return success(true);
    }

    @GetMapping("/classes")
    @PreAuthorize(QUERY)
    public CommonResult<List<ChapterVO.ClassOption>> classes(@RequestParam @Positive Long courseId,
            @RequestParam(defaultValue = "false") boolean progress) {
        return success(chapters.classes(courseId, progress));
    }

    @PostMapping("/publish")
    @PreAuthorize(PUBLISH)
    public CommonResult<Integer> publish(@RequestParam @Positive Long courseId, @RequestParam @Positive Long id,
            @RequestBody @Valid ChapterVO.Publish form) {
        return success(chapters.publish(courseId, id, form));
    }

    @PutMapping("/withdraw")
    @PreAuthorize(PUBLISH)
    public CommonResult<Boolean> withdraw(@RequestParam @Positive Long courseId, @RequestParam @Positive Long id,
            @RequestBody @Valid ChapterVO.Audience form) {
        chapters.withdraw(courseId, id, form);
        return success(true);
    }

    @GetMapping("/progress")
    @PreAuthorize(PROGRESS)
    public CommonResult<PageResult<ChapterVO.Progress>> progress(@RequestParam @Positive Long courseId,
            @RequestParam @Positive Long classId, @Valid PageParam page) {
        return success(chapters.progress(courseId, classId, page));
    }

    @GetMapping("/learn")
    @PreAuthorize(LEARN)
    public CommonResult<List<ChapterVO.Node>> learnList(@RequestParam @Positive Long classId) {
        return success(chapters.learnList(classId));
    }

    @GetMapping("/learn/detail")
    @PreAuthorize(LEARN)
    public CommonResult<ChapterVO.Detail> learn(@RequestParam @Positive Long classId, @RequestParam @Positive Long id) {
        return success(chapters.learn(classId, id));
    }

    @PutMapping("/learn/record")
    @PreAuthorize(LEARN)
    public CommonResult<Boolean> record(@RequestParam @Positive Long classId, @RequestParam @Positive Long id,
            @RequestParam @Positive int version, @RequestParam(defaultValue = "false") boolean complete) {
        return success(chapters.record(classId, id, version, complete));
    }

    @GetMapping("/learn/file")
    @PreAuthorize(LEARN)
    public ResponseEntity<byte[]> file(@RequestParam @Positive Long classId, @RequestParam @Positive Long id,
            @RequestParam @Positive int version, @RequestParam @Positive Long resourceId,
            @RequestParam(defaultValue = "false") boolean preview) {
        ResourceEntryDO resource = chapters.learnFile(classId, id, version, resourceId);
        return ResourceController.fileResponse(resource, resources.bytes(resource), preview);
    }
}
