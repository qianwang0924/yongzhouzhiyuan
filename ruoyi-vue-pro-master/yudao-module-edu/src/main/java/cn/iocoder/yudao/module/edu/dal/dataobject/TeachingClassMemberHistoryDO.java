package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_teaching_class_member_history")
public class TeachingClassMemberHistoryDO extends TenantBaseDO {
    private Long id;
    private Long teachingClassId;
    private Long userId;
    private String action;
    private String method;
    private Long adjustmentId;
}
