package cn.iocoder.yudao.module.edu.service.course;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ChapterVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.*;
import cn.iocoder.yudao.module.edu.dal.mysql.*;
import cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService;
import cn.iocoder.yudao.module.edu.service.resource.ResourceService;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils.getLoginUserId;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
public class ChapterService {
    private static final Safelist RICH_TEXT = Safelist.none()
            .addTags("p", "br", "strong", "b", "em", "i", "u", "s", "h2", "h3", "h4", "ul", "ol", "li",
                    "blockquote", "pre", "code", "table", "thead", "tbody", "tr", "th", "td", "hr");
    private final ChapterMapper chapters;
    private final ChapterReleaseMapper releases;
    private final ChapterTargetMapper targets;
    private final LearningRecordMapper records;
    private final CourseService courses;
    private final TeachingRunService runs;
    private final ResourceService resources;
    private final EducationAuthorizationService authorization;
    private final AdminUserService users;

    public List<ChapterVO.Node> list(Long courseId) {
        courses.requireCourse(courseId, CHAPTER_QUERY, false);
        List<ChapterDO> rows = chapters.selectList(inCourse(courseId).orderByAsc(ChapterDO::getSortOrder, ChapterDO::getId));
        if (rows.isEmpty()) return Collections.emptyList();
        Set<Long> published = targets.selectList(Wrappers.lambdaQuery(ChapterTargetDO.class).eq(ChapterTargetDO::getActive, true)
                        .in(ChapterTargetDO::getChapterId, rows.stream().map(ChapterDO::getId).collect(Collectors.toList())))
                .stream().map(ChapterTargetDO::getChapterId).collect(Collectors.toSet());
        return rows.stream().map(row -> BeanUtils.toBean(row, ChapterVO.Node.class).setPublished(published.contains(row.getId())))
                .collect(Collectors.toList());
    }

    public ChapterVO.Detail detail(Long courseId, Long id) {
        courses.requireCourse(courseId, CHAPTER_QUERY, false);
        ChapterDO row = chapter(courseId, id);
        return BeanUtils.toBean(row, ChapterVO.Detail.class).setVersion(row.getReleaseNumber()).setBlocks(blocks(row.getBlocksJson()));
    }

    public Long save(Long courseId, Long id, ChapterVO.Draft draft) {
        requireEditor(courseId);
        Long parentId = draft.getParentId();
        if (id == null) {
            String json = validateBlocks(courseId, draft.getBlocks());
            validateParent(courseId, null, parentId);
            return create(courseId, parentId, draft.getTitle().trim(), json);
        }
        ChapterDO row = chapter(courseId, id);
        if (!Objects.equals(row.getParentId(), parentId)) throw exception(CHAPTER_INPUT);
        chapters.updateById(new ChapterDO().setId(id).setTitle(draft.getTitle().trim())
                .setBlocksJson(validateBlocks(courseId, draft.getBlocks())));
        return id;
    }

    public Long copy(Long courseId, Long id) {
        requireEditor(courseId);
        ChapterDO row = chapter(courseId, id);
        String title = row.getTitle();
        return create(courseId, row.getParentId(), title.substring(0, Math.min(135, title.length())) + "（副本）",
                row.getBlocksJson());
    }

    public void remove(Long courseId, Long id) {
        requireEditor(courseId);
        chapter(courseId, id);
        if (chapters.exists(inCourse(courseId).eq(ChapterDO::getParentId, id))
                || targets.exists(Wrappers.lambdaQuery(ChapterTargetDO.class).eq(ChapterTargetDO::getChapterId, id)
                        .eq(ChapterTargetDO::getActive, true))) throw exception(INVALID_STATE);
        chapters.deleteById(id);
    }

