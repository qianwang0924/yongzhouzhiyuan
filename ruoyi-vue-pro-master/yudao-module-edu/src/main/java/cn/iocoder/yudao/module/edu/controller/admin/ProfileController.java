package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.edu.controller.admin.vo.DepartmentOptionVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ProfileVO;
import cn.iocoder.yudao.module.edu.enums.ProfileKind;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationScope;
import cn.iocoder.yudao.module.edu.service.profile.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@Tag(name = "管理后台 - 师生档案")
@RestController
@RequestMapping("/edu/profiles")
@Validated
@RequiredArgsConstructor
public class ProfileController {
    private final ProfileService service;

    @GetMapping("/{kind}/page")
    @PreAuthorize("@ss.hasPermission('" + PROFILE_LIST + "')")
    @Operation(summary = "查询师生档案分页")
    public CommonResult<PageResult<ProfileVO.Record>> page(@PathVariable ProfileKind kind, @Valid ProfileVO.Filter filter) {
        return success(service.page(kind, filter));
    }

    @GetMapping("/{kind}/get")
    @PreAuthorize("@ss.hasPermission('" + PROFILE_QUERY + "')")
    @Operation(summary = "查看档案详情")
    public CommonResult<ProfileVO.Record> get(@PathVariable ProfileKind kind, @RequestParam @Positive Long id) {
        return success(service.get(kind, id));
    }

    @GetMapping("/{kind}/history")
    @PreAuthorize("@ss.hasPermission('" + PROFILE_QUERY + "')")
    @Operation(summary = "查询档案变更历史")
    public CommonResult<PageResult<ProfileVO.History>> history(@PathVariable ProfileKind kind,
            @RequestParam @Positive Long id, @Valid PageParam page) {
        return success(service.history(kind, id, page));
    }

    @PostMapping("/{kind}/create")
    @PreAuthorize("@ss.hasPermission('" + PROFILE_ADD + "')")
    @Operation(summary = "新增档案并关联已有系统账号")
    public CommonResult<Long> create(@PathVariable ProfileKind kind, @Valid @RequestBody ProfileVO.Create request) {
        return success(service.create(kind, request));
    }

    @PutMapping("/{kind}/update")
    @PreAuthorize("@ss.hasPermission('" + PROFILE_EDIT + "')")
    @Operation(summary = "修改工号、学号或职称")
    public CommonResult<Boolean> edit(@PathVariable ProfileKind kind, @RequestParam @Positive Long id,
                                     @Valid @RequestBody ProfileVO.Fields request) {
        service.edit(kind, id, request);
        return success(true);
    }

    @PutMapping("/{kind}/transfer")
    @PreAuthorize("@ss.hasPermission('" + PROFILE_TRANSFER + "')")
    @Operation(summary = "教师调动或学生转班")
    public CommonResult<Boolean> transfer(@PathVariable ProfileKind kind, @RequestParam @Positive Long id,
                                         @Valid @RequestBody ProfileVO.Transfer request) {
        service.transfer(kind, id, request);
        return success(true);
    }

    @PutMapping("/{kind}/state")
    @PreAuthorize("@ss.hasPermission('" + PROFILE_STATE + "')")
    @Operation(summary = "维护教师启停或学生毕业归档状态")
    public CommonResult<Boolean> changeState(@PathVariable ProfileKind kind, @RequestParam @Positive Long id,
                                            @Valid @RequestBody ProfileVO.StateChange request) {
        service.changeState(kind, id, request);
        return success(true);
    }

    @GetMapping("/capabilities")
    @PreAuthorize("@ss.hasPermission('" + PROFILE_LIST + "')")
    @Operation(summary = "读取档案操作范围")
    public CommonResult<Map<String, OrganizationScope>> capabilities() {
        return success(service.capabilities());
    }

    @GetMapping("/college-options")
    @PreAuthorize("@ss.hasAnyPermissions('" + PROFILE_LIST + "','" + PROFILE_ADD + "','" + PROFILE_TRANSFER
            + "','" + BATCH_VALIDATE + "','" + BATCH_EXPORT + "')")
    @Operation(summary = "按档案动作检索学院")
    public CommonResult<List<DepartmentOptionVO>> colleges(@RequestParam @NotBlank String permission,
            @RequestParam(required = false) @Size(max = 80) String keyword) {
        return success(service.colleges(permission, keyword));
    }

    @GetMapping("/{kind}/unit-options")
    @PreAuthorize("@ss.hasAnyPermissions('" + PROFILE_ADD + "','" + PROFILE_TRANSFER + "','" + BATCH_VALIDATE + "')")
    @Operation(summary = "按档案动作检索教研室或行政班")
    public CommonResult<List<DepartmentOptionVO>> units(@PathVariable ProfileKind kind,
            @RequestParam @Positive Long collegeId, @RequestParam @NotBlank String permission,
            @RequestParam(required = false) @Size(max = 80) String keyword) {
        return success(service.unitOptions(kind, collegeId, permission, keyword));
    }

    @GetMapping("/account-options")
    @PreAuthorize("@ss.hasPermission('" + PROFILE_ADD + "')")
    @Operation(summary = "检索可绑定的有效系统账号")
    public CommonResult<List<DepartmentOptionVO>> accounts(@RequestParam @Positive Long collegeId,
            @RequestParam @NotBlank @Size(max = 30) String username) {
        return success(service.accountOptions(collegeId, username.trim()));
    }
}
