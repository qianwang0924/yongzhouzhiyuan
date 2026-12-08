package cn.iocoder.yudao.module.edu.enums;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class EduPermission {
    public static final String LIST = "edu:calendar:list";
    public static final String QUERY = "edu:calendar:query";
    public static final String ADD = "edu:calendar:add";
    public static final String EDIT = "edu:calendar:edit";
    public static final String ACTIVATE = "edu:calendar:activate";
    public static final String ARCHIVE = "edu:calendar:archive";
    public static final String SCOPE_LIST = "edu:scope:list";
    public static final String SCOPE_GRANT = "edu:scope:grant";
    public static final String SCOPE_REVOKE = "edu:scope:revoke";
    public static final String ORG_LIST = "edu:org:list";
    public static final String ORG_QUERY = "edu:org:query";
    public static final String ORG_ADD = "edu:org:add";
    public static final String ORG_EDIT = "edu:org:edit";
    public static final String ORG_DISABLE = "edu:org:disable";
    public static final String ORG_STATS = "edu:org:stats";
    public static final String PROFILE_LIST = "edu:profile:list";
    public static final String PROFILE_QUERY = "edu:profile:query";
    public static final String PROFILE_ADD = "edu:profile:add";
    public static final String PROFILE_EDIT = "edu:profile:edit";
    public static final String PROFILE_TRANSFER = "edu:profile:transfer";
    public static final String PROFILE_STATE = "edu:profile:state";
    public static final String BATCH_LIST = "edu:batch:list";
    public static final String BATCH_VALIDATE = "edu:batch:validate";
    public static final String BATCH_COMMIT = "edu:batch:commit";
    public static final String BATCH_EXPORT = "edu:batch:export";
    public static final String BATCH_ACCOUNT = "edu:batch:account";
    public static final String COURSE_LIST = "edu:course:list";
    public static final String COURSE_QUERY = "edu:course:query";
    public static final String COURSE_ADD = "edu:course:add";
    public static final String COURSE_EDIT = "edu:course:edit";
    public static final String COURSE_COPY = "edu:course:copy";
    public static final String COURSE_ARCHIVE = "edu:course:archive";
    public static final String COURSE_TEAM = "edu:course:team";
    public static final String COURSE_FAVORITE = "edu:course:favorite";
    public static final String WORKSPACE_TEACHING = "edu:workspace:teaching";
    public static final String OFFERING_LIST = "edu:offering:list";
    public static final String OFFERING_EDIT = "edu:offering:edit";
    public static final String OFFERING_STATE = "edu:offering:state";
    public static final String CLASS_LIST = "edu:class:list";
    public static final String CLASS_EDIT = "edu:class:edit";
    public static final String CLASS_MEMBERS = "edu:class:members";
    public static final String CLASS_ROSTER = "edu:class:roster";
    public static final String CLASS_EXPORT = "edu:class:export";
    public static final String CLASS_TRANSFER = "edu:class:transfer";
    public static final String CLASS_MERGE = "edu:class:merge";
    public static final String OPERATIONS_QUERY = "edu:operations:query";
    public static final String RESOURCE_PERSONAL = "edu:resource:personal";
    public static final String RESOURCE_COURSE = "edu:course:resources";
    public static final String RESOURCE_COURSE_EDIT = "edu:course:resources-edit";
    public static final String CHAPTER_QUERY = "edu:chapter:query";
    public static final String CHAPTER_EDIT = "edu:chapter:edit";
    public static final String CHAPTER_PUBLISH = "edu:chapter:publish";
    public static final String CHAPTER_PROGRESS = "edu:chapter:progress";
    public static final String CHAPTER_LEARN = "edu:chapter:learn";
    public static final String ANNOUNCEMENT_QUERY = "edu:announcement:query";
    public static final String ANNOUNCEMENT_EDIT = "edu:announcement:edit";
    public static final String ANNOUNCEMENT_PUBLISH = "edu:announcement:publish";
    public static final String ANNOUNCEMENT_STATS = "edu:announcement:stats";
    public static final String ANNOUNCEMENT_READ = "edu:announcement:read";
    public static final String STANDARD_COURSE_QUERY = "edu:standard-course:query";
    public static final String STANDARD_COURSE_EDIT = "edu:standard-course:edit";
    public static final String TEACHING_TASK_QUERY = "edu:teaching-task:query";
    public static final String TEACHING_TASK_EDIT = "edu:teaching-task:edit";
    public static final String TEACHING_TASK_SUBMIT = "edu:teaching-task:submit";
    public static final String TEACHING_TASK_REVIEW = "edu:teaching-task:review";
    public static final String TEACHING_TASK_EXPORT = "edu:teaching-task:export";
    public static final String WORKSPACE_LEARNING = "edu:workspace:learning";
    public static final String INVITE_LIST = "edu:invite:list";
    public static final String INVITE_EDIT = "edu:invite:edit";
    public static final String INVITE_APPROVE = "edu:invite:approve";
    public static final String INVITE_JOIN = "edu:invite:join";
    public static final List<String> CALENDAR = Collections.unmodifiableList(
            Arrays.asList(LIST, QUERY, ADD, EDIT, ACTIVATE, ARCHIVE));
    public static final List<String> ORGANIZATION = Collections.unmodifiableList(
            Arrays.asList(ORG_LIST, ORG_QUERY, ORG_ADD, ORG_EDIT, ORG_DISABLE, ORG_STATS));
    public static final List<String> COLLEGE_SCOPED;

    static {
        List<String> permissions = new ArrayList<>(ORGANIZATION);
        permissions.addAll(Arrays.asList(PROFILE_LIST, PROFILE_QUERY, PROFILE_ADD, PROFILE_EDIT, PROFILE_TRANSFER, PROFILE_STATE));
        permissions.addAll(Arrays.asList(BATCH_LIST, BATCH_VALIDATE, BATCH_COMMIT, BATCH_EXPORT, BATCH_ACCOUNT));
        permissions.addAll(Arrays.asList(COURSE_LIST, COURSE_QUERY, COURSE_ADD, COURSE_EDIT,
                COURSE_COPY, COURSE_ARCHIVE, COURSE_TEAM, COURSE_FAVORITE));
        permissions.addAll(Arrays.asList(OFFERING_LIST, OFFERING_EDIT, OFFERING_STATE, CLASS_LIST,
                CLASS_EDIT, CLASS_MEMBERS, CLASS_ROSTER, CLASS_EXPORT, CLASS_TRANSFER, CLASS_MERGE,
                INVITE_LIST, INVITE_EDIT, INVITE_APPROVE, OPERATIONS_QUERY, RESOURCE_COURSE, RESOURCE_COURSE_EDIT,
                CHAPTER_QUERY, CHAPTER_EDIT, CHAPTER_PUBLISH, CHAPTER_PROGRESS,
                ANNOUNCEMENT_QUERY, ANNOUNCEMENT_EDIT, ANNOUNCEMENT_PUBLISH, ANNOUNCEMENT_STATS));
        COLLEGE_SCOPED = Collections.unmodifiableList(permissions);
    }

    private EduPermission() {
    }
}
