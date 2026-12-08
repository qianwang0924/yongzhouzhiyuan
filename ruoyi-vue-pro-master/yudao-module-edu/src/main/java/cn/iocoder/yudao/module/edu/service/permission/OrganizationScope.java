package cn.iocoder.yudao.module.edu.service.permission;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class OrganizationScope {
    public static final long TENANT = 0L;
    private final Set<Long> collegeIds;

    OrganizationScope(Set<Long> collegeIds) {
        this.collegeIds = Collections.unmodifiableSet(new HashSet<>(collegeIds));
    }

    public boolean isTenantWide() {
        return collegeIds.contains(TENANT);
    }

    public Set<Long> getCollegeIds() {
        return collegeIds;
    }

    public boolean covers(Long collegeId) {
        return collegeId != null && collegeId > 0 && (isTenantWide() || collegeIds.contains(collegeId));
    }

    public boolean canReadSharedGrades() {
        return !collegeIds.isEmpty();
    }

    public <T> void restrict(LambdaQueryWrapper<T> query, SFunction<T, Long> column) {
        if (!isTenantWide()) {
            if (collegeIds.isEmpty()) {
                query.apply("1 = 0");
            } else {
                query.in(column, collegeIds);
            }
        }
    }
}
