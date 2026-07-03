package com.erp.auth.aspect;

import com.erp.auth.annotation.DataScope;
import com.erp.auth.enums.DataScopeEnum;
import com.erp.auth.util.SecurityUtils;
import com.erp.auth.context.DataScopeContextHolder;
import com.erp.system.service.DeptService;
import com.erp.system.service.DataPermissionService;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * 数据权限切面
 * 支持：全部数据 / 本部门 / 本部门及下级 / 仅本人
 */
@Aspect
@Component
@RequiredArgsConstructor
public class DataScopeAspect {

    private final DeptService deptService;
    private final DataPermissionService dataPermissionService;

    @Around("@annotation(dataScope)")
    public Object around(ProceedingJoinPoint point, DataScope dataScope) throws Throwable {
        Long userId = SecurityUtils.getUserId();
        Set<String> roles = SecurityUtils.getRoles();
        DataScopeEnum scope = dataPermissionService.getScope(userId, roles);
        
        String sqlFilter = buildSqlFilter(scope);
        DataScopeContextHolder.set(sqlFilter);
        try {
            return point.proceed();
        } finally {
            DataScopeContextHolder.clear();
        }
    }

    private String buildSqlFilter(DataScopeEnum scope) {
        switch (scope) {
            case ALL:
                return "";
            case DEPT:
                return " AND create_dept = " + SecurityUtils.getDeptId();
            case DEPT_AND_CHILD:
                List<Long> deptIds = deptService.getChildDeptIds(SecurityUtils.getDeptId());
                return " AND create_dept IN (" + String.join(",", 
                        deptIds.stream().map(String::valueOf).toArray(String[]::new)) + ")";
            case SELF:
            default:
                return " AND create_by = " + SecurityUtils.getUserId();
        }
    }
}
