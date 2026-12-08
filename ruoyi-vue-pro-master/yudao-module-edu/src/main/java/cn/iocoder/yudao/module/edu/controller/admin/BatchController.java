package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.excel.core.util.ExcelUtils;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.module.edu.controller.admin.vo.BatchVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OrganizationPageReqVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OrganizationRespVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ProfileVO;
import cn.iocoder.yudao.module.edu.enums.OrganizationKind;
import cn.iocoder.yudao.module.edu.enums.ProfileKind;
import cn.iocoder.yudao.module.edu.service.organization.OrganizationService;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationAuthorizationService;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationScope;
import cn.iocoder.yudao.module.edu.service.profile.ImportBatchService;
import cn.iocoder.yudao.module.edu.service.profile.ProfileService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import javax.validation.constraints.Positive;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.EXPORT_LIMIT;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@Tag(name = "管理后台 - 教学 Excel 导入导出")
@RestController
@RequestMapping("/edu/batches")
@RequiredArgsConstructor
@Validated
public class BatchController {
    private static final int EXPORT_MAX = 5000;
    private final ImportBatchService service;
    private final ProfileService profiles;
    private final OrganizationService organizations;
    private final OrganizationAuthorizationService authorization;

    @GetMapping("/page")
    @PreAuthorize("@ss.hasPermission('" + BATCH_LIST + "')")
    public CommonResult<PageResult<BatchVO.Result>> page(@Valid PageParam page) {
        return success(service.page(page));
    }

    @GetMapping("/get")
    @PreAuthorize("@ss.hasPermission('" + BATCH_LIST + "')")
    public CommonResult<BatchVO.Result> get(@RequestParam @Positive Long id) {
        return success(service.get(id));
    }

    @GetMapping("/capabilities")
    @PreAuthorize("@ss.hasPermission('" + BATCH_LIST + "')")
    public CommonResult<Map<String, OrganizationScope>> capabilities() {
        authorization.scope(BATCH_LIST);
        Map<String, OrganizationScope> actions = new LinkedHashMap<>();
        for (String action : Arrays.asList(BATCH_VALIDATE, BATCH_COMMIT, BATCH_EXPORT, BATCH_ACCOUNT)) {
            if (BATCH_ACCOUNT.equals(action) && !service.hasNativeAccountCapability()) {
                continue;
            }
            try {
                actions.put(action, authorization.scope(action));
            } catch (AccessDeniedException ignored) {
                // 前端根据可用范围显示操作。
            }
        }
        return success(actions);
    }

    @GetMapping("/{kind}/template")
    @PreAuthorize("@ss.hasPermission('" + BATCH_VALIDATE + "')")
    public void template(@PathVariable ProfileKind kind, HttpServletResponse response) throws IOException {
        service.requireTemplateAccess();
        ExcelUtils.write(response, (kind == ProfileKind.TEACHER ? "教师" : "学生") + "档案导入模板.xlsx", "导入",
                columns(ImportBatchService.columns(kind)), Collections.emptyList());
    }

    @PostMapping("/{kind}/validate")
    @PreAuthorize("@ss.hasPermission('" + BATCH_VALIDATE + "')")
    public CommonResult<BatchVO.Result> preview(@PathVariable ProfileKind kind, @RequestParam @Positive Long collegeId,
            @RequestParam(required = false) @Positive Long unitId, @RequestParam(defaultValue = "false") boolean createAccounts,
            @RequestParam("file") MultipartFile file) throws IOException {
        return success(service.preview(kind, collegeId, unitId, createAccounts, file));
    }

    @PostMapping("/commit")
    @PreAuthorize("@ss.hasPermission('" + BATCH_COMMIT + "')")
    public CommonResult<BatchVO.Result> commit(@RequestParam @Positive Long id) {
        return success(service.commit(id));
    }

    @GetMapping("/profiles/{kind}/export")
    @PreAuthorize("@ss.hasPermission('" + BATCH_EXPORT + "')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportProfiles(@PathVariable ProfileKind kind, @Valid ProfileVO.Filter filter,
                               HttpServletResponse response) throws IOException {
        filter.setPageNo(1).setPageSize(EXPORT_MAX + 1);
        PageResult<ProfileVO.Record> page = profiles.scopedPage(kind, filter, authorization.scope(BATCH_EXPORT));
        checkCount(page.getTotal());
        boolean teacher = kind == ProfileKind.TEACHER;
        List<List<Object>> rows = page.getList().stream().map(row -> Arrays.<Object>asList(row.getCode(),
                row.getUsername(), row.getNickname(), row.getCollegeName(), row.getUnitName(), row.getTitle(),
                row.getStatus() == 0 ? (teacher ? "有效" : "在读") : (teacher ? "停用" : "已毕业归档")))
                .collect(Collectors.toList());
        ExcelUtils.write(response, teacher ? "教师档案.xlsx" : "学生档案.xlsx", "档案",
                columns(Arrays.asList(teacher ? "工号" : "学号", "用户名", "姓名", "学院",
                        teacher ? "教研室" : "行政班", "职称", "状态")), rows);
    }

    @GetMapping("/organizations/{kind}/export")
    @PreAuthorize("@ss.hasPermission('" + BATCH_EXPORT + "')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportOrganizations(@PathVariable OrganizationKind kind, @Valid OrganizationPageReqVO filter,
                                    HttpServletResponse response) throws IOException {
        filter.setPageNo(1).setPageSize(EXPORT_MAX + 1);
        PageResult<OrganizationRespVO> page = organizations.scopedPage(kind, filter, authorization.scope(BATCH_EXPORT));
        checkCount(page.getTotal());
        List<List<Object>> rows = page.getList().stream().map(row -> Arrays.<Object>asList(row.getCode(), row.getName(),
                row.getCollegeName(), row.getMajorName(), row.getGradeName(), row.getEntryYear(), row.getDeptName(),
                row.getStatus() == 0 ? "启用" : "停用")).collect(Collectors.toList());
        ExcelUtils.write(response, "教学组织.xlsx", "教学组织",
                columns(Arrays.asList("编号", "名称", "学院", "专业", "年级", "入学年份", "系统部门", "状态")), rows);
    }

    private static List<List<String>> columns(List<String> names) {
        return names.stream().map(Collections::singletonList).collect(Collectors.toList());
    }

    private static void checkCount(long count) {
        if (count > EXPORT_MAX) {
            throw exception(EXPORT_LIMIT);
        }
    }
}
