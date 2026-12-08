package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_announcement")
public class AnnouncementDO extends TenantBaseDO {
    private Long id;
    private Long courseId;
    private String title;
    private String body;
    private Boolean pinned;
    private Integer releaseNumber;
}
