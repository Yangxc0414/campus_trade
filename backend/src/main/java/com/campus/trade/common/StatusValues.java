package com.campus.trade.common;

public final class StatusValues {

    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";

    public static final String PRODUCT_PENDING = "待审核";
    public static final String PRODUCT_ON_SALE = "在售";
    public static final String PRODUCT_SOLD = "已售";
    public static final String PRODUCT_OFFLINE = "下架";
    public static final String PRODUCT_REJECTED = "已驳回";

    public static final String ORDER_PENDING = "待支付";
    public static final String ORDER_PAID = "已支付";
    public static final String ORDER_FINISHED = "已完成";
    public static final String ORDER_CANCELLED = "已取消";

    public static final String REPORT_PENDING = "待处理";
    public static final String REPORT_RESOLVED = "已处理";
    public static final String REPORT_REJECTED = "已驳回";

    public static final String SESSION_ACTIVE = "ACTIVE";
    public static final String SESSION_REVOKED = "REVOKED";
    public static final String SESSION_EXPIRED = "EXPIRED";

    public static final String NOTICE_ACTIVE = "ACTIVE";
    public static final String NOTICE_INACTIVE = "INACTIVE";
    public static final String NOTICE_GENERAL = "NOTICE";
    public static final String NOTICE_MAINTENANCE = "MAINTENANCE";

    private StatusValues() {
    }
}
