package cn.iocoder.yudao.module.edu.dal.dataobject;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@TableName("edu_grade_level")
@Data
@EqualsAndHashCode(callSuper = true)
public class GradeLevelDO extends OrganizationRecordDO {
    private Integer entryYear;
}
