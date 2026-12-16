package com.campuseats.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "pickup_slots", indexes = {
        @Index(name = "idx_pickup_slots_date", columnList = "slot_date"),
        @Index(name = "idx_pickup_slots_status", columnList = "status")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class PickupSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @Column(name = "slot_id")
    private Long slotId;

    @Column(name = "slot_date", nullable = false)
    private LocalDate slotDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "label", nullable = false, length = 80)
    private String label;

    @Builder.Default
    @Column(name = "max_capacity", nullable = false)
    private Integer maxCapacity = 25;

    @Builder.Default
    @Column(name = "booked_count", nullable = false)
    private Integer bookedCount = 0;

    @Builder.Default
    @Column(name = "is_asap", nullable = false)
    private Boolean isAsap = Boolean.FALSE;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private SlotStatus status = SlotStatus.OPEN;

    public enum SlotStatus {
        OPEN, FULL, CLOSED
    }

    @Transient
    public int getRemainingCapacity() {
        int max = maxCapacity != null ? maxCapacity : 0;
        int booked = bookedCount != null ? bookedCount : 0;
        return Math.max(0, max - booked);
    }
}
