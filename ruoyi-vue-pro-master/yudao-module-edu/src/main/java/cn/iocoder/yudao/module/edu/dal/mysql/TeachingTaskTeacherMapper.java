package cn.iocoder.yudao.module.edu.dal.mysql;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.edu.dal.dataobject.TeachingTaskTeacherDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TeachingTaskTeacherMapper extends BaseMapperX<TeachingTaskTeacherDO> {
    // 这是可编辑教师分配关系，历史保存在任务修订快照。
    @Delete("DELETE FROM edu_teaching_task_teacher WHERE task_id = #{taskId} AND tenant_id = #{tenantId}")
    void clear(@Param("taskId") Long taskId, @Param("tenantId") Long tenantId);
}
