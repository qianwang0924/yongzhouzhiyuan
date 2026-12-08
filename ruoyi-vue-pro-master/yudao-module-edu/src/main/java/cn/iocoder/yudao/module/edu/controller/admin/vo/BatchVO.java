package cn.iocoder.yudao.module.edu.controller.admin.vo;

import cn.iocoder.yudao.module.edu.enums.ProfileKind;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

public final class BatchVO {
    private BatchVO() {
    }

    @Data
    public static class Row {
        private int line;
        private String username;
        private String code;
        private String title;
        private String name;
        private Long accountId;
        private Long accountDeptId;
        private String error;
    }

    @Data
    public static class Issue {
        private int line;
        private String error;
    }

    @Data
    public static class Result {
        private Long id;
        private ProfileKind kind;
        private Long collegeId;
        private Long unitId;
        private Boolean createAccounts;
        private String status;
        private Integer rowCount;
        private Integer createdAccounts;
        private LocalDateTime createTime;
        private LocalDateTime expiresAt;
        private LocalDateTime appliedAt;
        private List<Issue> issues;
    }
}
