package com.wealth.service;

import com.wealth.dto.AssetAccountDTO;
import com.wealth.entity.AssetAccount;
import com.wealth.vo.AssetOverviewVO;

import java.util.List;

/**
 * 资产账户管理服务
 */
public interface AssetAccountService {

    List<AssetAccount> listAccounts(Long userId);

    AssetAccount createAccount(AssetAccountDTO dto);

    AssetAccount updateAccount(AssetAccountDTO dto);

    void deleteAccount(Long id);

    AssetOverviewVO getOverview(Long userId);
}
