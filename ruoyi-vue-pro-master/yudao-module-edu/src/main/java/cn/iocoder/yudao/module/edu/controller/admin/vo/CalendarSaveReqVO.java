package cn.iocoder.yudao.module.edu.controller.admin.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.time.LocalDate;

@Data
public class CalendarSaveReqVO {
    @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]{0,31}", message = "编号须为 1 至 32 位字母、数字、下划线或连字符")
    private String code;
    @NotBlank
    @Size(max = 80)
    private String name;
    @NotNull
    private LocalDate startsAt;
    @NotNull
    private LocalDate endsAt;
}
