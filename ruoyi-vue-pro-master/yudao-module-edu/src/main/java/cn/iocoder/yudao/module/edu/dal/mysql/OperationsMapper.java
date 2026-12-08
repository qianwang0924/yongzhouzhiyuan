package cn.iocoder.yudao.module.edu.dal.mysql;

import cn.iocoder.yudao.module.edu.controller.admin.vo.OperationsVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Set;

@Mapper
public interface OperationsMapper {
    String RUNS = " FROM edu_course_offering offering JOIN edu_course c"
            + " ON c.id=offering.course_id AND c.tenant_id=offering.tenant_id AND c.deleted=0"
            + " LEFT JOIN edu_teaching_class tc ON tc.offering_id=offering.id AND tc.tenant_id=offering.tenant_id AND tc.deleted=0";
    String MEMBERS = " LEFT JOIN edu_teaching_class_member cm ON cm.teaching_class_id=tc.id"
            + " AND cm.tenant_id=tc.tenant_id AND cm.deleted=0 AND cm.status=0";
    String NAMES = " JOIN edu_org_unit college ON college.id=c.college_id AND college.tenant_id=c.tenant_id AND college.deleted=0"
            + " LEFT JOIN edu_major major ON major.id=c.major_id AND major.tenant_id=c.tenant_id AND major.deleted=0"
            + " JOIN edu_semester term ON term.id=offering.semester_id AND term.tenant_id=offering.tenant_id AND term.deleted=0";
    String FILTER = " WHERE offering.deleted=0 AND offering.status IN (0,2,3) AND offering.tenant_id=#{tenantId}"
            + " <if test='colleges != null'> AND c.college_id IN"
            + " <foreach collection='colleges' item='id' open='(' separator=',' close=')'>#{id}</foreach></if>"
            + " <if test='collegeId != null'> AND c.college_id=#{collegeId}</if>"
            + " <if test='majorId != null'> AND c.major_id=#{majorId}</if>"
            + " <if test='semesterId != null'> AND offering.semester_id=#{semesterId}</if>";
    String COUNTS = "COUNT(DISTINCT c.id) courses, COUNT(DISTINCT offering.id) offerings,"
            + " COUNT(DISTINCT tc.id) classes, COUNT(DISTINCT tc.teacher_id) teachers,"
            + " COUNT(cm.id) enrollments, COUNT(DISTINCT cm.user_id) students";

    @Select("<script>SELECT " + COUNTS + RUNS + MEMBERS + FILTER + "</script>")
    OperationsVO.Totals totals(@Param("tenantId") Long tenantId, @Param("colleges") Set<Long> colleges,
            @Param("collegeId") Long collegeId, @Param("majorId") Long majorId, @Param("semesterId") Long semesterId);

    @Select("<script>SELECT c.college_id, college.name AS college_name, c.major_id, major.name AS major_name,"
            + " offering.semester_id, term.name AS semester_name, " + COUNTS + RUNS + MEMBERS + NAMES + FILTER
            + " GROUP BY c.college_id,college.name,c.major_id,major.name,offering.semester_id,term.name"
            + " ORDER BY offering.semester_id DESC,college.name,major.name</script>")
    List<OperationsVO.Group> groups(@Param("tenantId") Long tenantId, @Param("colleges") Set<Long> colleges,
            @Param("collegeId") Long collegeId, @Param("majorId") Long majorId, @Param("semesterId") Long semesterId);

    @Select("<script>SELECT tc.teacher_id AS user_id, COALESCE(ac.nickname,ac.username) AS name,"
            + " COUNT(DISTINCT offering.id) offerings, COUNT(tc.id) classes" + RUNS
            + " LEFT JOIN system_users ac ON ac.id=tc.teacher_id AND ac.tenant_id=tc.tenant_id AND ac.deleted=0"
            + FILTER + " AND tc.teacher_id IS NOT NULL GROUP BY tc.teacher_id,ac.nickname,ac.username"
            + " ORDER BY classes DESC,tc.teacher_id LIMIT 20</script>")
    List<OperationsVO.Teacher> teachers(@Param("tenantId") Long tenantId, @Param("colleges") Set<Long> colleges,
            @Param("collegeId") Long collegeId, @Param("majorId") Long majorId, @Param("semesterId") Long semesterId);

    @Select("<script>SELECT CASE WHEN sizes.students=0 THEN 0 WHEN sizes.students &lt;= 30 THEN 1"
            + " WHEN sizes.students &lt;= 60 THEN 2 ELSE 3 END AS bucket, COUNT(*) classes"
            + " FROM (SELECT COUNT(cm.id) students" + RUNS + MEMBERS + FILTER
            + " AND tc.id IS NOT NULL GROUP BY tc.id) sizes GROUP BY bucket ORDER BY bucket</script>")
    List<OperationsVO.ClassSize> sizes(@Param("tenantId") Long tenantId, @Param("colleges") Set<Long> colleges,
            @Param("collegeId") Long collegeId, @Param("majorId") Long majorId, @Param("semesterId") Long semesterId);
}
