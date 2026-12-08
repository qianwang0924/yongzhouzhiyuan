package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_course_invitation")
public class CourseInvitationDO extends TenantBaseDO {
    private Long id;
    private Long teachingClassId;
    private String codeDigest;
    private LocalDateTime expiresAt;
    private Integer useLimit;
    private Integer usedCount;
    private Boolean approvalRequired;
    private Integer status;
}
