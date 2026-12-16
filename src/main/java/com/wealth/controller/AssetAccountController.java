package com.wealth.controller;

import com.wealth.common.Result;
import com.wealth.dto.AssetAccountDTO;
import com.wealth.entity.AssetAccount;
import com.wealth.service.AssetAccountService;
import com.wealth.vo.AssetOverviewVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

/**
 * 资产账户控制器
 */
@Tag(name = "资产账户管理", description = "多账户资产（现金/股票/基金/固收）管理")
@RestController
@RequestMapping("/api/asset")
public class AssetAccountController {

    private final AssetAccountService assetAccountService;

    public AssetAccountController(AssetAccountService assetAccountService) {
        this.assetAccountService = assetAccountService;
    }

    @Operation(summary = "查询用户所有资产账户")
    @GetMapping("/list")
    public Result<List<AssetAccount>> list(@RequestParam Long userId) {
        return Result.success(assetAccountService.listAccounts(userId));
    }

    @Operation(summary = "查询用户资产概览（总资产+分类占比）")
    @GetMapping("/overview")
    public Result<AssetOverviewVO> overview(@RequestParam Long userId) {
        return Result.success(assetAccountService.getOverview(userId));
    }

    @Operation(summary = "新增资产账户")
    @PostMapping("/create")
    public Result<AssetAccount> create(@Valid @RequestBody AssetAccountDTO dto) {
        return Result.success("创建成功", assetAccountService.createAccount(dto));
    }

    @Operation(summary = "更新资产账户")
    @PutMapping("/update")
    public Result<AssetAccount> update(@Valid @RequestBody AssetAccountDTO dto) {
        return Result.success("更新成功", assetAccountService.updateAccount(dto));
    }

    @Operation(summary = "删除资产账户")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        assetAccountService.deleteAccount(id);
        return Result.success("删除成功", null);
    }
}
