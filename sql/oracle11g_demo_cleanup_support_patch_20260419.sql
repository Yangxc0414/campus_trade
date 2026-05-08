SET DEFINE OFF;

UPDATE USER_INFO
   SET USERNAME = '张同学',
       EMAIL = 'zhang01@campus.local',
       PHONE = '13800000001'
 WHERE USERNAME = 'student';

UPDATE USER_INFO
   SET EMAIL = 'admin@campus.local',
       PHONE = '13800000000',
       ROLE = 'ADMIN'
 WHERE USERNAME = 'admin';

UPDATE USER_INFO
   SET EMAIL = 'ai-support@campus.local',
       PHONE = '13800009999',
       ROLE = 'ADMIN'
 WHERE USERNAME = 'ai_support_bot';

DELETE FROM SUPPORT_MESSAGE
 WHERE CONVERSATION_ID IN (
    SELECT sc.CONVERSATION_ID
      FROM SUPPORT_CONVERSATION sc
      JOIN USER_INFO u ON u.USER_ID = sc.USER_ID
     WHERE u.USERNAME LIKE '归档-%'
 );

DELETE FROM SUPPORT_CONVERSATION
 WHERE USER_ID IN (
    SELECT USER_ID
      FROM USER_INFO
     WHERE USERNAME LIKE '归档-%'
 );

DELETE FROM CHAT_MESSAGE
 WHERE CONVERSATION_ID IN (
    SELECT cc.CONVERSATION_ID
      FROM CHAT_CONVERSATION cc
     WHERE cc.BUYER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
        OR cc.SELLER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
 );

DELETE FROM CHAT_CONVERSATION
 WHERE BUYER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
    OR SELLER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%');

DELETE FROM USER_NOTIFICATION
 WHERE USER_ID IN (
    SELECT USER_ID
      FROM USER_INFO
     WHERE USERNAME LIKE '归档-%'
 );

DELETE FROM PRODUCT_AUDIT_LOG
 WHERE PRODUCT_ID IN (
    SELECT PRODUCT_ID
      FROM PRODUCT
     WHERE SELLER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
 )
    OR OPERATOR_ID IN (
    SELECT USER_ID
      FROM USER_INFO
     WHERE USERNAME LIKE '归档-%'
 );

DELETE FROM ORDER_STATUS_LOG
 WHERE ORDER_ID IN (
    SELECT DISTINCT o.ORDER_ID
      FROM ORDERS o
      LEFT JOIN ORDER_ITEM oi ON oi.ORDER_ID = o.ORDER_ID
      LEFT JOIN PRODUCT p ON p.PRODUCT_ID = oi.PRODUCT_ID
     WHERE o.BUYER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
        OR p.SELLER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
 );

DELETE FROM REVIEW
 WHERE USER_ID IN (
    SELECT USER_ID
      FROM USER_INFO
     WHERE USERNAME LIKE '归档-%'
 )
    OR PRODUCT_ID IN (
    SELECT PRODUCT_ID
      FROM PRODUCT
     WHERE SELLER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
 );

DELETE FROM REPORT
 WHERE REPORTER_ID IN (
    SELECT USER_ID
      FROM USER_INFO
     WHERE USERNAME LIKE '归档-%'
 )
    OR PRODUCT_ID IN (
    SELECT PRODUCT_ID
      FROM PRODUCT
     WHERE SELLER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
 );

DELETE FROM ORDER_ITEM
 WHERE ORDER_ID IN (
    SELECT DISTINCT o.ORDER_ID
      FROM ORDERS o
      LEFT JOIN ORDER_ITEM oi ON oi.ORDER_ID = o.ORDER_ID
      LEFT JOIN PRODUCT p ON p.PRODUCT_ID = oi.PRODUCT_ID
     WHERE o.BUYER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
        OR p.SELLER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
 );

DELETE FROM ORDERS
 WHERE ORDER_ID IN (
    SELECT DISTINCT o.ORDER_ID
      FROM ORDERS o
      LEFT JOIN ORDER_ITEM oi ON oi.ORDER_ID = o.ORDER_ID
      LEFT JOIN PRODUCT p ON p.PRODUCT_ID = oi.PRODUCT_ID
     WHERE o.BUYER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
        OR p.SELLER_ID IN (SELECT USER_ID FROM USER_INFO WHERE USERNAME LIKE '归档-%')
 );

