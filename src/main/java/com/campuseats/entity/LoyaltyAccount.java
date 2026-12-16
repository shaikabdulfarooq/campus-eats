package com.campuseats.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "loyalty_accounts", uniqueConstraints = @UniqueConstraint(columnNames = "buyer_id"))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class LoyaltyAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @Column(name = "loyalty_id")
    private Long loyaltyId;

    @Column(name = "buyer_id", nullable = false, unique = true)
    private Long buyerId;

    @Builder.Default
    @Column(name = "points_balance", nullable = false)
    private Integer pointsBalance = 0;

    @Builder.Default
    @Column(name = "lifetime_points", nullable = false)
    private Integer lifetimePoints = 0;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
