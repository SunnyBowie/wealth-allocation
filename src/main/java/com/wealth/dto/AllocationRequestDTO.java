package com.wealth.dto;

import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 资产配置建议请求 DTO
 */
@Data
public class AllocationRequestDTO {

    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /** 资产代码列表（用于计算有效前沿），可为空则使用默认资产池 */
    @NotEmpty(message = "资产代码列表不能为空")
    private List<String> assetCodes;
}
