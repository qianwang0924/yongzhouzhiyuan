package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_teaching_class_adjustment")
public class TeachingClassAdjustmentDO extends TenantBaseDO {
    private Long id;
    private Long sourceClassId;
    private Long targetClassId;
    private String operation;
    private String reason;
    private Integer movedCount;
    private Integer duplicateCount;
}
