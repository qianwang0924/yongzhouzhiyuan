package cn.iocoder.yudao.module.edu.service.academic;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.edu.controller.admin.vo.CalendarSaveReqVO;
import cn.iocoder.yudao.module.edu.dal.dataobject.AcademicYearDO;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class CalendarServiceTest {
    @Test
    void rejectsEmptyAndBackwardsDateRanges() {
        LocalDate date = LocalDate.of(2026, 9, 1);
        assertThrows(ServiceException.class, () -> CalendarService.validateDates(date, date));
        assertThrows(ServiceException.class, () -> CalendarService.validateDates(date.plusDays(1), date));
        assertDoesNotThrow(() -> CalendarService.validateDates(date, date.plusDays(1)));
    }

    @Test
    void semesterMustFitWithinActualAcademicYear() {
        LocalDate start = LocalDate.of(2026, 9, 1);
        LocalDate end = LocalDate.of(2027, 8, 31);
        AcademicYearDO year = new AcademicYearDO().setStartsAt(start).setEndsAt(end);
        CalendarSaveReqVO semester = new CalendarSaveReqVO().setStartsAt(start).setEndsAt(end);
        assertDoesNotThrow(() -> CalendarService.validateSemesterDates(year, semester));
        semester.setEndsAt(end.plusDays(1));
        assertThrows(ServiceException.class, () -> CalendarService.validateSemesterDates(year, semester));
        semester.setStartsAt(start.minusDays(1)).setEndsAt(end);
        assertThrows(ServiceException.class, () -> CalendarService.validateSemesterDates(year, semester));
    }

    @Test
    void archiveIsTerminal() {
        assertThrows(ServiceException.class, () -> CalendarService.requireWritable(CalendarService.ARCHIVED));
        assertDoesNotThrow(() -> CalendarService.requireWritable(CalendarService.DISABLED));
    }
}
