package cn.iocoder.yudao.module.edu.service.resource;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ResourceVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.ResourceEntryDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.ResourceLibraryDO;
import cn.iocoder.yudao.module.edu.dal.mysql.ResourceEntryMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.ResourceLibraryMapper;
import cn.iocoder.yudao.module.edu.service.course.CourseService;
import cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService;
import cn.iocoder.yudao.module.infra.dal.dataobject.file.FileContentDO;
import cn.iocoder.yudao.module.infra.dal.mysql.file.FileContentMapper;
import cn.iocoder.yudao.module.infra.framework.file.core.utils.FileTypeUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils.getLoginUserId;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
public class ResourceService {
    // This storage namespace is never registered as a publicly addressable file configuration.
    private static final long PRIVATE_CONFIG = -1L;
    private static final long MB = 1024 * 1024;
    private static final Set<String> EXTENSIONS = new HashSet<>(Arrays.asList(
            "pdf", "doc", "docx", "ppt", "pptx", "xls", "xlsx", "odt", "odp",
            "png", "jpg", "jpeg", "gif", "webp", "bmp", "mp4", "webm", "mov", "mp3", "wav", "ogg", "m4a",
            "txt", "md", "csv", "json", "xml", "yaml", "yml", "py", "java", "js", "ts", "html", "css",
            "c", "cpp", "h", "sql", "ipynb", "zip", "rar", "7z", "gz", "tar"));
    private static final Set<String> INLINE_TYPES = new HashSet<>(Arrays.asList(
            "application/pdf", "image/png", "image/jpeg", "image/gif", "image/webp", "image/bmp",
            "video/mp4", "video/webm", "audio/mpeg", "audio/wav", "audio/x-wav", "audio/ogg", "audio/mp4"));

    private final ResourceLibraryMapper libraries;
    private final ResourceEntryMapper entries;
    private final FileContentMapper contents;
    private final EducationAuthorizationService authorization;
    private final CourseService courses;

    public ResourceVO.Listing list(ResourceVO.Filter filter) {
        ResourceLibraryDO library = library(filter.getCourseId(), false);
        boolean editable = canEdit(filter.getCourseId());
        if (library == null) {
            requireFolder(library, filter.getFolderId());
            return new ResourceVO.Listing().setEditable(editable).setFolders(Collections.emptyList()).setEntries(PageResult.empty());
        }
        requireFolder(library, filter.getFolderId());
        String keyword = filter.getKeyword();
        LambdaQueryWrapper<ResourceEntryDO> query = inLibrary(library);
        if (keyword != null && !keyword.trim().isEmpty()) query.like(ResourceEntryDO::getName, keyword.trim());
        else if (filter.getFolderId() == null) query.isNull(ResourceEntryDO::getParentId);
        else query.eq(ResourceEntryDO::getParentId, filter.getFolderId());
        PageResult<ResourceEntryDO> rows = entries.selectPage(filter, query.orderByDesc(ResourceEntryDO::getFolder)
                .orderByAsc(ResourceEntryDO::getName, ResourceEntryDO::getId));
        List<ResourceVO.Item> folders = entries.selectList(inLibrary(library).eq(ResourceEntryDO::getFolder, true)
                .orderByAsc(ResourceEntryDO::getName)).stream().map(ResourceService::item).collect(Collectors.toList());
        return new ResourceVO.Listing().setEditable(editable).setFolders(folders)
                .setEntries(new PageResult<>(rows.getList().stream().map(ResourceService::item).collect(Collectors.toList()), rows.getTotal()));
    }

    public ResourceVO.Item createFolder(Long courseId, ResourceVO.Folder form) {
        ResourceLibraryDO library = library(courseId, true);
        requireFolder(library, form.getParentId());
        ResourceEntryDO row = new ResourceEntryDO().setLibraryId(library.getId()).setParentId(form.getParentId())
                .setFolder(true).setName(cleanName(form.getName()));
        persist(() -> entries.insert(row));
        return item(row);
    }

