package com.ruoyi.common.exception;

/**
 * 组织范围查询失败。调用方应按“暂不可用”处理，不能当成空范围。
 */
public class OrganizationScopeException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public OrganizationScopeException(String message) {
        super(message);
    }

    public OrganizationScopeException(String message, Throwable cause) {
        super(message, cause);
    }
}
