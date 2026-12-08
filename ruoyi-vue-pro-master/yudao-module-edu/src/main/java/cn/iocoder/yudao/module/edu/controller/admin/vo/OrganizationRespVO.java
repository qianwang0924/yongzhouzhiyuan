package cn.iocoder.yudao.module.edu.controller.admin.vo;

import lombok.Data;

@Data
public class OrganizationRespVO {
    private Long id;
    private String name;
    private String code;
    private Integer status;
    private Integer entryYear;
    private Long deptId;
    private String deptName;
    private Long collegeId;
    private String collegeName;
    private Long majorId;
    private String majorName;
    private Long gradeLevelId;
    private String gradeName;
}
