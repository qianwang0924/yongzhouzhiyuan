package cn.iocoder.yudao.module.edu.service.course;

import cn.iocoder.yudao.module.edu.service.EducationCode;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.edu.controller.admin.vo.CourseVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.CourseDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.CourseFavoriteDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.CourseMemberDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.MajorDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.OrgUnitDO;
import cn.iocoder.yudao.module.edu.dal.mysql.CourseFavoriteMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.CourseMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.CourseMemberMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.MajorMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.OrgUnitMapper;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationAuthorizationService;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationScope;
import cn.iocoder.yudao.module.infra.api.file.FileApi;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserPageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.service.dept.DeptService;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils.getLoginUserId;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;
import static cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService.denied;

@Service
@RequiredArgsConstructor
public class CourseService {
    private static final int ACTIVE = 0;
    private static final int ARCHIVED = 2;
    private static final List<String> ROW_ACTIONS = Arrays.asList(COURSE_QUERY, COURSE_EDIT, COURSE_COPY,
            COURSE_ARCHIVE, COURSE_TEAM, COURSE_FAVORITE, OFFERING_LIST, RESOURCE_COURSE, RESOURCE_COURSE_EDIT,
            CHAPTER_QUERY, CHAPTER_EDIT, CHAPTER_PUBLISH, CHAPTER_PROGRESS,
            ANNOUNCEMENT_QUERY, ANNOUNCEMENT_EDIT, ANNOUNCEMENT_PUBLISH, ANNOUNCEMENT_STATS);
    private static final List<String> ARCHIVED_ACTIONS = Arrays.asList(COURSE_QUERY, COURSE_COPY, COURSE_FAVORITE,
            OFFERING_LIST, RESOURCE_COURSE, CHAPTER_QUERY, CHAPTER_PROGRESS, ANNOUNCEMENT_QUERY, ANNOUNCEMENT_STATS);

    private final CourseMapper courses;
    private final CourseMemberMapper members;
    private final CourseFavoriteMapper favorites;
    private final cn.iocoder.yudao.module.edu.dal.mysql.CourseOfferingMapper offerings;
    private final OrgUnitMapper units;
    private final MajorMapper majors;
    private final AdminUserService users;
    private final DeptService departments;
    private final OrganizationAuthorizationService authorization;
    private final FileApi files;

    public PageResult<CourseVO.Record> page(CourseVO.Filter filter) {
        Long actor = getLoginUserId();
        Map<Long, String> membership = memberships(actor);
        Set<Long> saved = favorites(actor);
        LambdaQueryWrapper<CourseDO> where = visible(authorization.scope(COURSE_LIST), membership.keySet(), actor)
                .eq(filter.getCollegeId() != null, CourseDO::getCollegeId, filter.getCollegeId())
                .eq(filter.getMajorId() != null, CourseDO::getMajorId, filter.getMajorId())
                .eq(filter.getStatus() != null, CourseDO::getStatus, filter.getStatus())
                .eq(hasText(filter.getCategory()), CourseDO::getCategory, filter.getCategory());
        if (hasText(filter.getKeyword())) {
            where.and(query -> query.like(CourseDO::getName, filter.getKeyword().trim())
                    .or().like(CourseDO::getCode, filter.getKeyword().trim()));
        }
        switch (filter.getView() == null ? CourseVO.View.ALL : filter.getView()) {
            case OWNER: where.eq(CourseDO::getOwnerId, actor); break;
            case TEAM: filterIds(where, membership.keySet()); break;
            case MINE: where.and(query -> {
                query.eq(CourseDO::getOwnerId, actor);
                if (!membership.isEmpty()) query.or().in(CourseDO::getId, membership.keySet());
            }); break;
            case FAVORITE: filterIds(where, saved); break;
            default: break;
        }
        PageResult<CourseDO> page = courses.selectPage(filter, where.orderByDesc(CourseDO::getUpdateTime, CourseDO::getId));
        return new PageResult<>(records(page.getList(), membership, saved, actor), page.getTotal());
    }

    public long count() {
        Long actor = getLoginUserId();
        return courses.selectCount(visible(authorization.scope(COURSE_LIST), memberships(actor).keySet(), actor));
    }

