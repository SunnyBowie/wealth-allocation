package com.wealth.repository;

import com.wealth.entity.AssetPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AssetPriceRepository extends JpaRepository<AssetPrice, Long> {

    List<AssetPrice> findByAssetCodeOrderByTradeDateAsc(String assetCode);

    List<AssetPrice> findByAssetCodeAndTradeDateBetweenOrderByTradeDateAsc(String assetCode, LocalDate start, LocalDate end);

    Optional<AssetPrice> findFirstByAssetCodeOrderByTradeDateDesc(String assetCode);

    Optional<AssetPrice> findFirstByAssetCodeOrderByTradeDateAsc(String assetCode);

    /** 查询所有不同的资产代码 */
    @Query("SELECT DISTINCT p.assetCode FROM AssetPrice p")
    List<String> findDistinctAssetCodes();

    /** 查询某资产最新的N条行情（按日期降序取，再升序返回） */
    @Query(value = "SELECT * FROM t_asset_price WHERE asset_code = :code ORDER BY trade_date DESC LIMIT :limit", nativeQuery = true)
    List<AssetPrice> findRecentByAssetCode(@Param("code") String code, @Param("limit") int limit);
}
