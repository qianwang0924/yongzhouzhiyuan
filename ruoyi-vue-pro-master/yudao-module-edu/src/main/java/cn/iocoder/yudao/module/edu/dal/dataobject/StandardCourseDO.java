package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_standard_course")
public class StandardCourseDO extends TenantBaseDO {
    private Long id;
    private String code;
    private String name;
    private String category;
    private BigDecimal credits;
    private Integer referenceHours;
    private Integer status;
}
