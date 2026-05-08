package com.campus.trade.common;

public final class StatusValues {

    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";

    public static final String PRODUCT_PENDING = "\u5f85\u5ba1\u6838";
    public static final String PRODUCT_ON_SALE = "\u5728\u552e";
    public static final String PRODUCT_SOLD = "\u5df2\u552e";
    public static final String PRODUCT_OFFLINE = "\u4e0b\u67b6";
    public static final String PRODUCT_REJECTED = "\u5df2\u9a73\u56de";
    public static final String PRODUCT_LISTING_SALE = "SALE";
    public static final String PRODUCT_LISTING_WANTED = "WANTED";

    public static final String ORDER_PENDING = "\u5f85\u652f\u4ed8";
    public static final String ORDER_PAID = "\u5df2\u652f\u4ed8";
    public static final String ORDER_FINISHED = "\u5df2\u5b8c\u6210";
    public static final String ORDER_CANCELLED = "\u5df2\u53d6\u6d88";

    public static final String REPORT_PENDING = "\u5f85\u5904\u7406";
    public static final String REPORT_RESOLVED = "\u5df2\u5904\u7406";
    public static final String REPORT_REJECTED = "\u5df2\u9a73\u56de";

    public static final String SESSION_ACTIVE = "ACTIVE";
    public static final String SESSION_REVOKED = "REVOKED";
    public static final String SESSION_EXPIRED = "EXPIRED";

    public static final String NOTICE_ACTIVE = "ACTIVE";
    public static final String NOTICE_INACTIVE = "INACTIVE";
    public static final String NOTICE_GENERAL = "NOTICE";
    public static final String NOTICE_MAINTENANCE = "MAINTENANCE";

    public static final String USER_NOTIFICATION_ORDER = "ORDER";
    public static final String USER_NOTIFICATION_PRODUCT_AUDIT = "PRODUCT_AUDIT";
    public static final String USER_NOTIFICATION_REPORT = "REPORT";

    public static final String CHAT_ROLE_BUYER = "BUYER";
    public static final String CHAT_ROLE_SELLER = "SELLER";

    public static final String CHAT_MESSAGE_TEXT = "TEXT";
    public static final String CHAT_MESSAGE_PRODUCT_CARD = "PRODUCT_CARD";
    public static final String CHAT_MESSAGE_OFFER_CARD = "OFFER_CARD";
    public static final String CHAT_MESSAGE_SYSTEM = "SYSTEM";

    public static final String CHAT_OFFER_PENDING = "PENDING";
    public static final String CHAT_OFFER_ACCEPTED = "ACCEPTED";
    public static final String CHAT_OFFER_REJECTED = "REJECTED";
    public static final String CHAT_OFFER_SUPERSEDED = "SUPERSEDED";

    private StatusValues() {
    }
}
