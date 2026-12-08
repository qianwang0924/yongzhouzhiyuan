package cn.iocoder.yudao.module.edu.dal.dataobject;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@TableName("edu_major")
@Data
@EqualsAndHashCode(callSuper = true)
public class MajorDO extends OrganizationRecordDO {
    private Long collegeId;
    private String code;
}
