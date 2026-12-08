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
@TableName("edu_profile_history")
public class ProfileHistoryDO extends TenantBaseDO {
    @TableId
    private Long id;
    private ProfileKind kind;
    private Long profileId;
    private String event;
    private Long fromCollegeId;
    private Long toCollegeId;
    private Long fromOrgId;
    private Long toOrgId;
    private Integer fromStatus;
    private Integer toStatus;
    private String orgBefore;
    private String orgAfter;
    private LocalDateTime effectiveAt;
    private String reason;
}
