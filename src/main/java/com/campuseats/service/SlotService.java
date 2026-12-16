package com.campuseats.service;

import com.campuseats.entity.PickupSlot;
import com.campuseats.exception.ResourceNotFoundException;
import com.campuseats.repository.PickupSlotRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class SlotService {

    private final PickupSlotRepository pickupSlotRepository;

    @PostConstruct
    public void initTodaySlots() {
        ensureSlotsForDate(LocalDate.now());
    }

    @Scheduled(cron = "0 0 6 * * *")
    @Transactional
    public void generateDailySlots() {
        ensureSlotsForDate(LocalDate.now());
    }

    @Transactional
    public List<PickupSlot> ensureSlotsForDate(LocalDate date) {
        List<PickupSlot> existing = pickupSlotRepository.findBySlotDateOrderByIsAsapDescStartTimeAsc(date);
        if (!existing.isEmpty()) {
            return existing;
        }
        List<PickupSlot> defaults = List.of(
                PickupSlot.builder()
                        .slotDate(date)
                        .startTime(LocalTime.of(0, 0))
                        .endTime(LocalTime.of(23, 59))
                        .label("ASAP / Next Available")
                        .maxCapacity(50)
                        .bookedCount(0)
                        .isAsap(true)
                        .status(PickupSlot.SlotStatus.OPEN)
                        .build(),
                buildSlot(date, 9, 0, 9, 15, "09:00 – 09:15 (Morning Break)", 25),
                buildSlot(date, 10, 45, 11, 0, "10:45 – 11:00 (Mid-Morning Break)", 30),
                buildSlot(date, 12, 30, 12, 45, "12:30 – 12:45 (Lunch Batch 1)", 35),
                buildSlot(date, 12, 45, 13, 0, "12:45 – 13:00 (Lunch Batch 2)", 35),
                buildSlot(date, 13, 0, 13, 15, "13:00 – 13:15 (Lunch Batch 3)", 35),
                buildSlot(date, 16, 0, 16, 15, "16:00 – 16:15 (Evening Tea Break)", 30)
        );
        List<PickupSlot> saved = pickupSlotRepository.saveAll(defaults);
        log.info("Generated {} pickup slots for {}", saved.size(), date);
        return saved;
    }

    private PickupSlot buildSlot(LocalDate date, int sh, int sm, int eh, int em, String label, int capacity) {
        return PickupSlot.builder()
                .slotDate(date)
                .startTime(LocalTime.of(sh, sm))
                .endTime(LocalTime.of(eh, em))
                .label(label)
                .maxCapacity(capacity)
                .bookedCount(0)
                .isAsap(false)
                .status(PickupSlot.SlotStatus.OPEN)
                .build();
    }

    @Transactional
    public List<PickupSlot> getAvailableSlotsForToday() {
        return ensureSlotsForDate(LocalDate.now());
    }

    @Transactional
    public PickupSlot lockAndBookSlot(Long slotId) {
        PickupSlot slot = pickupSlotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Pickup slot " + slotId + " not found"));

        if (slot.getStatus() != PickupSlot.SlotStatus.OPEN
                || slot.getBookedCount() >= slot.getMaxCapacity()) {
            throw new IllegalStateException("Pickup slot '" + slot.getLabel() + "' is full. Please choose another slot.");
        }

        slot.setBookedCount(slot.getBookedCount() + 1);
        if (slot.getBookedCount() >= slot.getMaxCapacity()) {
            slot.setStatus(PickupSlot.SlotStatus.FULL);
        }
        return pickupSlotRepository.save(slot);
    }

    @Transactional
    public void releaseSlot(Long slotId) {
        if (slotId == null) {
            return;
        }
        pickupSlotRepository.findByIdForUpdate(slotId).ifPresent(slot -> {
            if (slot.getBookedCount() > 0) {
                slot.setBookedCount(slot.getBookedCount() - 1);
            }
            if (slot.getStatus() == PickupSlot.SlotStatus.FULL
                    && slot.getBookedCount() < slot.getMaxCapacity()) {
                slot.setStatus(PickupSlot.SlotStatus.OPEN);
            }
            pickupSlotRepository.save(slot);
        });
    }
}
