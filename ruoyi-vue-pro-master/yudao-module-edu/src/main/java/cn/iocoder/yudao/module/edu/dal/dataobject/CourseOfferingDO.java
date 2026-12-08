package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_course_offering")
public class CourseOfferingDO extends TenantBaseDO {
    private Long id;
    private Long courseId;
    private Long semesterId;
    private Long ownerId;
    private String code;
    private String name;
    private LocalDate startsAt;
    private LocalDate endsAt;
    private Integer status;
}
