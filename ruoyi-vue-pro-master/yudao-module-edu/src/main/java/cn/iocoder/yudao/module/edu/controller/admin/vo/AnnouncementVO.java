package cn.iocoder.yudao.module.edu.controller.admin.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;

public final class AnnouncementVO {
    private AnnouncementVO() {}

    @Data
    public static class Draft {
        @NotBlank @Size(max = 140)
        private String title;
        @NotBlank @Size(max = 8000)
        private String body;
        @NotNull
        private Boolean pinned;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Record extends Draft {
        private Long id;
        private int releaseNumber;
        private LocalDateTime updateTime;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Publish extends ChapterVO.Audience {
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime publishAt;
    }

    @Data
    public static class StudentNotice {
        private Long id;
        private String title;
        private String body;
        private Boolean pinned;
        private Boolean read;
        private LocalDateTime publishAt;
    }

    @Data
    public static class Stats {
        private int version;
        private long readers;
        private int audience;
        private LocalDateTime publishAt;
    }
}
