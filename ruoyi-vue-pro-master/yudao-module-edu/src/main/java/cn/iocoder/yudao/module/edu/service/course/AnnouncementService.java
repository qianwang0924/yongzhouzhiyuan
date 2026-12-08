package cn.iocoder.yudao.module.edu.service.course;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.edu.controller.admin.vo.AnnouncementVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ChapterVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.AnnouncementDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.AnnouncementReadDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.AnnouncementTargetDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.TeachingClassMemberDO;
import cn.iocoder.yudao.module.edu.dal.mysql.AnnouncementMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.AnnouncementReadMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.AnnouncementTargetMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.TeachingClassMemberMapper;
import cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils.getLoginUserId;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.INVALID_STATE;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.RECORD_NOT_FOUND;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
public class AnnouncementService {
    private final CourseService courses;
    private final TeachingRunService runs;
    private final EducationAuthorizationService authorization;
    private final AnnouncementMapper announcements;
    private final AnnouncementTargetMapper targets;
    private final AnnouncementReadMapper receipts;
    private final TeachingClassMemberMapper members;

    public PageResult<AnnouncementVO.Record> page(Long courseId, PageParam page) {
        courses.requireCourse(courseId, ANNOUNCEMENT_QUERY, false);
        return BeanUtils.toBean(announcements.selectPage(page, Wrappers.lambdaQuery(AnnouncementDO.class)
                .eq(AnnouncementDO::getCourseId, courseId).orderByDesc(AnnouncementDO::getUpdateTime, AnnouncementDO::getId)),
                AnnouncementVO.Record.class);
    }

    public Long save(Long courseId, Long id, AnnouncementVO.Draft form) {
        requireActive(courseId, ANNOUNCEMENT_EDIT);
        AnnouncementDO row = BeanUtils.toBean(form, AnnouncementDO.class).setTitle(form.getTitle().trim()).setBody(form.getBody().trim());
        if (id == null) announcements.insert(row.setCourseId(courseId).setReleaseNumber(0));
        else {
            announcement(courseId, id);
            announcements.updateById(row.setId(id));
        }
        return row.getId();
    }

    public List<ChapterVO.ClassOption> classes(Long courseId, boolean stats) {
        courses.requireCourse(courseId, ANNOUNCEMENT_QUERY, false);
        return runs.courseClassOptions(courseId, stats ? ANNOUNCEMENT_STATS : ANNOUNCEMENT_PUBLISH, !stats);
    }

    public int publish(Long courseId, Long id, AnnouncementVO.Publish form) {
        requireActive(courseId, ANNOUNCEMENT_PUBLISH);
        AnnouncementDO draft = announcement(courseId, id);
        Set<Long> classIds = new TreeSet<>(form.getClassIds());
        checkClasses(courseId, classIds, true);
        LocalDateTime when = form.getPublishAt() == null ? LocalDateTime.now().withNano(0) : form.getPublishAt();
        int version = draft.getReleaseNumber() + 1;
        for (Long classId : classIds) {
            targets.insert(new AnnouncementTargetDO().setAnnouncementId(id).setClassId(classId).setTitle(draft.getTitle())
                    .setBody(draft.getBody()).setPinned(draft.getPinned()).setPublishAt(when).setVersion(version).setWithdrawn(false));
        }
        announcements.updateById(new AnnouncementDO().setId(id).setReleaseNumber(version));
        return version;
    }

    public void withdraw(Long courseId, Long id, ChapterVO.Audience form) {
        requireActive(courseId, ANNOUNCEMENT_PUBLISH);
        announcement(courseId, id);
        Set<Long> classIds = new TreeSet<>(form.getClassIds());
        checkClasses(courseId, classIds, false);
        targets.update(null, Wrappers.lambdaUpdate(AnnouncementTargetDO.class).eq(AnnouncementTargetDO::getAnnouncementId, id)
                .in(AnnouncementTargetDO::getClassId, classIds).set(AnnouncementTargetDO::getWithdrawn, true));
    }

    public AnnouncementVO.Stats stats(Long courseId, Long id, Long classId) {
        TeachingRunService.ClassContext context = runs.context(classId, ANNOUNCEMENT_STATS, false);
        if (!context.course.getId().equals(courseId)) throw exception(RECORD_NOT_FOUND);
        announcement(courseId, id);
        AnnouncementTargetDO publication = targets.selectOne(Wrappers.lambdaQuery(AnnouncementTargetDO.class)
                .eq(AnnouncementTargetDO::getClassId, classId).eq(AnnouncementTargetDO::getAnnouncementId, id)
                .eq(AnnouncementTargetDO::getWithdrawn, false).orderByDesc(AnnouncementTargetDO::getVersion).last("LIMIT 1"));
        if (publication == null) return null;
        Set<Long> active = members.selectList(Wrappers.lambdaQuery(TeachingClassMemberDO.class)
                .select(TeachingClassMemberDO::getUserId).eq(TeachingClassMemberDO::getTeachingClassId, classId)
                .eq(TeachingClassMemberDO::getStatus, TeachingRunService.ACTIVE)).stream()
                .map(TeachingClassMemberDO::getUserId).collect(Collectors.toSet());
        long readers = active.isEmpty() ? 0L : receipts.selectCount(Wrappers.lambdaQuery(AnnouncementReadDO.class)
                .eq(AnnouncementReadDO::getTargetId, publication.getId()).in(AnnouncementReadDO::getUserId, active));
        return new AnnouncementVO.Stats().setVersion(publication.getVersion()).setAudience(active.size())
                .setReaders(readers).setPublishAt(publication.getPublishAt());
    }

