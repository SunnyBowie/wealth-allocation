package com.wealth.repository;

import com.wealth.entity.AssetPrice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AssetPriceRepository extends JpaRepository<AssetPrice, Long> {
    List<AssetPrice> findByAssetCodeOrderByTradeDateAsc(String assetCode);
    List<AssetPrice> findByAssetCodeAndTradeDateBetweenOrderByTradeDateAsc(String assetCode, java.time.LocalDate start, java.time.LocalDate end);
}
