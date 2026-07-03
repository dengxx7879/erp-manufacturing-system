package com.erp.inventory.service;

import com.erp.inventory.entity.DailyDemand;
import com.erp.inventory.repository.DemandRepository;
import com.erp.purchase.service.SupplierService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 动态安全库存计算
 * 公式：安全库存 = Z × σ × √LT
 * Z: 服务水平系数(95%→1.65)
 * σ: 需求标准差
 * LT: 提前期(天)
 */
@Service
@RequiredArgsConstructor
public class SafetyStockCalculator {

    private final DemandRepository demandRepository;
    private final SupplierService supplierService;

    public BigDecimal calculate(Long materialId) {
        List<DailyDemand> demands = demandRepository.recent30Days(materialId);
        
        double mean = demands.stream()
                .mapToDouble(d -> d.getQuantity().doubleValue())
                .average().orElse(0);
        double stdDev = calculateStdDev(demands, mean);
        
        int leadTimeDays = supplierService.getAvgLeadTime(materialId);
        double zScore = 1.65; // 95% service level
        
        double safetyStock = zScore * stdDev * Math.sqrt(leadTimeDays);
        return BigDecimal.valueOf(Math.ceil(safetyStock));
    }

    private double calculateStdDev(List<DailyDemand> demands, double mean) {
        double sumSquares = demands.stream()
                .mapToDouble(d -> Math.pow(d.getQuantity().doubleValue() - mean, 2))
                .sum();
        return Math.sqrt(sumSquares / demands.size());
    }
}
