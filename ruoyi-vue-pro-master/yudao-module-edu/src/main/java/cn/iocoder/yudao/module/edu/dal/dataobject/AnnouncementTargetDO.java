package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_announcement_target")
public class AnnouncementTargetDO extends TenantBaseDO {
    private Long id;
    private Long announcementId;
    private Long classId;
    private Integer version;
    private String title;
    private String body;
    private Boolean pinned;
    private LocalDateTime publishAt;
    private Boolean withdrawn;
}
