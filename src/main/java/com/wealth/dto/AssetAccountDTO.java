package com.wealth.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/**
 * 资产账户创建/更新 DTO
 */
@Data
public class AssetAccountDTO {

    private Long id;

    @NotNull(message = "用户ID不能为空")
    private Long userId;

    @NotNull(message = "账户名称不能为空")
    private String accountName;

    @NotNull(message = "账户类型不能为空")
    private String accountType;

    @NotNull(message = "账户余额不能为空")
    private BigDecimal balance;

    private String assetCode;

    private String assetName;

    private String remark;
}
