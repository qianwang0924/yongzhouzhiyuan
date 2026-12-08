package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import cn.iocoder.yudao.module.edu.enums.ProfileKind;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_import_batch")
public class ImportBatchDO extends TenantBaseDO {
    @TableId
    private Long id;
    private Long ownerUserId;
    private ProfileKind kind;
    private Long collegeId;
    private Long unitId;
    private Boolean createAccounts;
    private String status;
    private String sourceDigest;
    private String rowsJson;
    private Integer rowCount;
    private Integer createdAccounts;
    private LocalDateTime expiresAt;
    private LocalDateTime appliedAt;
}
