package com.ruoyi.common.core.domain.model;

/**
 * 组织范围快照状态。
 *
 * <p>OK 表示授权成功且有明确范围；NO_DATA 表示授权成功但范围确实为空；
 * UNAVAILABLE 表示来源或数据库查询失败。三者不能互相替代，尤其不能把
 * UNAVAILABLE 降级成空范围或 0。</p>
 */
public enum OrganizationScopeStatus {
    OK,
    NO_DATA,
    UNAVAILABLE
}
