package cn.iocoder.yudao.module.edu.enums;

import cn.iocoder.yudao.framework.common.exception.ErrorCode;

public interface EduErrors {
    ErrorCode RECORD_NOT_FOUND = new ErrorCode(1_090_001_000, "教学记录不存在");
    ErrorCode DATE_RANGE = new ErrorCode(1_090_001_001, "开始日期应早于结束日期，学期应在所属学年内");
    ErrorCode DUPLICATE = new ErrorCode(1_090_001_002, "编号、名称或授权已存在");
    ErrorCode INVALID_STATE = new ErrorCode(1_090_001_003, "当前状态下无法执行该操作");
    ErrorCode YEAR_HAS_TERMS = new ErrorCode(1_090_001_004, "请先归档该学年的全部学期");
    ErrorCode INVALID_GRANT = new ErrorCode(1_090_001_005, "请选择有效角色、已分配的功能权限和合法范围");
    ErrorCode CURRENT_CONFLICT = new ErrorCode(1_090_001_006, "当前学期已发生变更，请刷新后重试");
    ErrorCode ORGANIZATION_INPUT = new ErrorCode(1_090_002_000, "请检查组织编号及所属关系");
    ErrorCode ORGANIZATION_PARENT = new ErrorCode(1_090_002_001, "关联记录须属于本租户且处于启用状态");
    ErrorCode ORGANIZATION_DEPENDENCY = new ErrorCode(1_090_002_002, "请先停用仍在使用的下级组织");
    ErrorCode ORGANIZATION_DEPT = new ErrorCode(1_090_002_003, "请选择有效的系统部门，教研室须绑定学院部门的直属下级");
    ErrorCode PROFILE_INPUT = new ErrorCode(1_090_003_000, "请检查档案类型及所属组织");
    ErrorCode PROFILE_ACCOUNT = new ErrorCode(1_090_003_001, "无法绑定该账号，请选择权限范围内的有效系统账号");
    ErrorCode PROFILE_DUPLICATE = new ErrorCode(1_090_003_002, "该账号或工号、学号已存在同类型档案");
    ErrorCode ORGANIZATION_PROFILE_DEPENDENCY = new ErrorCode(1_090_003_003, "请先处理该组织内的有效师生档案");
    ErrorCode BATCH_FILE = new ErrorCode(1_090_004_000, "请选择正确的 XLSX 模板，最多 200 行，文件不超过 2 MB");
    ErrorCode BATCH_STATE = new ErrorCode(1_090_004_001, "该批次不可提交，请重新上传预检");
    ErrorCode BATCH_CHANGED = new ErrorCode(1_090_004_002, "预检后数据发生变化，整批未写入，请重新预检");
    ErrorCode EXPORT_LIMIT = new ErrorCode(1_090_004_003, "导出超过 5000 条，请缩小筛选范围");
    ErrorCode COURSE_OWNER = new ErrorCode(1_090_005_000, "请选择目标学院中可用的负责人账号");
    ErrorCode COURSE_COVER = new ErrorCode(1_090_005_001, "请选择 5 MB 以内的 PNG 或 JPEG 图片，宽高须在 4096 像素以内");
    ErrorCode RESOURCE_INPUT = new ErrorCode(1_090_008_000, "请检查文件名称、格式或大小，单个文件上限为 12 MB");
    ErrorCode RESOURCE_FOLDER = new ErrorCode(1_090_008_001, "请选择有效目录。目录不能移动到自身或下级，删除前须先清空");
    ErrorCode CHAPTER_INPUT = new ErrorCode(1_090_009_000, "请检查章节结构、内容块和开放时间");
    ErrorCode CHAPTER_VERSION = new ErrorCode(1_090_009_001, "章节发布版本已变更，请刷新后继续学习");
    ErrorCode RUN_ACTIVE = new ErrorCode(1_090_006_000, "请先结束当前开课或解除校历冲突");
    ErrorCode CLASS_CAPACITY = new ErrorCode(1_090_006_001, "名单人数超过教学班容量");
    ErrorCode INVITE_UNAVAILABLE = new ErrorCode(1_090_007_000, "邀请码不存在、已失效或没有剩余名额");
    ErrorCode TEACHING_TASK_DUPLICATE = new ErrorCode(1_090_010_000, "该学期、标准课程和行政班的教学任务已存在");
    ErrorCode TEACHING_TASK_INPUT = new ErrorCode(1_090_010_001, "请检查学期、课程、组织、教师及教学周");
    ErrorCode TEACHING_TASK_REVISION = new ErrorCode(1_090_010_002, "教学任务已被更新，请刷新后重试");
    ErrorCode TEACHING_TASK_UNASSIGNED = new ErrorCode(1_090_010_003, "请在提交审核前分配任课教师");
    ErrorCode TEACHING_TASK_REASON = new ErrorCode(1_090_010_004, "请填写退回原因");
}
