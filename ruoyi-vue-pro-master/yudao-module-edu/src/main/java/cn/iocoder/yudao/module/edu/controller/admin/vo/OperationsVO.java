package cn.iocoder.yudao.module.edu.controller.admin.vo;

import lombok.Data;

import java.util.Collections;
import java.util.List;

public final class OperationsVO {
    private OperationsVO() {}

    @Data
    public static class Totals {
        private long courses;
        private long offerings;
        private long classes;
        private long teachers;
        private long enrollments;
        private long students;
    }

    @Data
    public static class Group extends Totals {
        private Long collegeId;
        private String collegeName;
        private Long majorId;
        private String majorName;
        private Long semesterId;
        private String semesterName;
    }

    @Data
    public static class Teacher {
        private Long userId;
        private String name;
        private long offerings;
        private long classes;
    }

    @Data
    public static class ClassSize {
        private int bucket;
        private long classes;
    }

    @Data
    public static class Report {
        private Totals totals = new Totals();
        private List<Group> groups = Collections.emptyList();
        private List<Teacher> teachers = Collections.emptyList();
        private List<ClassSize> sizes = Collections.emptyList();
    }

    @Data
    public static class Overview {
        private Long semesterId;
        private String semesterName;
        private Totals totals;
    }
}
