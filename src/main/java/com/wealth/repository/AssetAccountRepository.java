package com.wealth.repository;

import com.wealth.entity.AssetAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AssetAccountRepository extends JpaRepository<AssetAccount, Long> {
    List<AssetAccount> findByUserIdOrderByIdAsc(Long userId);
}
