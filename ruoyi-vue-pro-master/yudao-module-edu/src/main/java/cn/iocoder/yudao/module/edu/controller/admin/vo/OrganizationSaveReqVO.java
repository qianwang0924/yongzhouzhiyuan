package cn.iocoder.yudao.module.edu.controller.admin.vo;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;

@Data
public class OrganizationSaveReqVO {
    @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]{0,31}")
    private String code;
    @NotBlank
    @Size(max = 80)
    private String name;
    @Positive
    private Long deptId;
    @Positive
    private Long collegeId;
    @Positive
    private Long majorId;
    @Positive
    private Long gradeLevelId;
    @Min(1900)
    @Max(9999)
    private Integer entryYear;
}