    public void move(Long courseId, Long id, ChapterVO.Move form) {
        requireEditor(courseId);
        ChapterDO source = chapter(courseId, id);
        ChapterDO target = form.getTargetId() == null ? null : chapter(courseId, form.getTargetId());
        if (Objects.equals(id, form.getTargetId()) || (target == null && form.getPlacement() != ChapterVO.Placement.INSIDE)) {
            throw exception(CHAPTER_INPUT);
        }
        Long parent = target == null ? null : form.getPlacement() == ChapterVO.Placement.INSIDE ? target.getId() : target.getParentId();
        validateParent(courseId, id, parent);
        List<ChapterDO> ordered = siblings(courseId, parent);
        ordered.removeIf(row -> row.getId().equals(id));
        int index = ordered.size();
        if (form.getPlacement() != ChapterVO.Placement.INSIDE) {
            index = ordered.indexOf(ordered.stream().filter(row -> row.getId().equals(target.getId())).findFirst()
                    .orElseThrow(() -> exception(CHAPTER_INPUT)));
            if (form.getPlacement() == ChapterVO.Placement.AFTER) index++;
        }
        ordered.add(index, source);
        for (int i = 0; i < ordered.size(); i++) {
            ChapterDO row = ordered.get(i);
            if (row.getSortOrder() != i || !Objects.equals(parent, row.getParentId())) {
                chapters.update(null, Wrappers.lambdaUpdate(ChapterDO.class).eq(ChapterDO::getId, row.getId())
                        .set(ChapterDO::getParentId, parent).set(ChapterDO::getSortOrder, i));
            }
        }
    }

    public List<ChapterVO.ClassOption> classes(Long courseId, boolean progress) {
        courses.requireCourse(courseId, CHAPTER_QUERY, false);
        return runs.courseClassOptions(courseId, progress ? CHAPTER_PROGRESS : CHAPTER_PUBLISH, !progress);
    }

    public int publish(Long courseId, Long id, ChapterVO.Publish form) {
        courses.requireCourse(courseId, CHAPTER_PUBLISH, true);
        ChapterDO row = chapter(courseId, id);
        requireWindow(form);
        Set<Long> selected = checkClasses(courseId, form.getClassIds(), true);
        List<ChapterVO.Block> content = blocks(row.getBlocksJson());
        if (content.isEmpty()) throw exception(CHAPTER_INPUT);
        // Refresh resource references against the actual course library before freezing the revision.
        String snapshot = validateBlocks(courseId, content);
        int version = row.getReleaseNumber() + 1;
        ChapterReleaseDO release = new ChapterReleaseDO().setCourseId(courseId).setChapterId(id).setVersion(version)
                .setTitle(row.getTitle()).setParentId(row.getParentId()).setSortOrder(row.getSortOrder()).setBlocksJson(snapshot);
        releases.insert(release);
        Map<Long, ChapterTargetDO> current = targets.selectList(Wrappers.lambdaQuery(ChapterTargetDO.class)
                        .eq(ChapterTargetDO::getChapterId, id).in(ChapterTargetDO::getClassId, selected)).stream()
                .collect(Collectors.toMap(ChapterTargetDO::getClassId, item -> item));
        for (Long classId : selected) {
            ChapterTargetDO previous = current.get(classId);
            if (previous == null) {
                targets.insert(new ChapterTargetDO().setChapterId(id).setClassId(classId).setReleaseId(release.getId())
                        .setOpensAt(form.getOpensAt()).setClosesAt(form.getClosesAt()).setActive(true));
            } else {
                targets.update(null, Wrappers.lambdaUpdate(ChapterTargetDO.class).eq(ChapterTargetDO::getId, previous.getId())
                        .set(ChapterTargetDO::getReleaseId, release.getId()).set(ChapterTargetDO::getOpensAt, form.getOpensAt())
                        .set(ChapterTargetDO::getClosesAt, form.getClosesAt()).set(ChapterTargetDO::getActive, true));
            }
        }
        chapters.updateById(new ChapterDO().setId(id).setReleaseNumber(version));
        return version;
    }

    public void withdraw(Long courseId, Long id, ChapterVO.Audience form) {
        courses.requireCourse(courseId, CHAPTER_PUBLISH, true);
        chapter(courseId, id);
        Set<Long> selected = checkClasses(courseId, form.getClassIds(), false);
        targets.update(null, Wrappers.lambdaUpdate(ChapterTargetDO.class).eq(ChapterTargetDO::getChapterId, id)
                .in(ChapterTargetDO::getClassId, selected).set(ChapterTargetDO::getActive, false));
    }

