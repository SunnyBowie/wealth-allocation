package com.wealth.service.impl;

import com.wealth.dto.AssetAccountDTO;
import com.wealth.entity.AssetAccount;
import com.wealth.exception.BusinessException;
import com.wealth.repository.AssetAccountRepository;
import com.wealth.service.AssetAccountService;
import com.wealth.vo.AssetOverviewVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 资产账户管理服务实现
 */
@Service
public class AssetAccountServiceImpl implements AssetAccountService {

    private final AssetAccountRepository accountRepository;

    public AssetAccountServiceImpl(AssetAccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    public List<AssetAccount> listAccounts(Long userId) {
        return accountRepository.findByUserIdOrderByIdAsc(userId);
    }

    @Override
    @Transactional
    public AssetAccount createAccount(AssetAccountDTO dto) {
        AssetAccount account = new AssetAccount();
        account.setUserId(dto.getUserId());
        account.setAccountName(dto.getAccountName());
        account.setAccountType(dto.getAccountType());
        account.setBalance(dto.getBalance() == null ? BigDecimal.ZERO : dto.getBalance());
        account.setAssetCode(dto.getAssetCode());
        account.setAssetName(dto.getAssetName());
        account.setRemark(dto.getRemark());
        return accountRepository.save(account);
    }

    @Override
    @Transactional
    public AssetAccount updateAccount(AssetAccountDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException("账户ID不能为空");
        }
        AssetAccount account = accountRepository.findById(dto.getId())
                .orElseThrow(() -> new BusinessException("账户不存在"));
        account.setAccountName(dto.getAccountName());
        account.setAccountType(dto.getAccountType());
        account.setBalance(dto.getBalance() == null ? BigDecimal.ZERO : dto.getBalance());
        account.setAssetCode(dto.getAssetCode());
        account.setAssetName(dto.getAssetName());
        account.setRemark(dto.getRemark());
        return accountRepository.save(account);
    }

    @Override
    @Transactional
    public void deleteAccount(Long id) {
        accountRepository.deleteById(id);
    }

    @Override
    public AssetOverviewVO getOverview(Long userId) {
        List<AssetAccount> accounts = accountRepository.findByUserIdOrderByIdAsc(userId);

        AssetOverviewVO vo = new AssetOverviewVO();
        BigDecimal total = BigDecimal.ZERO;
        for (AssetAccount a : accounts) {
            total = total.add(a.getBalance() == null ? BigDecimal.ZERO : a.getBalance());
        }

        // 分类汇总
        Map<String, BigDecimal> categoryMap = new LinkedHashMap<>();
        for (AssetAccount a : accounts) {
            String type = a.getAccountType();
            BigDecimal amount = a.getBalance() == null ? BigDecimal.ZERO : a.getBalance();
            categoryMap.merge(type, amount, BigDecimal::add);
        }

        List<AssetOverviewVO.CategoryVO> categories = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : categoryMap.entrySet()) {
            AssetOverviewVO.CategoryVO c = new AssetOverviewVO.CategoryVO();
            c.setType(e.getKey());
            c.setTypeName(typeName(e.getKey()));
            c.setAmount(e.getValue());
            c.setPercent(total.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : e.getValue().multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP));
            categories.add(c);
        }
        vo.setCategories(categories);

        // 账户明细
        List<AssetOverviewVO.AccountItemVO> items = new ArrayList<>();
        for (AssetAccount a : accounts) {
            AssetOverviewVO.AccountItemVO item = new AssetOverviewVO.AccountItemVO();
            item.setId(a.getId());
            item.setAccountName(a.getAccountName());
            item.setAccountType(a.getAccountType());
            item.setAssetCode(a.getAssetCode());
            item.setAssetName(a.getAssetName());
            item.setBalance(a.getBalance());
            items.add(item);
        }
        vo.setAccounts(items);
        vo.setTotalAsset(total);

        return vo;
    }

    private String typeName(String type) {
        switch (type) {
            case "CASH":
                return "现金类";
            case "STOCK":
                return "股票类";
            case "FUND":
                return "基金类";
            case "FIXED_INCOME":
                return "固收类";
            default:
                return type;
        }
    }
}
