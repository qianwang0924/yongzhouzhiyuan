package cn.iocoder.yudao.module.edu.dal.mysql;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.edu.dal.dataobject.ResourceEntryDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ResourceEntryMapper extends BaseMapperX<ResourceEntryDO> {
    @Select("SELECT entry.* FROM edu_resource_entry entry JOIN edu_resource_library library"
            + " ON library.id=entry.library_id AND library.tenant_id=entry.tenant_id AND library.deleted=0"
            + " WHERE entry.id=#{id} AND entry.folder=0 AND library.kind='COURSE' AND library.scope_id=#{courseId}")
    ResourceEntryDO selectPublishedFile(@Param("courseId") Long courseId, @Param("id") Long id);
}
