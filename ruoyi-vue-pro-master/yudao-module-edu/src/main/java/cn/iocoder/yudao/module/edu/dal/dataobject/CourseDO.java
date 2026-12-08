package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@TableName("edu_course")
@Data
@EqualsAndHashCode(callSuper = true)
public class CourseDO extends TenantBaseDO {
    private Long id;
    private Long collegeId;
    private Long majorId;
    private String code;
    private String name;
    private Long ownerId;
    private String coverUrl;
    private String description;
    private String category;
    private BigDecimal credits;
    private Integer hours;
    private String tags;
    private Integer status;
}
