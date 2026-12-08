package cn.iocoder.yudao.module.edu.service.profile;

import cn.iocoder.yudao.module.edu.controller.admin.vo.BatchVO;
import cn.iocoder.yudao.module.edu.enums.ProfileKind;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.context.AnalysisContext;
import org.apache.fesod.sheet.read.listener.ReadListener;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.edu.enums.EduErrors.BATCH_FILE;

final class ProfileWorkbook {
    private static final int MAX_ROWS = 200;

    private ProfileWorkbook() {
    }

    static List<String> columns(ProfileKind kind) {
        return kind == ProfileKind.TEACHER ? Arrays.asList("用户名", "工号", "职称")
                : Arrays.asList("用户名", "学号", "新账号姓名");
    }

    static List<BatchVO.Row> read(byte[] bytes, ProfileKind kind) {
        List<BatchVO.Row> rows = new ArrayList<>();
        List<String> expected = columns(kind);
        try {
            FesodSheet.read(new ByteArrayInputStream(bytes), new ReadListener<Map<Integer, String>>() {
                private boolean headerRead;

                @Override
                public void invoke(Map<Integer, String> cells, AnalysisContext context) {
                    int line = context.readRowHolder().getRowIndex() + 1;
                    if (!headerRead) {
                        if (line != 1 || !expected.equals(Arrays.asList(value(cells, 0), value(cells, 1), value(cells, 2)))) {
                            throw exception(BATCH_FILE);
                        }
                        headerRead = true;
                        return;
                    }
                    BatchVO.Row row = new BatchVO.Row();
                    row.setLine(line).setUsername(value(cells, 0)).setCode(value(cells, 1));
                    if (kind == ProfileKind.TEACHER) {
                        row.setTitle(value(cells, 2));
                    } else {
                        row.setName(value(cells, 2));
                    }
                    rows.add(row);
                }

                @Override
                public boolean hasNext(AnalysisContext context) {
                    return rows.size() <= MAX_ROWS;
                }

                @Override
                public void doAfterAllAnalysed(AnalysisContext context) {
                }
            }).sheet(0).headRowNumber(0).doRead();
        } catch (RuntimeException e) {
            throw exception(BATCH_FILE);
        }
        if (rows.isEmpty() || rows.size() > MAX_ROWS || rows.get(0).getLine() == 1) {
            throw exception(BATCH_FILE);
        }
        return rows;
    }

    private static String value(Map<Integer, String> cells, int index) {
        String value = cells.get(index);
        return value == null ? "" : value.trim();
    }
}
