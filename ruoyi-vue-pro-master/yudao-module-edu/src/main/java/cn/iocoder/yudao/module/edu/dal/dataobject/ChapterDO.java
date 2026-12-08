package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_chapter")
public class ChapterDO extends TenantBaseDO {
    private Long id;
    private Long courseId;
    private Long parentId;
    private Integer sortOrder;
    private String title;
    private String blocksJson;
    private Integer releaseNumber;
}
