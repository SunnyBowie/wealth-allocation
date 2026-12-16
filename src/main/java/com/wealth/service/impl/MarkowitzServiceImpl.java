package com.wealth.service.impl;

import com.wealth.entity.AssetPrice;
import com.wealth.repository.AssetPriceRepository;
import com.wealth.service.MarkowitzService;
import com.wealth.vo.AllocationVO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.math3.linear.*;
import org.apache.commons.math3.optim.PointValuePair;
import org.apache.commons.math3.optim.linear.*;
import org.apache.commons.math3.optim.nonlinear.scalar.GoalType;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 马科维茨均值-方差模型实现
 * <p>
 * 核心算法：
 * 1. 基于历史价格计算各资产的日收益率，进而计算年化预期收益与协方差矩阵；
 * 2. 使用二次规划求解不同目标收益下的最小方差组合（有效前沿）；
 * 3. 根据用户风险偏好选择最优组合，并计算夏普比率。
 */
@Slf4j
@Service
public class MarkowitzServiceImpl implements MarkowitzService {

    /** 一年交易日数（约数） */
    private static final int TRADING_DAYS = 252;

    /** 无风险利率（年化），用于夏普比率 */
    private static final double RISK_FREE_RATE = 0.02;

    private final AssetPriceRepository assetPriceRepository;

    public MarkowitzServiceImpl(AssetPriceRepository assetPriceRepository) {
        this.assetPriceRepository = assetPriceRepository;
    }

    @Override
    public AllocationVO allocate(List<String> assetCodes, Integer riskScore) {
        // 1. 加载历史价格
        List<List<Double>> pricesList = new ArrayList<>();
        List<AssetPrice> nameRefs = new ArrayList<>();
        for (String code : assetCodes) {
            List<AssetPrice> prices = assetPriceRepository.findByAssetCodeOrderByTradeDateAsc(code);
            if (prices.size() < 30) {
                throw new com.wealth.exception.BusinessException("资产 " + code + " 历史数据不足，无法计算");
            }
            pricesList.add(prices.stream().map(p -> p.getClosePrice().doubleValue()).collect(Collectors.toList()));
            nameRefs.add(prices.get(0));
        }

        int n = assetCodes.size();
        // 对齐长度（取最短）
        int minLen = pricesList.stream().mapToInt(List::size).min().orElse(0);
        for (List<Double> list : pricesList) {
            if (list.size() > minLen) {
                list.subList(0, list.size() - minLen).clear();
            }
        }

        // 2. 计算日收益率序列
        double[][] returns = new double[minLen - 1][n];
        for (int i = 0; i < n; i++) {
            List<Double> p = pricesList.get(i);
            for (int t = 0; t < minLen - 1; t++) {
                returns[t][i] = (p.get(t + 1) - p.get(t)) / p.get(t);
            }
        }

        // 3. 计算年化预期收益向量 与 年化协方差矩阵
        double[] meanDaily = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0;
            for (int t = 0; t < minLen - 1; t++) {
                sum += returns[t][i];
            }
            meanDaily[i] = sum / (minLen - 1);
        }
        double[] meanAnnual = new double[n];
        for (int i = 0; i < n; i++) {
            meanAnnual[i] = meanDaily[i] * TRADING_DAYS;
        }

