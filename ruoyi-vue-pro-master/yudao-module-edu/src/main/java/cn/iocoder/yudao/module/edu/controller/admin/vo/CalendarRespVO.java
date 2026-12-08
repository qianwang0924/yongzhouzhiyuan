package cn.iocoder.yudao.module.edu.controller.admin.vo;

import lombok.Data;

import java.time.LocalDate;

@Data
public class CalendarRespVO {
    private Long id;
    private Long academicYearId;
    private String code;
    private String name;
    private LocalDate startsAt;
    private LocalDate endsAt;
    private Integer status;
    private Boolean currentFlag;
}
