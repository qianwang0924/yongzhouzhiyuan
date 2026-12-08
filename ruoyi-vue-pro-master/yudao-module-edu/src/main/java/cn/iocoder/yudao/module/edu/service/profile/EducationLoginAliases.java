package cn.iocoder.yudao.module.edu.service.profile;

import cn.iocoder.yudao.module.edu.dal.dataobject.ProfileDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.StudentProfileDO;
import cn.iocoder.yudao.module.edu.dal.dataobject.TeacherProfileDO;
import cn.iocoder.yudao.module.edu.dal.mysql.StudentProfileMapper;
import cn.iocoder.yudao.module.edu.dal.mysql.TeacherProfileMapper;
import cn.iocoder.yudao.module.system.service.auth.AdminLoginAliasResolver;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class EducationLoginAliases implements AdminLoginAliasResolver {
    private final TeacherProfileMapper teachers;
    private final StudentProfileMapper students;

    @Override
    public Set<Long> resolve(String alias) {
        Set<Long> accounts = new HashSet<>();
        add(accounts, teachers.selectOne(Wrappers.lambdaQuery(TeacherProfileDO.class)
                .select(TeacherProfileDO::getUserId).eq(TeacherProfileDO::getCode, alias).eq(TeacherProfileDO::getStatus, 0)));
        add(accounts, students.selectOne(Wrappers.lambdaQuery(StudentProfileDO.class)
                .select(StudentProfileDO::getUserId).eq(StudentProfileDO::getCode, alias).eq(StudentProfileDO::getStatus, 0)));
        return accounts;
    }

    private static void add(Set<Long> accounts, ProfileDO match) {
        if (match != null) accounts.add(match.getUserId());
    }
}
