package cn.iocoder.yudao.module.edu.controller.admin.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;

@Data
@EqualsAndHashCode(callSuper = true)
public class ScopePageReqVO extends PageParam {
    @Positive
    private Long roleId;
    @Size(max = 100)
    private String permission;
}