    public List<ChapterVO.Node> learnList(Long classId) {
        TeachingRunService.ClassContext context = learner(classId, false);
        List<ChapterTargetDO> visible = targets.selectList(openTargets(classId));
        if (visible.isEmpty()) return Collections.emptyList();
        Set<Long> ids = visible.stream().map(ChapterTargetDO::getReleaseId).collect(Collectors.toSet());
        Map<Long, LearningRecordDO> prior = records.selectList(Wrappers.lambdaQuery(LearningRecordDO.class)
                        .eq(LearningRecordDO::getClassId, classId).eq(LearningRecordDO::getUserId, getLoginUserId())
                        .in(LearningRecordDO::getReleaseId, ids)).stream()
                .collect(Collectors.toMap(LearningRecordDO::getReleaseId, item -> item));
        return releases.selectList(Wrappers.lambdaQuery(ChapterReleaseDO.class).eq(ChapterReleaseDO::getCourseId, context.course.getId())
                        .in(ChapterReleaseDO::getId, ids).orderByAsc(ChapterReleaseDO::getSortOrder, ChapterReleaseDO::getChapterId)).stream()
                .map(row -> {
                    LearningRecordDO record = prior.get(row.getId());
                    return BeanUtils.toBean(row, ChapterVO.Node.class).setId(row.getChapterId()).setPublished(true)
                            .setCompleted(record != null && record.getCompletedAt() != null)
                            .setLastOpenedAt(record == null ? null : record.getLastOpenedAt());
                }).collect(Collectors.toList());
    }

    public ChapterVO.Detail learn(Long classId, Long id) {
        TeachingRunService.ClassContext context = learner(classId, false);
        ChapterReleaseDO release = visibleRelease(context, id);
        LearningRecordDO record = ownRecord(classId, release.getId());
        ChapterVO.Detail detail = BeanUtils.toBean(release, ChapterVO.Detail.class);
        detail.setId(release.getChapterId()).setPublished(true).setCompleted(record != null && record.getCompletedAt() != null)
                .setLastOpenedAt(record == null ? null : record.getLastOpenedAt());
        return detail.setBlocks(blocks(release.getBlocksJson()));
    }

    public boolean record(Long classId, Long id, int version, boolean complete) {
        TeachingRunService.ClassContext context = learner(classId, true);
        ChapterReleaseDO release = visibleRelease(context, id);
        if (release.getVersion() != version) throw exception(CHAPTER_VERSION);
        if (context.offering.getStatus() != TeachingRunService.ACTIVE || context.row.getStatus() != TeachingRunService.ACTIVE) {
            if (complete) throw exception(INVALID_STATE);
            return false;
        }
        LocalDateTime now = LocalDateTime.now().withNano(0);
        LearningRecordDO record = ownRecord(classId, release.getId());
        if (record == null) {
            record = new LearningRecordDO().setChapterId(id).setReleaseId(release.getId()).setClassId(classId)
                    .setUserId(getLoginUserId()).setLastOpenedAt(now).setCompletedAt(complete ? now : null);
            records.insert(record);
        } else {
            if (complete && record.getCompletedAt() == null) record.setCompletedAt(now);
            records.updateById(record.setLastOpenedAt(now));
        }
        return record.getCompletedAt() != null;
    }

    public ResourceEntryDO learnFile(Long classId, Long id, int version, Long resourceId) {
        TeachingRunService.ClassContext context = learner(classId, false);
        ChapterReleaseDO release = visibleRelease(context, id);
        if (release.getVersion() != version) throw exception(CHAPTER_VERSION);
        boolean explicitlyReferenced = blocks(release.getBlocksJson()).stream().anyMatch(block ->
                block.getKind() == ChapterVO.BlockKind.FILE && resourceId.equals(block.getResourceId()));
        if (!explicitlyReferenced) throw exception(RECORD_NOT_FOUND);
        return resources.publishedFile(context.course.getId(), resourceId);
    }

