package cn.iocoder.yudao.module.edu.controller.admin.vo;

import lombok.Data;
import javax.validation.constraints.*;
import java.time.LocalDateTime;

public final class InvitationVO {
    private InvitationVO() {}

    @Data
    public static class Create {
        @NotNull @Min(1) @Max(720)
        private Integer hours;
        @NotNull @Min(1) @Max(10000)
        private Integer useLimit;
        private boolean approvalRequired;
    }

    @Data
    public static class Code {
        @NotBlank @Pattern(regexp = "[a-zA-Z0-9_-]{22}")
        private String code;
    }

    @Data
    public static class Record {
        private Long id;
        private LocalDateTime expiresAt;
        private Integer useLimit;
        private Integer usedCount;
        private Boolean approvalRequired;
        private Integer status;
        private String code;
    }

    @Data
    public static class Application {
        private Long id;
        private Long classId;
        private String className;
        private String courseName;
        private String studentName;
        private Integer status;
        private LocalDateTime createTime;
        private LocalDateTime decidedAt;
    }

    @Data
    public static class LearningCourse {
        private Long classId;
        private String className;
        private String courseName;
        private String courseCode;
        private String teacherName;
        private String offeringName;
        private Long semesterId;
        private String semesterName;
        private String coverUrl;
        private String description;
        private int status;
        private boolean approvalRequired;
    }
}
