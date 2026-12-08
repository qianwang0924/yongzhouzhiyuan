package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@TableName("edu_org_scope_assignment")
@Data
@EqualsAndHashCode(callSuper = true)
public class OrgScopeAssignmentDO extends TenantBaseDO {
    @TableId
    private Long id;
    private Long roleId;
    private String permission;
    private Long collegeId;
    private LocalDateTime expiresAt;
    private LocalDateTime revokedAt;
}
