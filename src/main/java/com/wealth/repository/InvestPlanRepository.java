package com.wealth.repository;

import com.wealth.entity.InvestPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvestPlanRepository extends JpaRepository<InvestPlan, Long> {
    List<InvestPlan> findByUserIdOrderByCreateTimeDesc(Long userId);
}