    public PageResult<ChapterVO.Progress> progress(Long courseId, Long classId, PageParam page) {
        TeachingRunService.ClassContext context = runs.context(classId, CHAPTER_PROGRESS, false);
        if (!context.course.getId().equals(courseId)) throw exception(RECORD_NOT_FOUND);
        PageResult<LearningRecordDO> result = records.selectPage(page, Wrappers.lambdaQuery(LearningRecordDO.class)
                .eq(LearningRecordDO::getClassId, classId).orderByDesc(LearningRecordDO::getLastOpenedAt, LearningRecordDO::getId));
        if (result.getList().isEmpty()) return new PageResult<>(Collections.emptyList(), result.getTotal());
        Map<Long, ChapterReleaseDO> versions = releases.selectByIds(result.getList().stream().map(LearningRecordDO::getReleaseId)
                        .collect(Collectors.toSet())).stream().collect(Collectors.toMap(ChapterReleaseDO::getId, row -> row));
        Map<Long, AdminUserDO> names = users.getUserMap(result.getList().stream().map(LearningRecordDO::getUserId).collect(Collectors.toSet()));
        return new PageResult<>(result.getList().stream().map(row -> {
            ChapterReleaseDO snapshot = versions.get(row.getReleaseId());
            AdminUserDO user = names.get(row.getUserId());
            return BeanUtils.toBean(row, ChapterVO.Progress.class).setChapter(snapshot.getTitle()).setVersion(snapshot.getVersion())
                    .setName(user == null ? "历史账号" : user.getNickname());
        }).collect(Collectors.toList()), result.getTotal());
    }

    private Set<Long> checkClasses(Long courseId, List<Long> ids, boolean publishing) {
        Set<Long> unique = new TreeSet<>(ids);
        for (Long id : unique) {
            TeachingRunService.ClassContext context = runs.context(id, CHAPTER_PUBLISH, false);
            if (!context.course.getId().equals(courseId)) throw exception(RECORD_NOT_FOUND);
            if (publishing) runs.requireOpenClass(context);
        }
        return unique;
    }

    private static void requireWindow(ChapterVO.Publish form) {
        if (form.getOpensAt() != null && form.getClosesAt() != null && !form.getOpensAt().isBefore(form.getClosesAt())) {
            throw exception(CHAPTER_INPUT);
        }
    }

    private TeachingRunService.ClassContext learner(Long classId, boolean lock) {
        authorization.requireFunction(CHAPTER_LEARN);
        return runs.learnerContext(classId, lock);
    }

    private ChapterReleaseDO visibleRelease(TeachingRunService.ClassContext context, Long id) {
        ChapterTargetDO target = targets.selectOne(openTargets(context.row.getId()).eq(ChapterTargetDO::getChapterId, id));
        if (target == null) throw exception(RECORD_NOT_FOUND);
        ChapterReleaseDO release = releases.selectOne(Wrappers.lambdaQuery(ChapterReleaseDO.class)
                .eq(ChapterReleaseDO::getId, target.getReleaseId()).eq(ChapterReleaseDO::getCourseId, context.course.getId()));
        if (release == null) throw exception(RECORD_NOT_FOUND);
        return release;
    }

    private static LambdaQueryWrapper<ChapterTargetDO> openTargets(Long classId) {
        LocalDateTime now = LocalDateTime.now();
        return Wrappers.lambdaQuery(ChapterTargetDO.class).eq(ChapterTargetDO::getClassId, classId).eq(ChapterTargetDO::getActive, true)
                .and(q -> q.isNull(ChapterTargetDO::getOpensAt).or().le(ChapterTargetDO::getOpensAt, now))
                .and(q -> q.isNull(ChapterTargetDO::getClosesAt).or().gt(ChapterTargetDO::getClosesAt, now));
    }

