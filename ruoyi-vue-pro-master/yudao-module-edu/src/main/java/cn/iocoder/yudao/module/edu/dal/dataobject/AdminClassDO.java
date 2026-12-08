package cn.iocoder.yudao.module.edu.dal.dataobject;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@TableName("edu_admin_class")
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminClassDO extends OrganizationRecordDO {
    private Long collegeId;
    private Long majorId;
    private Long gradeLevelId;
    private String code;
}