DELETE FROM PRODUCT
 WHERE SELLER_ID IN (
    SELECT USER_ID
      FROM USER_INFO
     WHERE USERNAME LIKE '归档-%'
 );

DELETE FROM USER_SESSION
 WHERE USER_ID IN (
    SELECT USER_ID
      FROM USER_INFO
     WHERE USERNAME LIKE '归档-%'
 );

DELETE FROM USER_INFO
 WHERE USERNAME LIKE '归档-%';

UPDATE PRODUCT
   SET PRODUCT_NAME = '安克 65W 氮化镓充电器'
 WHERE PRODUCT_NAME = 'Anker 65W 氮化镓充电器';

UPDATE PRODUCT
   SET PRODUCT_NAME = '奶油风床边地毯 1.2米'
 WHERE PRODUCT_NAME = 'ins风床边地毯 1.2米';

UPDATE PRODUCT
   SET PRODUCT_NAME = '九成新 iPad 9 64G 无线版'
 WHERE PRODUCT_NAME = '九成新 iPad 9 64G WiFi版';

UPDATE PRODUCT
   SET AUDIT_COMMENT = '信息待补充，暂时下架整理。'
 WHERE PRODUCT_NAME IN ('历史书籍记录（信息待补充）', '历史数码记录（信息待补充）');

COMMIT;

DECLARE
    FUNCTION get_user_id(p_username VARCHAR2) RETURN NUMBER IS
        v_user_id NUMBER;
    BEGIN
        SELECT USER_ID INTO v_user_id FROM USER_INFO WHERE USERNAME = p_username;
        RETURN v_user_id;
    END;

    FUNCTION get_support_conversation_id(p_username VARCHAR2) RETURN NUMBER IS
        v_user_id NUMBER;
        v_conversation_id NUMBER;
    BEGIN
        v_user_id := get_user_id(p_username);
        SELECT CONVERSATION_ID INTO v_conversation_id FROM SUPPORT_CONVERSATION WHERE USER_ID = v_user_id;
        RETURN v_conversation_id;
    END;

    PROCEDURE reset_support_conversation(
        p_username   VARCHAR2,
        p_ai_enabled NUMBER,
        p_days_ago   NUMBER
    ) IS
        v_user_id NUMBER;
        v_conversation_id NUMBER;
    BEGIN
        v_user_id := get_user_id(p_username);

        BEGIN
            v_conversation_id := get_support_conversation_id(p_username);
            DELETE FROM SUPPORT_MESSAGE WHERE CONVERSATION_ID = v_conversation_id;
            UPDATE SUPPORT_CONVERSATION
               SET CREATE_TIME = SYSDATE - p_days_ago,
                   LAST_MESSAGE_TIME = SYSDATE - p_days_ago,
                   LAST_MESSAGE_PREVIEW = '客服会话已初始化',
                   LAST_SENDER_ID = NULL,
                   USER_UNREAD_COUNT = 0,
                   ADMIN_UNREAD_COUNT = 0,
                   AI_ASSISTANT_ENABLED = p_ai_enabled
             WHERE CONVERSATION_ID = v_conversation_id;
        EXCEPTION
            WHEN NO_DATA_FOUND THEN
                INSERT INTO SUPPORT_CONVERSATION (
                    USER_ID,
                    CREATE_TIME,
                    LAST_MESSAGE_TIME,
                    LAST_MESSAGE_PREVIEW,
                    LAST_SENDER_ID,
                    USER_UNREAD_COUNT,
                    ADMIN_UNREAD_COUNT,
                    AI_ASSISTANT_ENABLED
                ) VALUES (
                    v_user_id,
                    SYSDATE - p_days_ago,
                    SYSDATE - p_days_ago,
                    '客服会话已初始化',
                    NULL,
                    0,
                    0,
                    p_ai_enabled
                );
        END;
    END;

    PROCEDURE add_support_message(
        p_username              VARCHAR2,
        p_sender_name           VARCHAR2,
        p_message_text          VARCHAR2,
        p_read_by_counterparty  NUMBER,
        p_days_ago              NUMBER
    ) IS
        v_conversation_id NUMBER;
        v_sender_id NUMBER;
        v_message_time DATE;
    BEGIN
        v_conversation_id := get_support_conversation_id(p_username);
        v_sender_id := get_user_id(p_sender_name);
        v_message_time := SYSDATE - p_days_ago;

        INSERT INTO SUPPORT_MESSAGE (
            CONVERSATION_ID,
            SENDER_ID,
            MESSAGE_TEXT,
            READ_BY_COUNTERPARTY,
            READ_TIME,
            CREATE_TIME
        ) VALUES (
            v_conversation_id,
            v_sender_id,
            p_message_text,
            p_read_by_counterparty,
            CASE WHEN p_read_by_counterparty = 1 THEN v_message_time + (5 / 1440) ELSE NULL END,
            v_message_time
        );

        UPDATE SUPPORT_CONVERSATION
           SET LAST_MESSAGE_TIME = v_message_time,
               LAST_MESSAGE_PREVIEW = SUBSTR(p_message_text, 1, 200),
               LAST_SENDER_ID = v_sender_id
         WHERE CONVERSATION_ID = v_conversation_id;
    END;

    PROCEDURE set_support_state(
        p_username      VARCHAR2,
        p_ai_enabled    NUMBER,
        p_user_unread   NUMBER,
        p_admin_unread  NUMBER
    ) IS
        v_conversation_id NUMBER;
    BEGIN
        v_conversation_id := get_support_conversation_id(p_username);
        UPDATE SUPPORT_CONVERSATION
           SET AI_ASSISTANT_ENABLED = p_ai_enabled,
               USER_UNREAD_COUNT = p_user_unread,
               ADMIN_UNREAD_COUNT = p_admin_unread
         WHERE CONVERSATION_ID = v_conversation_id;
    END;
