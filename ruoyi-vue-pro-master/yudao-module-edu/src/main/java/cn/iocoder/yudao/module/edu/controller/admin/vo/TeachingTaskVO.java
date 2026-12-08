package cn.iocoder.yudao.module.edu.controller.admin.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class TeachingTaskVO {
    private TeachingTaskVO() {
    }

    @Data
    public static class Filter extends PageParam {
        @Positive private Long semesterId;
        @Positive private Long collegeId;
        @Positive private Long officeId;
        @Positive private Long majorId;
        @Positive private Long gradeId;
        @Positive private Long adminClassId;
        @Min(0) @Max(3) private Integer status;
        private Boolean unassigned;
        @Size(max = 120) private String keyword;
    }

    @Data
    public static class Form {
        @NotNull @Positive private Long semesterId;
        @NotNull @Positive private Long standardCourseId;
        @NotNull @Positive private Long unitId;
        @NotNull @Positive private Long adminClassId;
        @NotNull @Size(max = 20) private List<@NotNull @Positive Long> teacherIds = new ArrayList<>();
        @Min(1) @Max(168) private Integer weeklyHours;
        @Min(1) @Max(9999) private Integer plannedHours;
        @Min(1) @Max(53) private Integer startWeek;
        @Min(1) @Max(53) private Integer endWeek;
        @Size(max = 500) private String remark;
        @Positive private Integer revision;
    }

    @Data
    public static class Step {
        @NotNull @Positive private Integer revision;
        @Size(max = 300) private String reason;
    }

    @Data
    public static class Row extends Form {
        private Long id;
        private Long collegeId;
        private String code;
        private String semesterName;
        private String courseName;
        private String collegeName;
        private String unitName;
        private String className;
        private List<Option> teachers;
        private Integer status;
        private LocalDateTime updateTime;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Option {
        private Long id;
        private String label;
        private Long parentId;
    }

    @Data
    public static class Event {
        private Long actorId;
        private Integer revision;
        private String action;
        private String reason;
        private Row snapshot;
        private LocalDateTime createTime;
    }
}
