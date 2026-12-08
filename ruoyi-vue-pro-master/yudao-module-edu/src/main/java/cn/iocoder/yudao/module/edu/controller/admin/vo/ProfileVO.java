package cn.iocoder.yudao.module.edu.controller.admin.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.module.edu.enums.ProfileKind;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;

public final class ProfileVO {
    private ProfileVO() {
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Filter extends PageParam {
        @Positive private Long userId;
        @Size(max = 32)
        private String code;
        @Positive
        private Long collegeId;
        @Min(0)
        @Max(2)
        private Integer status;
    }

    @Data
    public static class Fields {
        @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]{0,31}")
        private String code;
        @Size(max = 80)
        private String title;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Create extends Fields {
        @NotNull
        @Positive
        private Long userId;
        @Positive
        private Long collegeId;
        @Positive
        private Long unitId;
    }

    @Data
    public static class Transfer {
        @Positive
        private Long collegeId;
        @Positive
        private Long unitId;
        @NotBlank
        @Size(max = 300)
        private String reason;
    }

    public enum StateAction {
        ENABLE,
        DISABLE,
        ARCHIVE
    }

    @Data
    public static class StateChange {
        @NotNull
        private StateAction action;
        @NotBlank
        @Size(max = 300)
        private String reason;
    }

    @Data
    public static class Record {
        private Long id;
        private Long userId;
        private String username;
        private String nickname;
        private String code;
        private String title;
        private Long collegeId;
        private String collegeName;
        private Long unitId;
        private String unitName;
        private Integer status;
    }

    @Data
    public static class History {
        private Long id;
        private ProfileKind kind;
        private String event;
        private String orgBefore;
        private String orgAfter;
        private Integer fromStatus;
        private Integer toStatus;
        private LocalDateTime effectiveAt;
        private String reason;
        private String creator;
    }
}
