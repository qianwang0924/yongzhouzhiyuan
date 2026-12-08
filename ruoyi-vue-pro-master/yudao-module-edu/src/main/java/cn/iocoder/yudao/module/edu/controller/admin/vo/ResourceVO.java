package cn.iocoder.yudao.module.edu.controller.admin.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import lombok.Data;
import lombok.EqualsAndHashCode;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

public final class ResourceVO {
    private ResourceVO() {}

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Filter extends PageParam {
        @Positive
        private Long courseId;
        @Positive
        private Long folderId;
        @Size(max = 100)
        private String keyword;
    }

    @Data
    public static class Item {
        private Long id;
        private Long parentId;
        private Boolean folder;
        private String name;
        private String mediaType;
        private Long sizeBytes;
        private LocalDateTime updateTime;
    }

    @Data
    public static class Listing {
        private boolean editable;
        private List<Item> folders;
        private PageResult<Item> entries;
    }

    @Data
    public static class Name {
        @NotBlank @Size(max = 180)
        private String name;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Folder extends Name {
        @Positive
        private Long parentId;
    }

    @Data
    public static class Selection {
        @NotEmpty @Size(max = 100)
        private List<@NotNull @Positive Long> ids;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class Move extends Selection {
        @Positive
        private Long parentId;
    }
}
