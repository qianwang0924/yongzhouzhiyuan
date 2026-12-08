package cn.iocoder.yudao.module.system.service.auth;

import java.util.Set;

/** Supplies account IDs for institution-specific identifiers in the current tenant. */
public interface AdminLoginAliasResolver {
    Set<Long> resolve(String alias);
}
