package cn.iocoder.yudao.module.edu.controller.admin.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

public final class StandardCourseVO {
    private StandardCourseVO() {}

    @Data
    public static class Form {
        @NotBlank @Size(max = 120)
        private String name;
        @Size(max = 60)
        private String category;
        @DecimalMin("0") @DecimalMax("999.9") @Digits(integer = 3, fraction = 1)
        private BigDecimal credits;
        @Min(0) @Max(9999)
        private Integer referenceHours;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Record extends Form {
        private Long id;
        private String code;
        private Integer status;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Filter extends PageParam {
        @Size(max = 120)
        private String keyword;
        @Min(0) @Max(1)
        private Integer status;
    }
}
