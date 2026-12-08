package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public abstract class ProfileDO extends TenantBaseDO {
    @TableId
    private Long id;
    private Long userId;
    private String code;
    private Long collegeId;
    private Integer status;
}