    public Map<String, Map<Long, String>> filterOptions(Long collegeId) {
        Long actor = getLoginUserId();
        List<CourseDO> source = courses.selectList(visible(authorization.scope(COURSE_LIST), memberships(actor).keySet(), actor)
                .select(CourseDO::getCollegeId, CourseDO::getMajorId).groupBy(CourseDO::getCollegeId, CourseDO::getMajorId));
        Map<String, Map<Long, String>> result = new LinkedHashMap<>();
        result.put("colleges", nameOptions(mapById(ids(source, CourseDO::getCollegeId), units::selectByIds, OrgUnitDO::getId),
                OrgUnitDO::getName));
        List<CourseDO> forCollege = source.stream().filter(row -> collegeId == null || collegeId.equals(row.getCollegeId()))
                .collect(Collectors.toList());
        result.put("majors", nameOptions(mapById(ids(forCollege, CourseDO::getMajorId), majors::selectByIds, MajorDO::getId),
                MajorDO::getName));
        return result;
    }

    public List<Long> offeringCourseIds() {
        Long actor = getLoginUserId();
        return courses.selectList(visible(authorization.scope(OFFERING_LIST), memberships(actor).keySet(), actor)
                .select(CourseDO::getId)).stream().map(CourseDO::getId).collect(Collectors.toList());
    }

    public List<Long> classManagerCourseIds(OrganizationScope scope) {
        return courses.selectList(visible(scope, Collections.emptyList(), getLoginUserId())
                .select(CourseDO::getId)).stream().map(CourseDO::getId).collect(Collectors.toList());
    }