    public List<ResourceVO.Item> upload(Long courseId, Long parentId, List<MultipartFile> files) throws IOException {
        ResourceLibraryDO library = library(courseId, true);
        requireFolder(library, parentId);
        if (files.isEmpty() || files.size() > 12 || files.stream().mapToLong(MultipartFile::getSize).sum() > 28 * MB) {
            throw exception(RESOURCE_INPUT);
        }
        List<ResourceVO.Item> saved = new ArrayList<>();
        for (MultipartFile file : files) {
            String name = cleanName(file.getOriginalFilename());
            int dot = name.lastIndexOf('.');
            if (file.isEmpty() || file.getSize() > 12 * MB || dot < 1
                    || !EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT))) throw exception(RESOURCE_INPUT);
            byte[] bytes = file.getBytes();
            String key = TenantContextHolder.getRequiredTenantId() + "/" + UUID.randomUUID();
            String mime = FileTypeUtils.getMineType(bytes);
            String previewType = INLINE_TYPES.contains(mime) ? mime : mime != null && mime.startsWith("text/")
                    ? "text/plain" : "application/octet-stream";
            ResourceEntryDO row = new ResourceEntryDO().setLibraryId(library.getId()).setParentId(parentId)
                    .setFolder(false).setName(name).setStorageKey(key).setMediaType(previewType).setSizeBytes(file.getSize());
            persist(() -> entries.insert(row));
            contents.insert(new FileContentDO().setConfigId(PRIVATE_CONFIG).setPath(key).setContent(bytes));
            saved.add(item(row));
        }
        return saved;
    }

    public ResourceEntryDO readFile(Long courseId, Long id) {
        ResourceEntryDO row = entry(library(courseId, false), id);
        if (Boolean.TRUE.equals(row.getFolder())) throw exception(RECORD_NOT_FOUND);
        return row;
    }

    // Callers must first verify the resource ID against the learner's published revision.
    public ResourceEntryDO publishedFile(Long courseId, Long id) {
        ResourceEntryDO row = entries.selectPublishedFile(courseId, id);
        if (row == null) throw exception(RECORD_NOT_FOUND);
        return row;
    }

    public byte[] bytes(ResourceEntryDO row) {
        List<FileContentDO> matches = contents.selectListByConfigIdAndPath(PRIVATE_CONFIG, row.getStorageKey());
        if (matches.size() != 1) throw exception(RECORD_NOT_FOUND);
        return matches.get(0).getContent();
    }

    public ResourceVO.Item rename(Long courseId, Long id, ResourceVO.Name form) {
        ResourceEntryDO row = entry(library(courseId, true), id);
        row.setName(cleanName(form.getName()));
        persist(() -> entries.updateById(row));
        return item(row);
    }

    public void move(Long courseId, ResourceVO.Move form) {
        ResourceLibraryDO library = library(courseId, true);
        selected(library, form.getIds());
        Set<Long> seen = new HashSet<>(form.getIds());
        Long parent = form.getParentId();
        while (parent != null) {
            if (!seen.add(parent)) throw exception(RESOURCE_FOLDER);
            parent = requireFolder(library, parent).getParentId();
        }
        persist(() -> entries.update(null, Wrappers.lambdaUpdate(ResourceEntryDO.class)
                .eq(ResourceEntryDO::getLibraryId, library.getId()).in(ResourceEntryDO::getId, form.getIds())
                .set(ResourceEntryDO::getParentId, form.getParentId())));
    }

    public void remove(Long courseId, ResourceVO.Selection form) {
        ResourceLibraryDO library = library(courseId, true);
        List<ResourceEntryDO> selected = selected(library, form.getIds());
        List<Long> folders = selected.stream().filter(row -> Boolean.TRUE.equals(row.getFolder()))
                .map(ResourceEntryDO::getId).collect(Collectors.toList());
        if (!folders.isEmpty() && entries.exists(inLibrary(library).in(ResourceEntryDO::getParentId, folders)
                .notIn(ResourceEntryDO::getId, form.getIds()))) throw exception(RESOURCE_FOLDER);
        entries.delete(inLibrary(library).in(ResourceEntryDO::getId, form.getIds()));
    }

    public List<ResourceVO.Item> copy(Long courseId, Long sourceCourseId, ResourceVO.Move form) {
        ResourceLibraryDO source = library(sourceCourseId, false);
        List<ResourceEntryDO> originals = selected(source, form.getIds());
        if (originals.stream().anyMatch(row -> Boolean.TRUE.equals(row.getFolder()))) throw exception(RESOURCE_FOLDER);
        ResourceLibraryDO destination = library(courseId, true);
        requireFolder(destination, form.getParentId());
        return originals.stream().map(row -> {
            ResourceEntryDO copy = new ResourceEntryDO().setLibraryId(destination.getId()).setParentId(form.getParentId())
                    .setFolder(false).setName(row.getName()).setStorageKey(row.getStorageKey())
                    .setMediaType(row.getMediaType()).setSizeBytes(row.getSizeBytes());
            persist(() -> entries.insert(copy));
            return item(copy);
        }).collect(Collectors.toList());
    }

    private ResourceLibraryDO library(Long courseId, boolean edit) {
        requireAccess(courseId, edit, edit);
        String kind = courseId == null ? "PERSONAL" : "COURSE";
        Long scope = courseId == null ? getLoginUserId() : courseId;
        LambdaQueryWrapper<ResourceLibraryDO> query = Wrappers.lambdaQuery(ResourceLibraryDO.class)
                .eq(ResourceLibraryDO::getKind, kind).eq(ResourceLibraryDO::getScopeId, scope).last(edit, "FOR UPDATE");
        if (!edit) return libraries.selectOne(query);
        ResourceLibraryDO existing = libraries.selectOne(query);
        if (existing != null) return existing;
        ResourceLibraryDO created = new ResourceLibraryDO().setKind(kind).setScopeId(scope);
        try {
            libraries.insert(created);
            return created;
        } catch (DuplicateKeyException ignored) {
            return libraries.selectOne(query);
        }
    }

    private void requireAccess(Long courseId, boolean edit, boolean lock) {
        if (courseId == null) authorization.requireFunction(RESOURCE_PERSONAL);
        else if (courses.requireCourse(courseId, edit ? RESOURCE_COURSE_EDIT : RESOURCE_COURSE, lock).getStatus() == 2
                && edit) throw exception(INVALID_STATE);
    }

    private boolean canEdit(Long courseId) {
        if (courseId == null) return true;
        try {
            requireAccess(courseId, true, false);
            return true;
        } catch (AccessDeniedException | ServiceException ignored) {
            return false;
        }
    }

    private ResourceEntryDO requireFolder(ResourceLibraryDO library, Long id) {
        if (id == null) return null;
        ResourceEntryDO folder = entry(library, id);
        if (!Boolean.TRUE.equals(folder.getFolder())) throw exception(RESOURCE_FOLDER);
        return folder;
    }

    private ResourceEntryDO entry(ResourceLibraryDO library, Long id) {
        if (library == null) throw exception(RECORD_NOT_FOUND);
        ResourceEntryDO result = entries.selectOne(inLibrary(library).eq(ResourceEntryDO::getId, id));
        if (result == null) throw exception(RECORD_NOT_FOUND);
        return result;
    }

    private List<ResourceEntryDO> selected(ResourceLibraryDO library, List<Long> ids) {
        if (library == null) throw exception(RECORD_NOT_FOUND);
        List<ResourceEntryDO> rows = entries.selectList(inLibrary(library).in(ResourceEntryDO::getId, ids));
        if (rows.size() != new HashSet<>(ids).size()) throw exception(RECORD_NOT_FOUND);
        return rows;
    }

    private static LambdaQueryWrapper<ResourceEntryDO> inLibrary(ResourceLibraryDO library) {
        return Wrappers.lambdaQuery(ResourceEntryDO.class).eq(ResourceEntryDO::getLibraryId, library.getId());
    }

    private static String cleanName(String name) {
        if (name == null) throw exception(RESOURCE_INPUT);
        String result = name.trim();
        if (result.isEmpty() || result.length() > 180 || result.equals(".") || result.equals("..")
                || result.chars().anyMatch(c -> Character.isISOControl(c) || c == '/' || c == '\\')) throw exception(RESOURCE_INPUT);
        return result;
    }

    private static ResourceVO.Item item(ResourceEntryDO row) {
        return BeanUtils.toBean(row, ResourceVO.Item.class);
    }

    private static void persist(Supplier<Integer> operation) {
        try { operation.get(); }
        catch (DuplicateKeyException ignored) { throw exception(DUPLICATE); }
    }
}
