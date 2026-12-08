package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_teaching_class")
public class TeachingClassDO extends TenantBaseDO {
    private Long id;
    private Long offeringId;
    private String code;
    private String name;
    private Long teacherId;
    private Long assistantId;
    private Integer capacity;
    private Integer status;
}
