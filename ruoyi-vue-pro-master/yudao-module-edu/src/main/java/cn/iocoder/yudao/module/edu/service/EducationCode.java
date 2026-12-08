package cn.iocoder.yudao.module.edu.service;

import java.util.Locale;
import java.util.UUID;

public final class EducationCode {
    private EducationCode() {
    }

    public static String issue(String supplied, String prefix) {
        if (supplied != null) return supplied;
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20)
                .toUpperCase(Locale.ROOT);
    }
}