    private LearningRecordDO ownRecord(Long classId, Long releaseId) {
        return records.selectOne(Wrappers.lambdaQuery(LearningRecordDO.class)
                .eq(LearningRecordDO::getClassId, classId).eq(LearningRecordDO::getReleaseId, releaseId)
                .eq(LearningRecordDO::getUserId, getLoginUserId()));
    }

    private Long create(Long courseId, Long parentId, String title, String json) {
        List<ChapterDO> siblings = siblings(courseId, parentId);
        int order = siblings.isEmpty() ? 0 : siblings.get(siblings.size() - 1).getSortOrder() + 1;
        ChapterDO row = new ChapterDO().setCourseId(courseId).setParentId(parentId).setTitle(title)
                .setSortOrder(order).setBlocksJson(json).setReleaseNumber(0);
        chapters.insert(row);
        return row.getId();
    }

    private List<ChapterDO> siblings(Long courseId, Long parentId) {
        LambdaQueryWrapper<ChapterDO> query = inCourse(courseId);
        if (parentId == null) query.isNull(ChapterDO::getParentId);
        else query.eq(ChapterDO::getParentId, parentId);
        return chapters.selectList(query.orderByAsc(ChapterDO::getSortOrder, ChapterDO::getId));
    }

    private void validateParent(Long courseId, Long id, Long parentId) {
        Set<Long> seen = new HashSet<>();
        if (id != null) seen.add(id);
        while (parentId != null) {
            if (!seen.add(parentId)) throw exception(CHAPTER_INPUT);
            parentId = chapter(courseId, parentId).getParentId();
        }
    }

    private void requireEditor(Long courseId) {
        if (courses.requireCourse(courseId, CHAPTER_EDIT, true).getStatus() != TeachingRunService.ACTIVE) throw exception(INVALID_STATE);
    }

    private ChapterDO chapter(Long courseId, Long id) {
        ChapterDO row = chapters.selectOne(inCourse(courseId).eq(ChapterDO::getId, id));
        if (row == null) throw exception(RECORD_NOT_FOUND);
        return row;
    }

    private static LambdaQueryWrapper<ChapterDO> inCourse(Long courseId) {
        return Wrappers.lambdaQuery(ChapterDO.class).eq(ChapterDO::getCourseId, courseId);
    }

    private String validateBlocks(Long courseId, List<ChapterVO.Block> content) {
        for (ChapterVO.Block block : content) {
            block.setResourceName(null).setMediaType(null);
            if (block.getKind() != ChapterVO.BlockKind.FILE) block.setResourceId(null);
            switch (block.getKind()) {
                case RICH_TEXT:
                    block.setContent(Jsoup.clean(text(block), RICH_TEXT));
                    if (Jsoup.parse(block.getContent()).text().trim().isEmpty()) throw exception(CHAPTER_INPUT);
                    break;
                case CODE:
                    text(block);
                    break;
                case LINK:
                    URI link;
                    try { link = URI.create(text(block).trim()); }
                    catch (IllegalArgumentException e) { throw exception(CHAPTER_INPUT); }
                    if (!("https".equalsIgnoreCase(link.getScheme()) || "http".equalsIgnoreCase(link.getScheme()))
                            || link.getHost() == null || link.getUserInfo() != null) throw exception(CHAPTER_INPUT);
                    block.setContent(link.toASCIIString());
                    break;
                case FILE:
                    if (block.getResourceId() == null) throw exception(CHAPTER_INPUT);
                    ResourceEntryDO file = resources.readFile(courseId, block.getResourceId());
                    block.setContent(null).setResourceName(file.getName()).setMediaType(file.getMediaType());
                    break;
                default:
                    throw exception(CHAPTER_INPUT);
            }
        }
        return JsonUtils.toJsonString(content);
    }

    private static String text(ChapterVO.Block block) {
        if (block.getContent() == null || block.getContent().trim().isEmpty()) throw exception(CHAPTER_INPUT);
        return block.getContent();
    }

    private static List<ChapterVO.Block> blocks(String json) {
        return JsonUtils.parseArray(json, ChapterVO.Block.class);
    }
}
