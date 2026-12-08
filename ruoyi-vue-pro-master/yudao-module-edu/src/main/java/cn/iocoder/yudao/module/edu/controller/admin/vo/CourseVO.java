package cn.iocoder.yudao.module.edu.controller.admin.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

public final class CourseVO {
    private CourseVO() {}

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Filter extends PageParam {
        @Size(max = 120)
        private String keyword;
        @Size(max = 40)
        private String category;
        @Positive
        private Long collegeId;
        @Positive
        private Long majorId;
        @Min(0) @Max(2)
        private Integer status;
        private View view = View.ALL;
    }

    public enum View { ALL, MINE, OWNER, TEAM, FAVORITE }

    @Data
    public static class Form {
        @NotNull @Positive
        private Long collegeId;
        @Positive
        private Long majorId;
        @Pattern(regexp = "[a-zA-Z0-9][a-zA-Z0-9_-]{0,31}")
        private String code;
        @NotBlank @Size(max = 120)
        private String name;
        @Positive
        private Long ownerId;
        @Size(max = 4000)
        private String description;
        @Size(max = 40)
        private String category;
        @DecimalMin("0.0") @DecimalMax("999.9") @Digits(integer = 3, fraction = 1)
        private BigDecimal credits;
        @Min(0) @Max(9999)
        private Integer hours;
        @Size(max = 150)
        private String tags;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Record extends Form {
        private Long id;
        private String ownerName;
        private String collegeName;
        private String majorName;
        private String coverUrl;
        private Integer status;
        private LocalDateTime createTime;
        private LocalDateTime updateTime;
        private boolean favorite;
        private Set<String> actions;
    }

    @Data
    public static class Copy {
        @Pattern(regexp = "[a-zA-Z0-9][a-zA-Z0-9_-]{0,31}")
        private String code;
        @NotBlank @Size(max = 120)
        private String name;
        @Positive
        private Long ownerId;
    }

    public enum Identity { CONTRIBUTOR, INSTRUCTOR, ASSISTANT }

    @Data
    public static class Member {
        @NotNull @Positive
        private Long userId;
        @NotNull
        private Identity identity;
    }

    @Data
    public static class MemberRecord {
        private Long userId;
        private String name;
        private String identity;
    }
}
