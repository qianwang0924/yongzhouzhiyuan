package cn.iocoder.yudao.module.edu.service.profile;

import cn.hutool.crypto.digest.DigestUtil;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.edu.controller.admin.vo.BatchVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ProfileVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.ImportBatchDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.OrgUnitDO;
import cn.iocoder.yudao.module.edu.dal.mysql.ImportBatchMapper;
import cn.iocoder.yudao.module.edu.enums.ProfileKind;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationAuthorizationService;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationScope;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.tenant.TenantDO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.dal.mysql.tenant.TenantMapper;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils.getLoginUserId;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.*;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;
import static cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService.denied;

@Service
@RequiredArgsConstructor
public class ImportBatchService {
    private static final String READY = "READY";
    private static final String INVALID = "INVALID";
    private static final String APPLIED = "APPLIED";
    private static final Pattern USERNAME = Pattern.compile("[a-zA-Z0-9]{4,30}");
    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,31}");
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ImportBatchMapper batches;
    private final ProfileService profiles;
    private final OrganizationAuthorizationService authorization;
    private final AdminUserService users;
    private final SecurityFrameworkService security;
    private final TenantMapper tenants;

    public static List<String> columns(ProfileKind kind) {
        return ProfileWorkbook.columns(kind);
    }

    public void requireTemplateAccess() {
        if (authorization.scope(BATCH_VALIDATE).getCollegeIds().isEmpty()) {
            throw denied();
        }
    }

    public BatchVO.Result preview(ProfileKind kind, Long collegeId, Long unitId, boolean createAccounts,
                                  MultipartFile file) throws IOException {
        OrganizationScope scope = authorization.scope(BATCH_VALIDATE);
        OrgUnitDO college = profiles.checkImportTarget(kind, collegeId, unitId, scope, false);
        requireAccountCapability(kind, collegeId, createAccounts);
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(".xlsx") || file.isEmpty() || file.getSize() > MAX_BYTES) {
            throw exception(BATCH_FILE);
        }
        byte[] bytes = file.getBytes();
        List<BatchVO.Row> rows = ProfileWorkbook.read(bytes, kind);
        Set<String> usernames = new HashSet<>();
        Set<String> codes = new HashSet<>();
        for (BatchVO.Row row : rows) {
            row.setError(checkRow(kind, row, college, scope, createAccounts, usernames, codes));
        }
        List<BatchVO.Row> errors = rows.stream().filter(row -> row.getError() != null).map(row -> {
            BatchVO.Row issue = new BatchVO.Row();
            return issue.setLine(row.getLine()).setError(row.getError());
        }).collect(Collectors.toList());
        ImportBatchDO batch = new ImportBatchDO();
        batch.setOwnerUserId(getLoginUserId()).setKind(kind).setCollegeId(collegeId).setUnitId(unitId)
                .setCreateAccounts(createAccounts).setStatus(errors.isEmpty() ? READY : INVALID)
                .setSourceDigest(DigestUtil.sha256Hex(bytes)).setRowsJson(JsonUtils.toJsonString(errors.isEmpty() ? rows : errors))
                .setRowCount(rows.size()).setCreatedAccounts(0).setExpiresAt(LocalDateTime.now().plusHours(2));
        batches.insert(batch);
        return result(batch, errors);
    }

    public BatchVO.Result get(Long id) {
        ImportBatchDO batch = owned(id, authorization.scope(BATCH_LIST), false);
        List<BatchVO.Row> issues = INVALID.equals(batch.getStatus())
                ? JsonUtils.parseArray(batch.getRowsJson(), BatchVO.Row.class) : Collections.emptyList();
        return result(batch, issues);
    }

    public PageResult<BatchVO.Result> page(PageParam page) {
        OrganizationScope scope = authorization.scope(BATCH_LIST);
        LambdaQueryWrapper<ImportBatchDO> query = Wrappers.lambdaQuery(ImportBatchDO.class)
                .eq(ImportBatchDO::getOwnerUserId, getLoginUserId()).orderByDesc(ImportBatchDO::getId);
        scope.restrict(query, ImportBatchDO::getCollegeId);
        PageResult<ImportBatchDO> records = batches.selectPage(page, query);
        return new PageResult<>(records.getList().stream().map(batch -> result(batch, Collections.emptyList()))
                .collect(Collectors.toList()), records.getTotal());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public BatchVO.Result commit(Long id) {
        OrganizationScope scope = authorization.scope(BATCH_COMMIT);
        ImportBatchDO batch = owned(id, scope, true);
        if (APPLIED.equals(batch.getStatus())) {
            return result(batch, Collections.emptyList());
        }
        if (!READY.equals(batch.getStatus()) || !batch.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw exception(BATCH_STATE);
        }
        requireAccountCapability(batch.getKind(), batch.getCollegeId(), batch.getCreateAccounts());
        if (batch.getCreateAccounts()) {
            // 同租户的教学账号导入串行检查账号名称和名额。
            tenants.selectOne(Wrappers.lambdaQuery(TenantDO.class).eq(TenantDO::getId, TenantContextHolder.getRequiredTenantId())
                    .last("FOR UPDATE"));
        }
        OrgUnitDO college = profiles.checkImportTarget(batch.getKind(), batch.getCollegeId(), batch.getUnitId(), scope, true);
        List<BatchVO.Row> rows = JsonUtils.parseArray(batch.getRowsJson(), BatchVO.Row.class);
        int accountsCreated = 0;
        for (BatchVO.Row row : rows) {
            AdminUserDO current = users.getUserByUsername(row.getUsername());
            Long currentId = current == null ? null : current.getId();
            if (!Objects.equals(row.getAccountId(), currentId)
                    || (current != null && (!Objects.equals(row.getAccountDeptId(), current.getDeptId())
                            || !profiles.canBindAccount(current, college, scope)))
                    || profiles.profileExists(batch.getKind(), row.getCode(), currentId)) {
                throw exception(BATCH_CHANGED);
            }
            if (currentId == null) {
                currentId = createUser(row, college);
                accountsCreated++;
            }
            ProfileVO.Create request = new ProfileVO.Create();
            request.setUserId(currentId).setCollegeId(batch.getCollegeId()).setUnitId(batch.getUnitId());
            request.setCode(row.getCode()).setTitle(row.getTitle());
            profiles.createForScope(batch.getKind(), request, scope);
        }
        batch.setStatus(APPLIED).setAppliedAt(LocalDateTime.now().withNano(0))
                .setCreatedAccounts(accountsCreated).setRowsJson(null);
        batches.update(new ImportBatchDO(), Wrappers.lambdaUpdate(ImportBatchDO.class)
                .eq(ImportBatchDO::getId, id).set(ImportBatchDO::getStatus, batch.getStatus())
                .set(ImportBatchDO::getCreatedAccounts, batch.getCreatedAccounts())
                .set(ImportBatchDO::getAppliedAt, batch.getAppliedAt()).set(ImportBatchDO::getRowsJson, null));
        return result(batch, Collections.emptyList());
    }

    private ImportBatchDO owned(Long id, OrganizationScope scope, boolean lock) {
        ImportBatchDO batch = batches.selectOne(Wrappers.lambdaQuery(ImportBatchDO.class)
                .eq(ImportBatchDO::getId, id).eq(ImportBatchDO::getOwnerUserId, getLoginUserId()).last(lock, "FOR UPDATE"));
        if (batch == null || !scope.covers(batch.getCollegeId())) {
            throw exception(RECORD_NOT_FOUND);
        }
        return batch;
    }

    private void requireAccountCapability(ProfileKind kind, Long collegeId, boolean createAccounts) {
        if (createAccounts && (kind != ProfileKind.STUDENT || !hasNativeAccountCapability()
                || !authorization.scope(BATCH_ACCOUNT).covers(collegeId))) {
            throw denied();
        }
    }

    public boolean hasNativeAccountCapability() {
        return security.hasPermission("system:user:create");
    }

    private String checkRow(ProfileKind kind, BatchVO.Row row, OrgUnitDO college, OrganizationScope scope, boolean createAccounts,
                            Set<String> usernames, Set<String> codes) {
        if (!USERNAME.matcher(row.getUsername()).matches() || !CODE.matcher(row.getCode()).matches()) {
            return "用户名需为 4–30 位字母或数字，请同时检查工号或学号";
        }
        if (!usernames.add(row.getUsername().toLowerCase(Locale.ROOT)) || !codes.add(row.getCode().toLowerCase(Locale.ROOT))) {
            return "工作簿中的用户名或编号重复";
        }
        if ((row.getTitle() != null && row.getTitle().length() > 80) || (row.getName() != null && row.getName().length() > 30)) {
            return "职称最多 80 字，新账号姓名最多 30 字";
        }
        AdminUserDO user = users.getUserByUsername(row.getUsername());
        if (user == null && (!createAccounts || row.getName() == null || row.getName().isEmpty())) {
            return "找不到可绑定账号，新建学生账号需提供姓名并开启账号创建";
        }
        if (user != null && !profiles.canBindAccount(user, college, scope)) {
            return "该账号当前无法绑定到目标学院";
        }
        Long userId = user == null ? null : user.getId();
        if (profiles.profileExists(kind, row.getCode(), userId)) {
            return "该编号或账号已建档";
        }
        row.setAccountId(userId).setAccountDeptId(user == null ? null : user.getDeptId());
        return null;
    }

    private long createUser(BatchVO.Row row, OrgUnitDO college) {
        byte[] password = new byte[12];
        RANDOM.nextBytes(password);
        UserSaveReqVO user = new UserSaveReqVO().setUsername(row.getUsername()).setNickname(row.getName())
                .setDeptId(college.getDeptId()).setPostIds(Collections.emptySet())
                .setPassword(Base64.getUrlEncoder().withoutPadding().encodeToString(password));
        return users.createUser(user);
    }

    private static BatchVO.Result result(ImportBatchDO batch, List<BatchVO.Row> issues) {
        BatchVO.Result result = BeanUtils.toBean(batch, BatchVO.Result.class);
        if (READY.equals(batch.getStatus()) && !batch.getExpiresAt().isAfter(LocalDateTime.now())) {
            result.setStatus("EXPIRED");
        }
        return result.setIssues(BeanUtils.toBean(issues, BatchVO.Issue.class));
    }
}
