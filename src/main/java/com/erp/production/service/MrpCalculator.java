package com.erp.production.service;

import com.erp.production.entity.BomNode;
import com.erp.production.entity.MaterialRequirement;
import com.erp.production.entity.ProductionOrder;
import com.erp.inventory.service.InventoryService;
import com.erp.purchase.service.PurchaseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;

/**
 * MRP物料需求计算引擎
 * 根据BOM展开 + 库存余量 + 在途采购，自动计算净需求
 */
@Service
@RequiredArgsConstructor
public class MrpCalculator {

    private final BomService bomService;
    private final InventoryService inventoryService;
    private final PurchaseService purchaseService;

    public List<MaterialRequirement> calculate(ProductionOrder order) {
        // 1. BOM多级展开
        List<BomNode> bomTree = bomService.expandBom(order.getProductId(), 0);
        
        // 2. 汇总毛需求
        Map<Long, BigDecimal> grossRequirements = aggregateGrossDemand(bomTree, order.getQuantity());
        
        // 3. 计算净需求 = 毛需求 - 现有库存 - 在途采购 + 安全库存
        List<MaterialRequirement> netRequirements = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : grossRequirements.entrySet()) {
            Long materialId = entry.getKey();
            BigDecimal grossDemand = entry.getValue();
            
            BigDecimal onHand = inventoryService.getAvailableStock(materialId);
            BigDecimal onOrder = purchaseService.getPendingQuantity(materialId);
            BigDecimal safetyStock = inventoryService.getSafetyStock(materialId);
            
            BigDecimal netDemand = grossDemand.subtract(onHand)
                    .subtract(onOrder).add(safetyStock);
            
            if (netDemand.compareTo(BigDecimal.ZERO) > 0) {
                netRequirements.add(new MaterialRequirement(materialId, netDemand));
            }
        }
        return netRequirements;
    }

    private Map<Long, BigDecimal> aggregateGrossDemand(List<BomNode> bomTree, BigDecimal orderQty) {
        Map<Long, BigDecimal> result = new HashMap<>();
        for (BomNode node : bomTree) {
            BigDecimal required = node.getQuantityPerUnit().multiply(orderQty);
            result.merge(node.getMaterialId(), required, BigDecimal::add);
        }
        return result;
    }
}