BEGIN
    reset_support_conversation('张同学', 1, 0.80);
    add_support_message('张同学', '张同学', '你好，我昨天付款后订单状态还停在待付款，想确认一下是不是同步慢了。', 1, 0.79);
    add_support_message('张同学', 'ai_support_bot', '你好，这里是 AI 客服。建议先刷新订单中心并核对支付时间；如果十分钟后仍未更新，我会继续转给人工客服跟进。', 1, 0.76);
    add_support_message('张同学', 'admin', '我们已经看到支付记录，状态同步中，今晚会优先帮你跟进处理。', 0, 0.73);
    set_support_state('张同学', 1, 1, 0);

    reset_support_conversation('许书宁', 0, 0.55);
    add_support_message('许书宁', '许书宁', '你好，我举报的商品目前是什么处理进度？如果需要聊天截图，我可以继续补。', 1, 0.54);
    add_support_message('许书宁', 'admin', '已经进入人工复核，今晚会给你最终处理结果；如果需要补充材料，我们会继续在这里联系你。', 1, 0.50);
    add_support_message('许书宁', '许书宁', '好的，我这边先等你们通知。', 0, 0.47);
    set_support_state('许书宁', 0, 0, 1);

    reset_support_conversation('赵一鸣', 1, 0.35);
    add_support_message('赵一鸣', '赵一鸣', '商品审核被驳回后，我已经补了细节图，还需要重新发布吗？', 1, 0.34);
    add_support_message('赵一鸣', 'ai_support_bot', '不需要重新发布，在原商品里补充图片和说明后直接重新提交审核即可。', 0, 0.31);
    set_support_state('赵一鸣', 1, 1, 0);

    reset_support_conversation('林知夏', 0, 0.20);
    add_support_message('林知夏', '林知夏', '订单取消后商品没有重新显示在我的主页，麻烦帮我看看。', 0, 0.19);
    set_support_state('林知夏', 0, 0, 1);

    DELETE FROM USER_NOTIFICATION
     WHERE USER_ID = get_user_id('admin')
       AND TITLE IN ('新的客服会话待处理', '新的举报待复核');

    INSERT INTO USER_NOTIFICATION (
        USER_ID, TITLE, CONTENT, NOTIFICATION_TYPE, TARGET_PATH, READ_STATUS, CREATE_TIME
    ) VALUES (
        get_user_id('admin'),
        '新的客服会话待处理',
        '张同学、许书宁和林知夏的客服会话有新消息，建议优先在客服会话页查看。',
        'SYSTEM',
        '/support',
        0,
        SYSDATE - 0.18
    );

    INSERT INTO USER_NOTIFICATION (
        USER_ID, TITLE, CONTENT, NOTIFICATION_TYPE, TARGET_PATH, READ_STATUS, CREATE_TIME
    ) VALUES (
        get_user_id('admin'),
        '新的举报待复核',
        '围绕商品描述完整性和图片细节说明的举报仍有待处理记录，可以在管理后台继续核对。',
        'REPORT',
        '/admin?tab=reports',
        0,
        SYSDATE - 0.16
    );

    COMMIT;
END;
/
