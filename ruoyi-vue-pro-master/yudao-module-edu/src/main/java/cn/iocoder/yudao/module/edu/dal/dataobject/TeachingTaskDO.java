package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_teaching_task")
public class TeachingTaskDO extends TenantBaseDO {
    private Long id;
    private String code;
    private Long semesterId;
    private Long standardCourseId;
    private Long unitId;
    private Long collegeId;
    private Long adminClassId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer weeklyHours;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer plannedHours;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer startWeek;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer endWeek;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    private Integer status;
    private Integer revision;
}
