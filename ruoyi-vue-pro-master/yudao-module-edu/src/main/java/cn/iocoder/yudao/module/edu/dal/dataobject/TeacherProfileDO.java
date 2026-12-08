package cn.iocoder.yudao.module.edu.dal.dataobject;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_teacher_profile")
public class TeacherProfileDO extends ProfileDO {
    private Long officeId;
    private String title;
}
