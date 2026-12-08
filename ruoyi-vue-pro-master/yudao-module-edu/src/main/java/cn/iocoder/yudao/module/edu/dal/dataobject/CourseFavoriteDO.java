package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@TableName("edu_course_favorite")
@Data
@EqualsAndHashCode(callSuper = true)
public class CourseFavoriteDO extends TenantBaseDO {
    private Long id;
    private Long courseId;
    private Long userId;
    private Boolean active;
}
