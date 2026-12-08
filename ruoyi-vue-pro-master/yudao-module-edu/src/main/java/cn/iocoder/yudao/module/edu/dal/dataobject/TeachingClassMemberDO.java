package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_teaching_class_member")
public class TeachingClassMemberDO extends TenantBaseDO {
    private Long id;
    private Long teachingClassId;
    private Long userId;
    private Long studentId;
    private Long adminClassId;
    private Integer status;
    private String joinMethod;
    private LocalDateTime joinedAt;
}
