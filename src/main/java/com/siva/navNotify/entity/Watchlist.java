package com.siva.navNotify.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "user_watchlists")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Watchlist {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scheme_code", nullable = false)
    private Fund fund;

    @Column(columnDefinition = "double precision default 2.0")
    @Builder.Default
    private Double targetDropPercentage = 2.0;
}

