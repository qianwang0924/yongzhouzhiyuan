package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_join_application")
public class JoinApplicationDO extends TenantBaseDO {
    private Long id;
    private Long teachingClassId;
    private Long invitationId;
    private Long userId;
    private Integer status;
    private Long decidedBy;
    private LocalDateTime decidedAt;
}
