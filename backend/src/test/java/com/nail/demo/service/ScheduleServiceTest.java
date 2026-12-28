package com.nail.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.nail.demo.entity.TimeSlot;
import com.nail.demo.repository.AppointmentRepository;
import com.nail.demo.repository.StaffProfileRepository;
import com.nail.demo.repository.StaffScheduleRepository;
import com.nail.demo.repository.TimeSlotRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    @Mock private StaffScheduleRepository staffScheduleRepository;
    @Mock private TimeSlotRepository timeSlotRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private StaffProfileRepository staffProfileRepository;
    @Mock private StaffService staffService;
    @Mock private EntityManager entityManager;

    private ScheduleService service;

    @BeforeEach
    void setUp() {
        service = new ScheduleService(staffScheduleRepository, timeSlotRepository, appointmentRepository,
                staffProfileRepository, staffService, entityManager);
    }

    @Test
    void filtersOutStartsThatCannotFitDurationAndKeepsSlidingStarts() {
        LocalDate date = LocalDate.of(2026, 12, 29);
        LocalDateTime start = date.atTime(9, 0);
        when(timeSlotRepository.findByStaffIdAndSlotStartGreaterThanEqualAndSlotStartLessThanOrderBySlotStartAsc(
                2L, date.atStartOfDay(), date.plusDays(1).atStartOfDay()))
                .thenReturn(slots(start, new String[] {"AVAILABLE", "AVAILABLE", "AVAILABLE", "AVAILABLE",
                        "AVAILABLE", "AVAILABLE", "AVAILABLE", "AVAILABLE"}));

        List<?> result = service.listSlots(2L, date, 60);

        assertEquals(5, result.size());
    }

    @Test
    void doesNotReturnStartsAcrossUnavailableOrMissingSlots() {
        LocalDate date = LocalDate.of(2026, 12, 29);
        LocalDateTime start = date.atTime(9, 0);
        when(timeSlotRepository.findByStaffIdAndSlotStartGreaterThanEqualAndSlotStartLessThanOrderBySlotStartAsc(
                2L, date.atStartOfDay(), date.plusDays(1).atStartOfDay()))
                .thenReturn(slots(start, new String[] {"AVAILABLE", "AVAILABLE", "BOOKED", "AVAILABLE", "AVAILABLE", "AVAILABLE"}));

        List<?> result = service.listSlots(2L, date, 45);

        assertEquals(1, result.size());
    }

    @Test
    void rejectsDurationsThatAreNotPositiveQuarterHours() {
        assertThrows(IllegalArgumentException.class,
                () -> service.listSlots(2L, LocalDate.of(2026, 12, 29), 50));
    }

    private List<TimeSlot> slots(LocalDateTime start, String[] statuses) {
        return java.util.stream.IntStream.range(0, statuses.length)
                .mapToObj(index -> {
                    TimeSlot slot = new TimeSlot();
                    slot.setId((long) index + 1);
                    slot.setStaffId(2L);
                    slot.setSlotStart(start.plusMinutes((long) index * 15));
                    slot.setSlotEnd(start.plusMinutes((long) (index + 1) * 15));
                    slot.setStatus(statuses[index]);
                    return slot;
                }).toList();
    }
}
