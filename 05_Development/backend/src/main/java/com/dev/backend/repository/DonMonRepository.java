package com.dev.backend.repository;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.entity.DonMon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DonMonRepository extends JpaRepository<DonMon, String> {
    boolean existsByOrderCode(String orderCode);

    List<DonMon> findAllByOrderByOrderedAtDesc();

    List<DonMon> findByStatusOrderByOrderedAtDesc(OrderStatus status);
}
