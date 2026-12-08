package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.edu.controller.admin.vo.DepartmentOptionVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OrganizationPageReqVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OrganizationRespVO;
import cn.iocoder.yudao.module.edu.controller.admin.vo.OrganizationSaveReqVO;
import cn.iocoder.yudao.module.edu.enums.OrganizationKind;
import cn.iocoder.yudao.module.edu.service.organization.OrganizationService;
import cn.iocoder.yudao.module.edu.service.permission.OrganizationScope;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Positive;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.*;

@Tag(name = "管理后台 - 教学组织")
@RestController
@RequestMapping("/edu/org")
@Validated
@RequiredArgsConstructor
public class OrganizationController {
    private final OrganizationService service;

    @GetMapping("/{kind}/page")
    @PreAuthorize("@ss.hasPermission('" + ORG_LIST + "')")
    @Operation(summary = "查询教学组织分页")
    public CommonResult<PageResult<OrganizationRespVO>> page(@PathVariable OrganizationKind kind,
                                                              @Valid OrganizationPageReqVO request) {
        return success(service.page(kind, request));
    }

    @GetMapping("/{kind}/get")
    @PreAuthorize("@ss.hasPermission('" + ORG_QUERY + "')")
    @Operation(summary = "查看教学组织详情")
    public CommonResult<OrganizationRespVO> get(@PathVariable OrganizationKind kind, @RequestParam @Positive Long id) {
        return success(service.get(kind, id));
    }

    @PostMapping("/{kind}/create")
    @PreAuthorize("@ss.hasPermission('" + ORG_ADD + "')")
    @Operation(summary = "新增教学组织")
    public CommonResult<Long> create(@PathVariable OrganizationKind kind, @Valid @RequestBody OrganizationSaveReqVO request) {
        return success(service.create(kind, request));
    }

    @PutMapping("/{kind}/update")
    @PreAuthorize("@ss.hasPermission('" + ORG_EDIT + "')")
    @Operation(summary = "修改教学组织")
    public CommonResult<Boolean> update(@PathVariable OrganizationKind kind, @RequestParam @Positive Long id,
                                        @Valid @RequestBody OrganizationSaveReqVO request) {
        service.update(kind, id, request);
        return success(true);
    }

    @PutMapping("/{kind}/enabled")
    @PreAuthorize("@ss.hasPermission('" + ORG_DISABLE + "')")
    @Operation(summary = "启用或者停用教学组织")
    public CommonResult<Boolean> setEnabled(@PathVariable OrganizationKind kind,
                                            @RequestParam @Positive Long id, @RequestParam boolean enabled) {
        service.setEnabled(kind, id, enabled);
        return success(true);
    }

    @GetMapping("/statistics")
    @PreAuthorize("@ss.hasPermission('" + ORG_STATS + "')")
    @Operation(summary = "统计授权范围内教学组织")
    public CommonResult<Map<OrganizationKind, Long>> stats() {
        return success(service.stats());
    }

    @GetMapping("/capabilities")
    @PreAuthorize("@ss.hasPermission('" + ORG_LIST + "')")
    @Operation(summary = "读取教学组织操作范围")
    public CommonResult<Map<String, OrganizationScope>> capabilities() {
        return success(service.capabilities());
    }

    @GetMapping("/department-options")
    @PreAuthorize("@ss.hasPermission('" + ORG_ADD + "')")
    @Operation(summary = "查询可绑定的系统部门")
    public CommonResult<List<DepartmentOptionVO>> departmentOptions(@RequestParam(required = false) @Positive Long collegeId) {
        return success(service.departmentOptions(collegeId));
    }
}