    public CourseVO.Record get(Long id) {
        CourseDO row = requireCourse(id, COURSE_QUERY, false);
        Long actor = getLoginUserId();
        return records(Collections.singletonList(row), memberships(actor), favorites(actor), actor).get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CourseVO.Form form) {
        if (!authorization.scope(COURSE_ADD).covers(form.getCollegeId())) throw denied();
        CourseDO row = BeanUtils.toBean(form, CourseDO.class);
        row.setCode(EducationCode.issue(form.getCode(), "CRS"));
        row.setName(form.getName().trim());
        row.setOwnerId(resolveOwner(form.getOwnerId(), form.getCollegeId()));
        row.setStatus(ACTIVE);
        validatePlacement(row);
        insert(row);
        return row.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void edit(Long id, CourseVO.Form form) {
        CourseDO row = writable(id, COURSE_EDIT);
        if (!row.getCollegeId().equals(form.getCollegeId())
                || (form.getOwnerId() != null && !row.getOwnerId().equals(form.getOwnerId()))) throw denied();
        CourseDO proposed = BeanUtils.toBean(form, CourseDO.class);
        validatePlacement(proposed);
        try {
            courses.update(null, Wrappers.lambdaUpdate(CourseDO.class).eq(CourseDO::getId, id)
                    .set(form.getCode() != null, CourseDO::getCode, form.getCode())
                    .set(CourseDO::getName, form.getName().trim())
                    .set(CourseDO::getMajorId, form.getMajorId()).set(CourseDO::getCategory, form.getCategory())
                    .set(CourseDO::getDescription, form.getDescription()).set(CourseDO::getCredits, form.getCredits())
                    .set(CourseDO::getHours, form.getHours()).set(CourseDO::getTags, form.getTags()));
        } catch (DuplicateKeyException e) {
            throw exception(DUPLICATE);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public Long copy(Long id, CourseVO.Copy form) {
        CourseDO source = requireCourse(id, COURSE_COPY, true);
        if (!authorization.scope(COURSE_ADD).covers(source.getCollegeId())) throw denied();
        CourseDO row = new CourseDO().setCollegeId(source.getCollegeId()).setMajorId(source.getMajorId())
                .setCode(EducationCode.issue(form.getCode(), "CRS")).setName(form.getName().trim())
                .setOwnerId(resolveOwner(form.getOwnerId(), source.getCollegeId()))
                .setCoverUrl(source.getCoverUrl()).setDescription(source.getDescription()).setCategory(source.getCategory())
                .setCredits(source.getCredits()).setHours(source.getHours()).setTags(source.getTags()).setStatus(ACTIVE);
        validatePlacement(row);
        insert(row);
        return row.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void state(Long id, int status) {
        CourseDO row = writable(id, status == ARCHIVED ? COURSE_ARCHIVE : COURSE_EDIT);
        if (status == ACTIVE) validatePlacement(row);
        if (status != ACTIVE && offerings.exists(Wrappers.lambdaQuery(
                cn.iocoder.yudao.module.edu.dal.dataobject.CourseOfferingDO.class)
                .eq(cn.iocoder.yudao.module.edu.dal.dataobject.CourseOfferingDO::getCourseId, id)
                .in(cn.iocoder.yudao.module.edu.dal.dataobject.CourseOfferingDO::getStatus, 0, 1))) {
            throw exception(RUN_ACTIVE);
        }
        courses.updateById(new CourseDO().setId(id).setStatus(status));
    }

    public Map<String, Map<Long, String>> options(Long id, Long collegeId) {
        List<OrgUnitDO> available;
        if (id != null) {
            CourseDO current = writableReadOnly(id, COURSE_EDIT);
            collegeId = current.getCollegeId();
            available = Collections.singletonList(units.selectById(collegeId));
        } else {
            OrganizationScope scope = authorization.scope(COURSE_ADD);
            LambdaQueryWrapper<OrgUnitDO> query = Wrappers.lambdaQuery(OrgUnitDO.class).eq(OrgUnitDO::getKind, 1)
                    .eq(OrgUnitDO::getStatus, ACTIVE).orderByAsc(OrgUnitDO::getName);
            scope.restrict(query, OrgUnitDO::getId);
            available = units.selectList(query);
            if (collegeId != null && !scope.covers(collegeId)) throw denied();
        }
        List<MajorDO> choices = collegeId == null ? Collections.emptyList()
                : majors.selectList(Wrappers.lambdaQuery(MajorDO.class).eq(MajorDO::getCollegeId, collegeId)
                        .eq(MajorDO::getStatus, ACTIVE).orderByAsc(MajorDO::getName));
        Map<String, Map<Long, String>> result = new LinkedHashMap<>();
        result.put("colleges", available.stream().collect(Collectors.toMap(OrgUnitDO::getId, OrgUnitDO::getName,
                (a, b) -> a, LinkedHashMap::new)));
        result.put("majors", choices.stream().collect(Collectors.toMap(MajorDO::getId, MajorDO::getName,
                (a, b) -> a, LinkedHashMap::new)));
        return result;
    }

    public Map<Long, String> accounts(Long id, Long collegeId, String keyword) {
        if (id != null) {
            collegeId = writableReadOnly(id, COURSE_TEAM).getCollegeId();
        } else if (!authorization.scope(COURSE_ADD).covers(collegeId)) {
            throw denied();
        }
        OrgUnitDO college = college(collegeId);
        UserPageReqVO request = new UserPageReqVO().setDeptId(college.getDeptId()).setUsername(keyword).setStatus(ACTIVE);
        request.setPageSize(30);
        return users.getUserPage(request).getList().stream().collect(Collectors.toMap(AdminUserDO::getId,
                user -> user.getNickname() + "（" + user.getUsername() + "）", (a, b) -> a, LinkedHashMap::new));
    }

    public List<CourseVO.MemberRecord> team(Long id) {
        CourseDO row = requireCourse(id, COURSE_QUERY, false);
        List<CourseMemberDO> team = members.selectList(Wrappers.lambdaQuery(CourseMemberDO.class)
                .eq(CourseMemberDO::getCourseId, id).eq(CourseMemberDO::getStatus, ACTIVE)
                .orderByAsc(CourseMemberDO::getId));
        Set<Long> ids = team.stream().map(CourseMemberDO::getUserId).collect(Collectors.toSet());
        ids.add(row.getOwnerId());
        Map<Long, AdminUserDO> accounts = users.getUserMap(ids);
        List<CourseVO.MemberRecord> result = new java.util.ArrayList<>();
        result.add(displayMember(row.getOwnerId(), "OWNER", accounts));
        team.forEach(member -> result.add(displayMember(member.getUserId(), member.getIdentity(), accounts)));
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveMember(Long id, CourseVO.Member form) {
        CourseDO row = writable(id, COURSE_TEAM);
        if (row.getOwnerId().equals(form.getUserId())) throw exception(INVALID_STATE);
        requireEligibleAccount(form.getUserId(), row.getCollegeId());
        CourseMemberDO member = member(id, form.getUserId());
        if (member == null) {
            members.insert(new CourseMemberDO().setCourseId(id).setUserId(form.getUserId())
                    .setIdentity(form.getIdentity().name()).setStatus(ACTIVE));
        } else {
            members.updateById(member.setIdentity(form.getIdentity().name()).setStatus(ACTIVE));
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void removeMember(Long id, Long userId) {
        CourseDO row = writable(id, COURSE_TEAM);
        if (row.getOwnerId().equals(userId)) throw exception(INVALID_STATE);
        CourseMemberDO member = member(id, userId);
        if (member != null && member.getStatus() == ACTIVE) members.updateById(member.setStatus(1));
    }

    @Transactional(rollbackFor = Exception.class)
    public void transfer(Long id, Long userId) {
        CourseDO row = writable(id, COURSE_TEAM);
        requireEligibleAccount(userId, row.getCollegeId());
        if (row.getOwnerId().equals(userId)) return;
        CourseMemberDO oldAssignment = member(id, userId);
        if (oldAssignment != null) members.updateById(oldAssignment.setStatus(1));
        courses.updateById(new CourseDO().setId(id).setOwnerId(userId));
    }

    @Transactional(rollbackFor = Exception.class)
    public void favorite(Long id, boolean favorite) {
        requireCourse(id, COURSE_FAVORITE, true);
        Long actor = getLoginUserId();
        CourseFavoriteDO row = favorites.selectOne(Wrappers.lambdaQuery(CourseFavoriteDO.class)
                .eq(CourseFavoriteDO::getCourseId, id).eq(CourseFavoriteDO::getUserId, actor));
        if (row == null && favorite) {
            favorites.insert(new CourseFavoriteDO().setUserId(actor).setCourseId(id).setActive(true));
        } else if (row != null && !Objects.equals(row.getActive(), favorite)) {
            favorites.updateById(new CourseFavoriteDO().setId(row.getId()).setActive(favorite));
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public String uploadCover(Long id, MultipartFile file) throws IOException {
        writable(id, COURSE_EDIT);
        if (file.isEmpty() || file.getSize() > 5L * 1024 * 1024) throw exception(COURSE_COVER);
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        try (ImageInputStream image = ImageIO.createImageInputStream(new ByteArrayInputStream(file.getBytes()))) {
            if (image == null) throw exception(COURSE_COVER);
            Iterator<ImageReader> readers = ImageIO.getImageReaders(image);
            if (!readers.hasNext()) throw exception(COURSE_COVER);
            ImageReader reader = readers.next();
            try {
                if (!Arrays.asList("JPEG", "PNG").contains(reader.getFormatName().toUpperCase(java.util.Locale.ROOT))) {
                    throw exception(COURSE_COVER);
                }
                reader.setInput(image, true, true);
                if (reader.getWidth(0) > 4096 || reader.getHeight(0) > 4096) throw exception(COURSE_COVER);
                ImageIO.write(reader.read(0), "png", data);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw exception(COURSE_COVER);
        }
        String url = files.createFile(data.toByteArray(), null, "edu/course-cover", "image/png");
        courses.updateById(new CourseDO().setId(id).setCoverUrl(url));
        return url;
    }

    public CourseDO requireCourse(Long id, String permission, boolean lock) {
        OrganizationScope scope = authorization.scope(permission);
        CourseDO row = courses.selectOne(Wrappers.lambdaQuery(CourseDO.class).eq(CourseDO::getId, id)
                .last(lock, "FOR UPDATE"));
        if (row == null) throw exception(RECORD_NOT_FOUND);
        Long actor = getLoginUserId();
        CourseMemberDO member = row.getOwnerId().equals(actor) ? null : member(id, actor);
        String identity = member == null || member.getStatus() != ACTIVE ? null : member.getIdentity();
        if (!allowed(scope, permission, row, actor, identity)) throw exception(RECORD_NOT_FOUND);
        return row;
    }

    private CourseDO writableReadOnly(Long id, String permission) {
        CourseDO row = requireCourse(id, permission, false);
        if (row.getStatus() == ARCHIVED) throw exception(INVALID_STATE);
        return row;
    }

    private CourseDO writable(Long id, String permission) {
        CourseDO row = requireCourse(id, permission, true);
        if (row.getStatus() == ARCHIVED) throw exception(INVALID_STATE);
        return row;
    }

    private CourseMemberDO member(Long id, Long userId) {
        return members.selectOne(Wrappers.lambdaQuery(CourseMemberDO.class)
                .eq(CourseMemberDO::getCourseId, id).eq(CourseMemberDO::getUserId, userId));
    }

    private Map<Long, String> memberships(Long userId) {
        return members.selectList(Wrappers.lambdaQuery(CourseMemberDO.class).eq(CourseMemberDO::getUserId, userId)
                .eq(CourseMemberDO::getStatus, ACTIVE)).stream()
                .collect(Collectors.toMap(CourseMemberDO::getCourseId, CourseMemberDO::getIdentity));
    }

    private Set<Long> favorites(Long userId) {
        return favorites.selectList(Wrappers.lambdaQuery(CourseFavoriteDO.class).eq(CourseFavoriteDO::getUserId, userId)
                        .eq(CourseFavoriteDO::getActive, true))
                .stream().map(CourseFavoriteDO::getCourseId).collect(Collectors.toSet());
    }

    private List<CourseVO.Record> records(List<CourseDO> rows, Map<Long, String> memberships, Set<Long> saved, Long actor) {
        Map<String, OrganizationScope> actionScopes = new LinkedHashMap<>();
        for (String permission : ROW_ACTIONS) {
            try {
                actionScopes.put(permission, authorization.scope(permission));
            } catch (AccessDeniedException ignored) {
                // 原生功能权限缺失时省略操作入口。
            }
        }
        Map<Long, AdminUserDO> accounts = users.getUserMap(ids(rows, CourseDO::getOwnerId));
        Map<Long, OrgUnitDO> colleges = mapById(ids(rows, CourseDO::getCollegeId), units::selectByIds, OrgUnitDO::getId);
        Map<Long, MajorDO> majorNames = mapById(ids(rows, CourseDO::getMajorId), majors::selectByIds, MajorDO::getId);
        return rows.stream().map(row -> {
            CourseVO.Record response = BeanUtils.toBean(row, CourseVO.Record.class);
            response.setOwnerName(name(row.getOwnerId(), accounts));
            response.setCollegeName(colleges.get(row.getCollegeId()).getName());
            response.setMajorName(row.getMajorId() == null ? null : majorNames.get(row.getMajorId()).getName());
            response.setFavorite(saved.contains(row.getId()));
            Set<String> actions = new LinkedHashSet<>();
            actionScopes.forEach((permission, scope) -> {
                if (allowed(scope, permission, row, actor, memberships.get(row.getId()))
                        && (row.getStatus() != ARCHIVED || ARCHIVED_ACTIONS.contains(permission))) {
                    actions.add(permission);
                }
            });
            response.setActions(actions);
            return response;
        }).collect(Collectors.toList());
    }

    private static boolean allowed(OrganizationScope scope, String action, CourseDO row, Long actor, String identity) {
        if (scope.covers(row.getCollegeId()) || row.getOwnerId().equals(actor)) return true;
        if (identity == null) return false;
        if (COURSE_QUERY.equals(action) || COURSE_LIST.equals(action) || COURSE_FAVORITE.equals(action)
                || OFFERING_LIST.equals(action) || RESOURCE_COURSE.equals(action) || CHAPTER_QUERY.equals(action)) return true;
        if (CHAPTER_PROGRESS.equals(action) || CHAPTER_PUBLISH.equals(action) || ANNOUNCEMENT_QUERY.equals(action)
                || ANNOUNCEMENT_PUBLISH.equals(action) || ANNOUNCEMENT_STATS.equals(action)) return true;
        return (COURSE_EDIT.equals(action) || RESOURCE_COURSE_EDIT.equals(action) || CHAPTER_EDIT.equals(action)
                || ANNOUNCEMENT_EDIT.equals(action))
                && (CourseVO.Identity.CONTRIBUTOR.name().equals(identity)
                || CourseVO.Identity.INSTRUCTOR.name().equals(identity));
    }

    private static LambdaQueryWrapper<CourseDO> visible(OrganizationScope scope, Collection<Long> membership, Long actor) {
        LambdaQueryWrapper<CourseDO> query = Wrappers.lambdaQuery(CourseDO.class);
        if (!scope.isTenantWide()) {
            query.and(where -> {
                where.eq(CourseDO::getOwnerId, actor);
                if (!scope.getCollegeIds().isEmpty()) where.or().in(CourseDO::getCollegeId, scope.getCollegeIds());
                if (!membership.isEmpty()) where.or().in(CourseDO::getId, membership);
            });
        }
        return query;
    }

    private static void filterIds(LambdaQueryWrapper<CourseDO> query, Set<Long> ids) {
        if (ids.isEmpty()) query.apply("1 = 0");
        else query.in(CourseDO::getId, ids);
    }

    private void validatePlacement(CourseDO row) {
        college(row.getCollegeId());
        if (row.getMajorId() != null && !majors.exists(Wrappers.lambdaQuery(MajorDO.class).eq(MajorDO::getId, row.getMajorId())
                .eq(MajorDO::getCollegeId, row.getCollegeId()).eq(MajorDO::getStatus, ACTIVE))) {
            throw exception(ORGANIZATION_PARENT);
        }
    }

    private OrgUnitDO college(Long id) {
        OrgUnitDO unit = units.selectById(id);
        if (unit == null || unit.getKind() != 1 || unit.getStatus() != ACTIVE) throw exception(ORGANIZATION_PARENT);
        return unit;
    }

    private Long resolveOwner(Long owner, Long collegeId) {
        Long actor = getLoginUserId();
        if (owner == null || owner.equals(actor)) return actor;
        requireEligibleAccount(owner, collegeId);
        return owner;
    }

    private void requireEligibleAccount(Long id, Long collegeId) {
        OrgUnitDO college = college(collegeId);
        AdminUserDO user = users.getUser(id);
        if (user == null || user.getStatus() != ACTIVE || user.getDeptId() == null) throw exception(COURSE_OWNER);
        if (!Objects.equals(user.getDeptId(), college.getDeptId()) && departments.getChildDeptList(college.getDeptId())
                .stream().noneMatch(dept -> dept.getId().equals(user.getDeptId()))) throw exception(COURSE_OWNER);
    }

    private void insert(CourseDO row) {
        try {
            courses.insert(row);
        } catch (DuplicateKeyException e) {
            throw exception(DUPLICATE);
        }
    }

    private static CourseVO.MemberRecord displayMember(Long userId, String identity, Map<Long, AdminUserDO> users) {
        return new CourseVO.MemberRecord().setUserId(userId).setIdentity(identity).setName(name(userId, users));
    }

    private static String name(Long id, Map<Long, AdminUserDO> accounts) {
        AdminUserDO user = accounts.get(id);
        return user == null ? "账号 #" + id : user.getNickname();
    }

    private static <T> Set<Long> ids(List<T> list, Function<T, Long> id) {
        return list.stream().map(id).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    private static <T> Map<Long, T> mapById(Collection<Long> ids, Function<Collection<Long>, List<T>> load, Function<T, Long> id) {
        return ids.isEmpty() ? Collections.emptyMap() : load.apply(ids).stream().collect(Collectors.toMap(id, row -> row));
    }

    private static <T> Map<Long, String> nameOptions(Map<Long, T> rows, Function<T, String> name) {
        return rows.entrySet().stream().sorted(java.util.Comparator.comparing(entry -> name.apply(entry.getValue())))
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> name.apply(entry.getValue()),
                        (first, second) -> first, LinkedHashMap::new));
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
