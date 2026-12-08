package cn.iocoder.yudao.module.edu.service.permission;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class CalendarScope {
    public static final long TENANT = 0L;

    private final Set<Long> yearIds;

    CalendarScope(Set<Long> yearIds) {
        this.yearIds = Collections.unmodifiableSet(new HashSet<>(yearIds));
    }

    public boolean coversTenant() {
        return yearIds.contains(TENANT);
    }

    public boolean isTenantWide() {
        return coversTenant();
    }

    public Set<Long> getYearIds() {
        return yearIds;
    }

    public boolean coversYear(long id) {
        return id > 0 && (coversTenant() || yearIds.contains(id));
    }

    public boolean isEmpty() {
        return yearIds.isEmpty();
    }

    public <T> void restrict(LambdaQueryWrapper<T> query, SFunction<T, Long> yearColumn) {
        if (!coversTenant()) {
            if (yearIds.isEmpty()) {
                // 实体主键由数据库生成，0 不会匹配业务学年。
                query.eq(yearColumn, TENANT);
            } else {
                query.in(yearColumn, yearIds);
            }
        }
    }
}
