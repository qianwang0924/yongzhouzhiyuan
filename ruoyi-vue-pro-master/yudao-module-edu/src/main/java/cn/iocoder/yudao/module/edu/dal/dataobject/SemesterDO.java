package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

@TableName("edu_semester")
@Data
@EqualsAndHashCode(callSuper = true)
public class SemesterDO extends TenantBaseDO {
    @TableId
    private Long id;
    private Long academicYearId;
    private String code;
    private String name;
    private LocalDate startsAt;
    private LocalDate endsAt;
    private Integer status;
    private Boolean currentFlag;
}
