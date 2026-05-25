package com.siva.navNotify.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "funds")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Fund {

    @Id
    private Long schemeCode;

    private String schemeName;

    private Double latestNav;

    private LocalDateTime lastUpdated;
}

