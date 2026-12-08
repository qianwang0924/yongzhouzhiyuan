package cn.iocoder.yudao.module.edu.controller.admin.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.fasterxml.jackson.annotation.JsonFormat;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

public final class ChapterVO {
    private ChapterVO() {}

    public enum BlockKind { RICH_TEXT, CODE, LINK, FILE }
    public enum Placement { BEFORE, AFTER, INSIDE }

    @Data
    public static class Block {
        @NotNull
        private BlockKind kind;
        @Size(max = 120)
        private String label;
        @Size(max = 16000)
        private String content;
        @Positive
        private Long resourceId;
        private String resourceName;
        private String mediaType;
    }

    @Data
    public static class Draft {
        @NotBlank @Size(max = 140)
        private String title;
        @Positive
        private Long parentId;
        @NotNull @Size(max = 20)
        private List<@NotNull @Valid Block> blocks;
    }

    @Data
    public static class Node {
        private Long id;
        private Long parentId;
        private String title;
        private int sortOrder;
        private boolean published;
        private boolean completed;
        private LocalDateTime lastOpenedAt;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Detail extends Node {
        private Integer version;
        private List<Block> blocks;
    }

    @Data
    public static class Move {
        @Positive
        private Long targetId;
        @NotNull
        private Placement placement;
    }

    @Data
    public static class Audience {
        @NotEmpty @Size(max = 100)
        private List<@NotNull @Positive Long> classIds;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Publish extends Audience {
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime opensAt;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime closesAt;
    }

    @Data
    public static class ClassOption {
        private Long id;
        private String name;
        private String offering;
    }

    @Data
    public static class Progress {
        private Long userId;
        private String name;
        private String chapter;
        private int version;
        private LocalDateTime lastOpenedAt;
        private LocalDateTime completedAt;
    }
}
