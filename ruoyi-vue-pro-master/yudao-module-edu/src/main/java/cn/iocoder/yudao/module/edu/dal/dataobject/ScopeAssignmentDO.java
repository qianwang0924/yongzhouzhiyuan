package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@TableName("edu_scope_assignment")
@Data
@EqualsAndHashCode(callSuper = true)
public class ScopeAssignmentDO extends TenantBaseDO {
    @TableId
    private Long id;
    private Long roleId;
    private String permission;
    // 0 表示租户范围，其余为真实学年 ID。
    private Long academicYearId;
    private LocalDateTime expiresAt;
    private LocalDateTime revokedAt;
}
