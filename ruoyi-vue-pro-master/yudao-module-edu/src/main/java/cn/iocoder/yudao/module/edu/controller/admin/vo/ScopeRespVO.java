package cn.iocoder.yudao.module.edu.controller.admin.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ScopeRespVO {
    private Long id;
    private Long roleId;
    private String permission;
    private Long academicYearId;
    private Long collegeId;
    private LocalDateTime expiresAt;
    private LocalDateTime revokedAt;
    private LocalDateTime createTime;
    private String creator;
    private String updater;
}
