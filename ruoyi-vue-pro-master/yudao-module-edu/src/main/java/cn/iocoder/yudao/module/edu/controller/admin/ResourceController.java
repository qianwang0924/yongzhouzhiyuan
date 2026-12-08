package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ResourceVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.ResourceEntryDO;
import cn.iocoder.yudao.module.edu.service.resource.ResourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import javax.validation.constraints.Positive;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@RestController
@RequestMapping("/edu/resources")
@RequiredArgsConstructor
@Validated
public class ResourceController {
    private static final String READ = "@ss.hasAnyPermissions('" + RESOURCE_PERSONAL + "','" + RESOURCE_COURSE + "')";
    private static final String WRITE = "@ss.hasAnyPermissions('" + RESOURCE_PERSONAL + "','" + RESOURCE_COURSE_EDIT + "')";
    private final ResourceService service;

    @GetMapping
    @PreAuthorize(READ)
    public CommonResult<ResourceVO.Listing> list(@Valid ResourceVO.Filter filter) {
        return success(service.list(filter));
    }

    @PostMapping("/folders")
    @PreAuthorize(WRITE)
    public CommonResult<ResourceVO.Item> folder(@RequestParam(required = false) @Positive Long courseId,
            @RequestBody @Valid ResourceVO.Folder form) {
        return success(service.createFolder(courseId, form));
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(WRITE)
    public CommonResult<List<ResourceVO.Item>> upload(@RequestParam(required = false) @Positive Long courseId,
            @RequestParam(required = false) @Positive Long parentId, @RequestParam("files") List<MultipartFile> files)
            throws IOException {
        return success(service.upload(courseId, parentId, files));
    }

    @PutMapping("/rename")
    @PreAuthorize(WRITE)
    public CommonResult<ResourceVO.Item> rename(@RequestParam(required = false) @Positive Long courseId,
            @RequestParam @Positive Long id, @RequestBody @Valid ResourceVO.Name form) {
        return success(service.rename(courseId, id, form));
    }

    @PutMapping("/move")
    @PreAuthorize(WRITE)
    public CommonResult<Boolean> move(@RequestParam(required = false) @Positive Long courseId,
            @RequestBody @Valid ResourceVO.Move form) {
        service.move(courseId, form);
        return success(true);
    }

    @DeleteMapping
    @PreAuthorize(WRITE)
    public CommonResult<Boolean> remove(@RequestParam(required = false) @Positive Long courseId,
            @RequestBody @Valid ResourceVO.Selection form) {
        service.remove(courseId, form);
        return success(true);
    }

    @PostMapping("/copy")
    @PreAuthorize(WRITE)
    public CommonResult<List<ResourceVO.Item>> copy(@RequestParam(required = false) @Positive Long courseId,
            @RequestParam(required = false) @Positive Long sourceCourseId, @RequestBody @Valid ResourceVO.Move form) {
        return success(service.copy(courseId, sourceCourseId, form));
    }

    @GetMapping("/content")
    @PreAuthorize(READ)
    public ResponseEntity<byte[]> content(@RequestParam(required = false) @Positive Long courseId,
            @RequestParam @Positive Long id, @RequestParam(defaultValue = "false") boolean preview) {
        ResourceEntryDO row = service.readFile(courseId, id);
        return fileResponse(row, service.bytes(row), preview);
    }

    static ResponseEntity<byte[]> fileResponse(ResourceEntryDO row, byte[] content, boolean preview) {
        boolean inline = preview && !MediaType.APPLICATION_OCTET_STREAM_VALUE.equals(row.getMediaType());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff").header("Content-Security-Policy", "sandbox; default-src 'none'")
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.builder(inline ? "inline" : "attachment")
                        .filename(row.getName(), StandardCharsets.UTF_8).build().toString())
                .contentType(inline ? MediaType.parseMediaType(row.getMediaType()) : MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(content.length).body(content);
    }
}
