package com.siva.navNotify.repository;

import com.siva.navNotify.entity.Fund;
import com.siva.navNotify.entity.User;
import com.siva.navNotify.entity.Watchlist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WatchlistRepository extends JpaRepository<Watchlist, Long> {

    List<Watchlist> findAllByFundSchemeCode(Long schemeCode);

    List<Watchlist> findAllByUser(User user);

    boolean existsByUserAndFund(User user, Fund fund);
}