    public PageResult<AnnouncementVO.StudentNotice> learnerPage(Long classId, PageParam page) {
        authorization.requireFunction(ANNOUNCEMENT_READ);
        runs.learnerContext(classId, false);
        PageResult<AnnouncementTargetDO> result = targets.selectPage(page, visible(classId)
                .orderByDesc(AnnouncementTargetDO::getPinned, AnnouncementTargetDO::getPublishAt, AnnouncementTargetDO::getId));
        if (result.getList().isEmpty()) return new PageResult<>(Collections.emptyList(), result.getTotal());
        Set<Long> ids = result.getList().stream().map(AnnouncementTargetDO::getId).collect(Collectors.toSet());
        Set<Long> read = receipts.selectList(ownReceipts().in(AnnouncementReadDO::getTargetId, ids))
                .stream().map(AnnouncementReadDO::getTargetId).collect(Collectors.toSet());
        return new PageResult<>(result.getList().stream().map(row -> new AnnouncementVO.StudentNotice()
                .setId(row.getId()).setTitle(row.getTitle()).setPinned(row.getPinned()).setPublishAt(row.getPublishAt())
                .setRead(read.contains(row.getId()))).collect(Collectors.toList()), result.getTotal());
    }

    public AnnouncementVO.StudentNotice read(Long classId, Long targetId) {
        authorization.requireFunction(ANNOUNCEMENT_READ);
        runs.learnerContext(classId, true);
        AnnouncementTargetDO row = targets.selectOne(visible(classId).eq(AnnouncementTargetDO::getId, targetId));
        if (row == null) throw exception(RECORD_NOT_FOUND);
        Long userId = getLoginUserId();
        if (!receipts.exists(ownReceipts().eq(AnnouncementReadDO::getTargetId, targetId))) {
            try {
                receipts.insert(new AnnouncementReadDO().setTargetId(targetId).setUserId(userId)
                        .setReadAt(LocalDateTime.now().withNano(0)));
            } catch (DuplicateKeyException ignored) {
                // Opening the same announcement twice still counts as one read.
            }
        }
        return BeanUtils.toBean(row, AnnouncementVO.StudentNotice.class).setRead(true);
    }

    private static LambdaQueryWrapper<AnnouncementTargetDO> visible(Long classId) {
        LocalDateTime now = LocalDateTime.now();
        return Wrappers.lambdaQuery(AnnouncementTargetDO.class).eq(AnnouncementTargetDO::getClassId, classId)
                .eq(AnnouncementTargetDO::getWithdrawn, false).le(AnnouncementTargetDO::getPublishAt, now)
                .apply("NOT EXISTS (SELECT 1 FROM edu_announcement_target newer"
                        + " WHERE newer.tenant_id=edu_announcement_target.tenant_id"
                        + " AND newer.class_id=edu_announcement_target.class_id"
                        + " AND newer.announcement_id=edu_announcement_target.announcement_id"
                        + " AND newer.version>edu_announcement_target.version AND newer.deleted=0"
                        + " AND newer.withdrawn=0 AND newer.publish_at<={0})", now);
    }

    private static LambdaQueryWrapper<AnnouncementReadDO> ownReceipts() {
        return Wrappers.lambdaQuery(AnnouncementReadDO.class).eq(AnnouncementReadDO::getUserId, getLoginUserId());
    }

    private void checkClasses(Long courseId, Set<Long> classIds, boolean publishing) {
        for (Long classId : classIds) {
            TeachingRunService.ClassContext context = runs.context(classId, ANNOUNCEMENT_PUBLISH, false);
            if (!context.course.getId().equals(courseId)) throw exception(RECORD_NOT_FOUND);
            if (publishing) runs.requireOpenClass(context);
        }
    }

    private void requireActive(Long courseId, String action) {
        if (courses.requireCourse(courseId, action, true).getStatus() != TeachingRunService.ACTIVE) {
            throw exception(INVALID_STATE);
        }
    }

    private AnnouncementDO announcement(Long courseId, Long id) {
        AnnouncementDO row = announcements.selectOne(Wrappers.lambdaQuery(AnnouncementDO.class)
                .eq(AnnouncementDO::getCourseId, courseId).eq(AnnouncementDO::getId, id));
        if (row == null) throw exception(RECORD_NOT_FOUND);
        return row;
    }
}
