package cn.iocoder.yudao.module.edu.controller.admin.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;

@Data
@EqualsAndHashCode(callSuper = true)
public class CalendarPageReqVO extends PageParam {
    @Size(max = 80)
    private String keyword;
    @Min(0)
    @Max(2)
    private Integer status;
    @Positive
    private Long academicYearId;
}
