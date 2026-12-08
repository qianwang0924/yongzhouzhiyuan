package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.WORKSPACE_LEARNING;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.WORKSPACE_TEACHING;

@RestController
@RequestMapping("/edu/workspaces")
@RequiredArgsConstructor
public class WorkspaceAccessController {
    private final EducationAuthorizationService authorization;

    @GetMapping("/teaching")
    @PreAuthorize("@ss.hasPermission('" + WORKSPACE_TEACHING + "')")
    public CommonResult<Boolean> teaching() {
        authorization.requireFunction(WORKSPACE_TEACHING);
        return success(true);
    }

    @GetMapping("/learning")
    @PreAuthorize("@ss.hasPermission('" + WORKSPACE_LEARNING + "')")
    public CommonResult<Boolean> learning() {
        authorization.requireFunction(WORKSPACE_LEARNING);
        return success(true);
    }
}
