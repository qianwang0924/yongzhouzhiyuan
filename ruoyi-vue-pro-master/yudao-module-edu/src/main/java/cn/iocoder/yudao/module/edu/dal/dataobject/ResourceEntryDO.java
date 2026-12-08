package cn.iocoder.yudao.module.edu.dal.dataobject;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("edu_resource_entry")
public class ResourceEntryDO extends TenantBaseDO {
    private Long id;
    private Long libraryId;
    private Long parentId;
    private Boolean folder;
    private String name;
    private String storageKey;
    private String mediaType;
    private Long sizeBytes;
}
