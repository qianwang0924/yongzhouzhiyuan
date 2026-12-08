package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ScopeGrantReqVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OrganizationScopeGrantReqVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.DepartmentOptionVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ScopePageReqVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.ScopeRespVO;
import cn.iocoder.yudao.module.edu.service.permission.ScopeAdministrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@RestController
@RequestMapping("/edu/scopes")
@Tag(name = "管理后台 - 教学数据授权")
@Validated
@RequiredArgsConstructor
public class ScopeController {
    private final ScopeAdministrationService service;

    @GetMapping("/page")
    @PreAuthorize("@ss.hasPermission('" + SCOPE_LIST + "')")
    @Operation(summary = "查询教学授权及撤销记录")
    public CommonResult<PageResult<ScopeRespVO>> page(@Valid ScopePageReqVO request) {
        return success(BeanUtils.toBean(service.page(request), ScopeRespVO.class));
    }

    @PostMapping("/grant")
    @PreAuthorize("@ss.hasPermission('" + SCOPE_GRANT + "')")
    @Operation(summary = "授予指定角色教学数据范围")
    public CommonResult<Long> grant(@Valid @RequestBody ScopeGrantReqVO request) {
        return success(service.grant(request));
    }

    @PutMapping("/revoke")
    @PreAuthorize("@ss.hasPermission('" + SCOPE_REVOKE + "')")
    @Operation(summary = "撤销教学数据范围")
    public CommonResult<Boolean> revoke(@RequestParam @Positive Long id) {
        service.revoke(id);
        return success(true);
    }

    @GetMapping("/org/page")
    @PreAuthorize("@ss.hasPermission('" + SCOPE_LIST + "')")
    @Operation(summary = "查询教学组织授权历史")
    public CommonResult<PageResult<ScopeRespVO>> pageOrganization(@Valid ScopePageReqVO request) {
        return success(BeanUtils.toBean(service.pageOrganization(request), ScopeRespVO.class));
    }

    @PostMapping("/org/grant")
    @PreAuthorize("@ss.hasPermission('" + SCOPE_GRANT + "')")
    @Operation(summary = "授予角色学院或租户范围")
    public CommonResult<Long> grantOrganization(@Valid @RequestBody OrganizationScopeGrantReqVO request) {
        return success(service.grantOrganization(request));
    }

    @GetMapping("/org/college-options")
    @PreAuthorize("@ss.hasPermission('" + SCOPE_GRANT + "')")
    @Operation(summary = "查询可授予的本租户学院")
    public CommonResult<List<DepartmentOptionVO>> collegeOptions(@RequestParam(required = false) @Size(max = 80) String keyword) {
        return success(service.collegeOptions(keyword));
    }

    @PutMapping("/org/revoke")
    @PreAuthorize("@ss.hasPermission('" + SCOPE_REVOKE + "')")
    @Operation(summary = "撤销教学组织数据范围")
    public CommonResult<Boolean> revokeOrganization(@RequestParam @Positive Long id) {
        service.revokeOrganization(id);
        return success(true);
    }
}
