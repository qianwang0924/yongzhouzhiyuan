package cn.iocoder.yudao.module.edu.controller.admin.vo;

import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.time.LocalDate;

@Data
public class OrganizationScopeGrantReqVO {
    @NotNull
    @Positive
    private Long roleId;
    @NotBlank
    @Size(max = 100)
    private String permission;
    @NotNull
    @Min(0)
    private Long collegeId;
    private LocalDate expiresOn;
}
