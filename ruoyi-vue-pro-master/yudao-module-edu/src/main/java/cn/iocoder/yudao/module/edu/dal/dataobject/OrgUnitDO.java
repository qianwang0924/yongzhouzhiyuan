package cn.iocoder.yudao.module.edu.dal.dataobject;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@TableName("edu_org_unit")
@Data
@EqualsAndHashCode(callSuper = true)
public class OrgUnitDO extends OrganizationRecordDO {
    private Long deptId;
    private Long parentId;
    private Integer kind;
    private String code;
}
