package cn.iocoder.yudao.module.edu.service.permission;

import cn.iocoder.yudao.module.edu.dal.dataobject.AdminClassDO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class OrganizationScopeTest {
    @BeforeAll
    static void configureMapping() {
        Configuration configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), AdminClassDO.class);
    }

    @Test
    void noGrantEmitsFalsePredicate() {
        OrganizationScope scope = new OrganizationScope(Collections.emptySet());
        LambdaQueryWrapper<AdminClassDO> query = Wrappers.lambdaQuery(AdminClassDO.class);
        scope.restrict(query, AdminClassDO::getCollegeId);
        assertTrue(query.getSqlSegment().contains("1 = 0"));
        assertFalse(scope.canReadSharedGrades());
    }

    @Test
    void collegeRestrictionUsesBoundParameter() {
        OrganizationScope scope = new OrganizationScope(Collections.singleton(9L));
        LambdaQueryWrapper<AdminClassDO> query = Wrappers.lambdaQuery(AdminClassDO.class);
        scope.restrict(query, AdminClassDO::getCollegeId);
        assertTrue(query.getSqlSegment().contains("college_id"));
        assertTrue(query.getParamNameValuePairs().containsValue(9L));
        assertTrue(scope.covers(9L));
        assertFalse(scope.covers(10L));
        assertTrue(scope.canReadSharedGrades());
    }

    @Test
    void tenantGrantLeavesTenantInterceptorToRestrictRows() {
        OrganizationScope scope = new OrganizationScope(Collections.singleton(OrganizationScope.TENANT));
        LambdaQueryWrapper<AdminClassDO> query = Wrappers.lambdaQuery(AdminClassDO.class);
        scope.restrict(query, AdminClassDO::getCollegeId);
        assertEquals("", query.getSqlSegment());
        assertTrue(scope.covers(12L));
        assertFalse(scope.covers(0L));
    }
}
