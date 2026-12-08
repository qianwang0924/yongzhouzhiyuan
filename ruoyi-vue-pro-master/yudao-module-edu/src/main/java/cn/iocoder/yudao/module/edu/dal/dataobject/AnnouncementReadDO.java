package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_announcement_read")
public class AnnouncementReadDO extends TenantBaseDO {
    private Long id;
    private Long targetId;
    private Long userId;
    private LocalDateTime readAt;
}
