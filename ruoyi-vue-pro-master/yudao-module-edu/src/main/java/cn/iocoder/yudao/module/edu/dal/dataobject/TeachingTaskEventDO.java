package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_teaching_task_event")
public class TeachingTaskEventDO extends TenantBaseDO {
    private Long id;
    private Long taskId;
    private Long unitId;
    private Integer revision;
    private String action;
    private Long actorId;
    private String reason;
    private String snapshot;
}