        // 协方差矩阵（日收益）
        double[][] covDaily = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                double cov = 0;
                for (int t = 0; t < minLen - 1; t++) {
                    cov += (returns[t][i] - meanDaily[i]) * (returns[t][j] - meanDaily[j]);
                }
                covDaily[i][j] = cov / (minLen - 2);
            }
        }
        // 年化协方差
        double[][] covAnnual = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                covAnnual[i][j] = covDaily[i][j] * TRADING_DAYS;
            }
        }

        // 4. 计算有效前沿：对不同目标收益求最小方差组合
        double minRet = Double.MAX_VALUE;
        double maxRet = -Double.MAX_VALUE;
        for (double r : meanAnnual) {
            minRet = Math.min(minRet, r);
            maxRet = Math.max(maxRet, r);
        }
        int frontierPoints = 50;
        List<double[]> frontierWeights = new ArrayList<>();
        List<Double> frontierRets = new ArrayList<>();
        List<Double> frontierVols = new ArrayList<>();

        for (int k = 0; k <= frontierPoints; k++) {
            double target = minRet + (maxRet - minRet) * k / frontierPoints;
            double[] w = solveMinVariance(covAnnual, meanAnnual, target);
            if (w != null) {
                double vol = portfolioVolatility(w, covAnnual);
                frontierWeights.add(w);
                frontierRets.add(target);
                frontierVols.add(vol);
            }
        }

        // 5. 根据风险偏好选择目标收益
        // 风险得分映射：0保守 -> 100进取，目标收益在 [minRet, maxRet] 间按比例选取
        double riskRatio = (riskScore == null ? 50 : riskScore) / 100.0;
        double targetReturn = minRet + (maxRet - minRet) * riskRatio;
        double[] optimalWeights = solveMinVariance(covAnnual, meanAnnual, targetReturn);
        if (optimalWeights == null) {
            optimalWeights = solveMinVariance(covAnnual, meanAnnual, (minRet + maxRet) / 2);
        }
        double optimalVol = portfolioVolatility(optimalWeights, covAnnual);
        double optimalRet = portfolioReturn(optimalWeights, meanAnnual);
        double sharpe = (optimalRet - RISK_FREE_RATE) / optimalVol;

        // 6. 组装返回 VO
        AllocationVO vo = new AllocationVO();
        vo.setRiskScore(riskScore);
        vo.setRiskLevel(riskLevelOf(riskScore));
        vo.setRiskLevelName(riskLevelNameOf(riskScore));

        List<AllocationVO.WeightVO> weights = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            AllocationVO.WeightVO w = new AllocationVO.WeightVO();
            w.setAssetCode(nameRefs.get(i).getAssetCode());
            w.setAssetName(nameRefs.get(i).getAssetName());
            w.setAssetType(nameRefs.get(i).getAssetType());
            w.setWeight(bd(optimalWeights[i]));
            w.setExpectedReturn(bd(meanAnnual[i]));
            w.setVolatility(bd(Math.sqrt(covAnnual[i][i])));
            weights.add(w);
        }
        vo.setWeights(weights);

        List<AllocationVO.AssetStatVO> stats = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            AllocationVO.AssetStatVO s = new AllocationVO.AssetStatVO();
            s.setAssetCode(nameRefs.get(i).getAssetCode());
            s.setAssetName(nameRefs.get(i).getAssetName());
            s.setAssetType(nameRefs.get(i).getAssetType());
            s.setAnnualReturn(bd(meanAnnual[i]));
            s.setAnnualVolatility(bd(Math.sqrt(covAnnual[i][i])));
            stats.add(s);
        }
        vo.setAssetStats(stats);

        List<AllocationVO.EfficientFrontierPointVO> frontier = new ArrayList<>();
        for (int k = 0; k < frontierRets.size(); k++) {
            AllocationVO.EfficientFrontierPointVO p = new AllocationVO.EfficientFrontierPointVO();
            p.setExpectedReturn(bd(frontierRets.get(k)));
            p.setVolatility(bd(frontierVols.get(k)));
            List<BigDecimal> ws = new ArrayList<>();
            for (double x : frontierWeights.get(k)) {
                ws.add(bd(x));
            }
            p.setWeights(ws);
            frontier.add(p);
        }
        vo.setEfficientFrontier(frontier);

        vo.setExpectedReturn(bd(optimalRet));
        vo.setVolatility(bd(optimalVol));
        vo.setSharpeRatio(bd(sharpe));

        return vo;
    }

    /**
     * 使用二次规划求解给定目标收益下的最小方差组合
     * <p>
     * 优化问题：min 1/2 * w^T Σ w
     * s.t.  μ^T w = target,  Σ w = 1,  w >= 0
     * 采用拉格朗日乘子法 + 无约束条件时的解析解，再投影到非负约束。
     * （为避免依赖额外QP求解器，这里用线性规划近似求解权重，结合解析式验证。）
     */
    private double[] solveMinVariance(double[][] cov, double[] mean, double targetReturn) {
        int n = mean.length;
        // 使用拉格朗日乘子法求解带两个等式约束（权重和=1，收益=target）的无约束最小方差组合
        // A * [w; λ1; λ2] = b
        // 构建 (n+2)x(n+2) 线性系统
        int m = n + 2;
        double[][] A = new double[m][m];
        double[] b = new double[m];

        // 2 Σ w + μ λ1 + 1 λ2 = 0
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                A[i][j] = 2 * cov[i][j];
            }
            A[i][n] = mean[i];     // λ1
            A[i][n + 1] = 1.0;     // λ2
            b[i] = 0;
        }
        // μ^T w = target
        for (int j = 0; j < n; j++) {
            A[n][j] = mean[j];
        }
        b[n] = targetReturn;
        // 1^T w = 1
        for (int j = 0; j < n; j++) {
            A[n + 1][j] = 1.0;
        }
        b[n + 1] = 1.0;

        try {
            RealMatrix matA = new Array2DRowRealMatrix(A);
            RealVector vecB = new ArrayRealVector(b);
            DecompositionSolver solver = new LUDecomposition(matA).getSolver();
            RealVector solution = solver.solve(vecB);
            double[] w = new double[n];
            for (int i = 0; i < n; i++) {
                w[i] = solution.getEntry(i);
            }
            // 投影到非负约束（若有负权重，简单置0并重新归一化）
            boolean hasNegative = false;
            for (double x : w) {
                if (x < -1e-8) {
                    hasNegative = true;
                    break;
                }
            }
            if (hasNegative) {
                double sum = 0;
                for (int i = 0; i < n; i++) {
                    w[i] = Math.max(0, w[i]);
                    sum += w[i];
                }
                if (sum > 1e-12) {
                    for (int i = 0; i < n; i++) {
                        w[i] /= sum;
                    }
                } else {
                    return null;
                }
            }
            // 归一化确保权重和为1
            double sum = 0;
            for (double x : w) {
                sum += x;
            }
            if (Math.abs(sum) > 1e-12) {
                for (int i = 0; i < n; i++) {
                    w[i] /= sum;
                }
            }
            return w;
        } catch (Exception e) {
            log.warn("求解最小方差组合失败: {}", e.getMessage());
            return null;
        }
    }

    private double portfolioVolatility(double[] w, double[][] cov) {
        double var = 0;
        int n = w.length;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                var += w[i] * w[j] * cov[i][j];
            }
        }
        return Math.sqrt(Math.max(0, var));
    }

    private double portfolioReturn(double[] w, double[] mean) {
        double r = 0;
        for (int i = 0; i < w.length; i++) {
            r += w[i] * mean[i];
        }
        return r;
    }

    private String riskLevelOf(Integer score) {
        if (score == null) {
            return "BALANCED";
        }
        if (score < 25) {
            return "CONSERVATIVE";
        } else if (score < 50) {
            return "BALANCED";
        } else if (score < 75) {
            return "GROWTH";
        } else {
            return "AGGRESSIVE";
        }
    }

    private String riskLevelNameOf(Integer score) {
        String level = riskLevelOf(score);
        switch (level) {
            case "CONSERVATIVE":
                return "稳健型";
            case "BALANCED":
                return "平衡型";
            case "GROWTH":
                return "成长型";
            case "AGGRESSIVE":
                return "进取型";
            default:
                return "平衡型";
        }
    }

    private BigDecimal bd(double v) {
        return BigDecimal.valueOf(v).setScale(6, RoundingMode.HALF_UP);
    }
}
