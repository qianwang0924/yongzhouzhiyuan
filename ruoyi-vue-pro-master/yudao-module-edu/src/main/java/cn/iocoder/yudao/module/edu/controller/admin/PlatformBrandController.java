package cn.iocoder.yudao.module.edu.controller.admin;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.infra.dal.dataobject.config.ConfigDO;
import cn.iocoder.yudao.module.infra.dal.mysql.config.ConfigMapper;
import cn.iocoder.yudao.module.infra.service.config.ConfigService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.security.PermitAll;
import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@RestController
@RequestMapping("/edu/brand")
@RequiredArgsConstructor
public class PlatformBrandController {
    private final ConfigService configs;
    private final ConfigMapper configMapper;
    @Value("${education.school-tenant-id:1}")
    private Long schoolTenantId;
    @Value("${education.school-image:/edu-school-lockup.png}")
    private String schoolImage;

    @GetMapping("/school-login")
    @PermitAll
    @TenantIgnore
    public CommonResult<Long> getSchoolTenantId() {
        return success(schoolTenantId);
    }

    @GetMapping("/public")
    @PermitAll
    @TenantIgnore
    public CommonResult<Map<String, Object>> getBrand() {
        String color = value("color");
        Map<String, Object> brand = new LinkedHashMap<>();
        brand.put("name", value("name"));
        brand.put("school", value("school"));
        brand.put("logo", imageUrl(value("logo")));
        brand.put("schoolImage", imageUrl(schoolImage));
        brand.put("color", color.matches("#[a-fA-F0-9]{6}") ? color : "");
        brand.put("showTenants", Boolean.parseBoolean(value("show-tenants")));
        return success(brand);
    }

    @PutMapping
    @PreAuthorize("@ss.hasPermission('infra:config:update')")
    @Transactional(rollbackFor = Exception.class)
    public CommonResult<Boolean> updateBrand(@Valid @RequestBody BrandForm form) {
        if (!form.getLogo().isEmpty() && imageUrl(form.getLogo()).isEmpty()) {
            return CommonResult.error(400, "请使用站内绝对路径或 HTTPS 图片地址");
        }
        save("name", form.getName().trim());
        save("school", form.getSchool().trim());
        save("logo", form.getLogo());
        save("color", form.getColor());
        save("show-tenants", form.getShowTenants().toString());
        return success(true);
    }

    private void save(String field, String value) {
        ConfigDO row = configs.getConfigByKey("edu.brand." + field);
        if (row == null) {
            throw cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception(
                    cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.BAD_REQUEST);
        }
        configMapper.updateById(new ConfigDO().setId(row.getId()).setValue(value).setVisible(true));
    }

    @Data
    public static class BrandForm {
        @NotBlank @Size(max = 60)
        private String name;
        @NotNull @Size(max = 80)
        private String school;
        @NotNull @Size(max = 500)
        private String logo;
        @NotNull @Pattern(regexp = "#[a-fA-F0-9]{6}")
        private String color;
        @NotNull
        private Boolean showTenants;
    }

    private String value(String field) {
        ConfigDO config = configs.getConfigByKey("edu.brand." + field);
        return config == null || !Boolean.TRUE.equals(config.getVisible()) ? "" : config.getValue().trim();
    }

    private static String imageUrl(String value) {
        if (value.isEmpty() || value.indexOf('\\') >= 0) {
            return "";
        }
        try {
            URI uri = URI.create(value);
            if ((!uri.isAbsolute() && uri.getRawAuthority() == null && value.startsWith("/") && !value.startsWith("//"))
                    || ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null)) {
                return value;
            }
        } catch (IllegalArgumentException ignored) {
            // 无效配置回退至平台默认标识。
        }
        return "";
    }
}
