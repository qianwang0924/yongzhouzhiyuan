package cn.iocoder.yudao.module.edu.controller.admin.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class TeachingRunVO {
    private TeachingRunVO() {}

    @Data
    public static class OfferingForm {
        @NotNull @Positive
        private Long semesterId;
        @Positive
        private Long ownerId;
        @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]{0,31}")
        private String code;
        @NotBlank @Size(max = 120)
        private String name;
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate startsAt;
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate endsAt;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Offering extends OfferingForm {
        private Long id;
        private Long courseId;
        private String semesterName;
        private String ownerName;
        private int status;
        private boolean editable;
        private boolean canChangeState;
        private boolean canViewClasses;
        private boolean canCreateClass;
    }

    @Data
    public static class ClassForm {
        @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]{0,31}")
        private String code;
        @NotBlank @Size(max = 120)
        private String name;
        @Positive
        private Long teacherId;
        @Positive
        private Long assistantId;
        @NotNull @Min(1) @Max(10000)
        private Integer capacity;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class ClassRecord extends ClassForm {
        private Long id;
        private Long offeringId;
        private Integer status;
        private String teacherName;
        private String assistantName;
        private Long studentCount;
        private boolean editable;
        private boolean rosterVisible;
        private boolean rosterEditable;
        private boolean rosterExportable;
        private boolean transferable;
        private boolean mergeable;
        private boolean invitationsVisible;
        private boolean invitationsEditable;
        private boolean approvable;
    }

    @Data
    public static class Semester {
        private Long id;
        private String name;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate startsAt;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate endsAt;
        private Boolean currentFlag;
    }

    @Data
    public static class AssignedOffering {
        private Long id;
        private Long courseId;
        private String courseName;
        private String coverUrl;
        private String name;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate startsAt;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate endsAt;
        private Integer status;
    }

    @Data
    public static class MyClass {
        private Long id;
        private Long courseId;
        private Long offeringId;
        private Long semesterId;
        private String name;
        private String courseName;
        private String offeringName;
        private String semesterName;
        private Integer capacity;
        private long studentCount;
        private int status;
        private boolean rosterVisible;
        private boolean rosterEditable;
        private boolean rosterExportable;
        private boolean transferable;
        private boolean mergeable;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class MemberFilter extends PageParam {
        @Size(max = 100)
        private String keyword;
        @Positive
        private Long adminClassId;
    }

    @Data
    public static class RosterChange {
        @Positive
        private Long adminClassId;
        @Size(max = 1000)
        private List<@Positive Long> studentIds;
    }

    @Data
    public static class AdjustmentForm {
        @NotNull @Positive
        private Long targetClassId;
        @NotBlank @Size(max = 240)
        private String reason;
        @Size(max = 1000)
        private List<@NotNull @Positive Long> memberIds;
    }

    @Data
    public static class Adjustment {
        private Long id;
        private String sourceName;
        private String targetName;
        private String operation;
        private String reason;
        private Integer movedCount;
        private Integer duplicateCount;
        private LocalDateTime createTime;
    }

    @Data
    public static class Member {
        private Long id;
        private Long studentId;
        private Long userId;
        private String name;
        private String studentCode;
        private String adminClassName;
        private LocalDateTime joinedAt;
        private String joinMethod;
        private Integer status;
    }
}
