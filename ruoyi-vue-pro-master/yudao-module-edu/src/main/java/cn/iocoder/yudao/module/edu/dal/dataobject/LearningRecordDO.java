package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_learning_record")
public class LearningRecordDO extends TenantBaseDO {
    private Long id;
    private Long chapterId;
    private Long classId;
    private Long releaseId;
    private Long userId;
    private LocalDateTime lastOpenedAt;
    private LocalDateTime completedAt;
}
