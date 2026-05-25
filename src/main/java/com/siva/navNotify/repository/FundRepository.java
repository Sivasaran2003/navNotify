package com.siva.navNotify.repository;

import com.siva.navNotify.entity.Fund;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FundRepository extends JpaRepository<Fund, Long> {

    // todo: why distinct used here
    @Query("SELECT DISTINCT f.schemeCode FROM Fund f")
    List<Long> findDistinctSchemeCodes();
}

