package cn.iocoder.yudao.module.edu.service.course;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.edu.controller.admin.vo.StandardCourseVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.StandardCourseDO;
import cn.iocoder.yudao.module.edu.dal.mysql.StandardCourseMapper;
import cn.iocoder.yudao.module.edu.service.EducationCode;
import cn.iocoder.yudao.module.edu.service.permission.EducationAuthorizationService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.DUPLICATE;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.RECORD_NOT_FOUND;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.STANDARD_COURSE_EDIT;
import static cn.iocoder.yudao.module.edu.enums.EduPermission.STANDARD_COURSE_QUERY;

@Service
@RequiredArgsConstructor
public class StandardCourseService {
    private final StandardCourseMapper catalog;
    private final EducationAuthorizationService authorization;

    public PageResult<StandardCourseVO.Record> page(StandardCourseVO.Filter filter) {
        authorization.requireFunction(STANDARD_COURSE_QUERY);
        String keyword = filter.getKeyword() == null ? "" : filter.getKeyword().trim();
        return BeanUtils.toBean(catalog.selectPage(filter, Wrappers.lambdaQuery(StandardCourseDO.class)
                .eq(filter.getStatus() != null, StandardCourseDO::getStatus, filter.getStatus())
                .and(!keyword.isEmpty(), q -> q.like(StandardCourseDO::getName, keyword)
                        .or().like(StandardCourseDO::getCode, keyword))
                .orderByDesc(StandardCourseDO::getId)), StandardCourseVO.Record.class);
    }

    public Long save(Long id, StandardCourseVO.Form form) {
        authorization.requireFunction(STANDARD_COURSE_EDIT);
        if (id == null) {
            StandardCourseDO record = BeanUtils.toBean(form, StandardCourseDO.class).setName(form.getName().trim())
                    .setCode(EducationCode.issue(null, "STD")).setStatus(0);
            try {
                catalog.insert(record);
            } catch (DuplicateKeyException ignored) {
                throw exception(DUPLICATE);
            }
            return record.getId();
        }

        if (catalog.update(null, Wrappers.lambdaUpdate(StandardCourseDO.class).eq(StandardCourseDO::getId, id)
                .set(StandardCourseDO::getName, form.getName().trim())
                .set(StandardCourseDO::getCategory, form.getCategory())
                .set(StandardCourseDO::getCredits, form.getCredits())
                .set(StandardCourseDO::getReferenceHours, form.getReferenceHours())) == 0 && catalog.selectById(id) == null) {
            throw exception(RECORD_NOT_FOUND);
        }
        return id;
    }

    public void changeStatus(Long id, int status) {
        authorization.requireFunction(STANDARD_COURSE_EDIT);
        if (catalog.update(null, Wrappers.lambdaUpdate(StandardCourseDO.class).eq(StandardCourseDO::getId, id)
                .set(StandardCourseDO::getStatus, status)) == 0 && catalog.selectById(id) == null) {
            throw exception(RECORD_NOT_FOUND);
        }
    }
}
