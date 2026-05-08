SET DEFINE OFF;

DECLARE
    c_product_pending   CONSTANT VARCHAR2(20) := UNISTR('\5F85\5BA1\6838');
    c_product_on_sale   CONSTANT VARCHAR2(20) := UNISTR('\5728\552E');
    c_product_sold      CONSTANT VARCHAR2(20) := UNISTR('\5DF2\552E');
    c_product_offline   CONSTANT VARCHAR2(20) := UNISTR('\4E0B\67B6');
    c_product_rejected  CONSTANT VARCHAR2(20) := UNISTR('\5DF2\9A73\56DE');
    c_order_pending     CONSTANT VARCHAR2(20) := UNISTR('\5F85\652F\4ED8');
    c_order_paid        CONSTANT VARCHAR2(20) := UNISTR('\5DF2\652F\4ED8');
    c_order_finished    CONSTANT VARCHAR2(20) := UNISTR('\5DF2\5B8C\6210');
    c_order_cancelled   CONSTANT VARCHAR2(20) := UNISTR('\5DF2\53D6\6D88');
    c_report_pending    CONSTANT VARCHAR2(20) := UNISTR('\5F85\5904\7406');
    c_report_resolved   CONSTANT VARCHAR2(20) := UNISTR('\5DF2\5904\7406');

    v_default_password USER_INFO.PASSWORD%TYPE;

    FUNCTION get_user_id(p_username VARCHAR2) RETURN NUMBER IS
        v_user_id NUMBER;
    BEGIN
        SELECT USER_ID INTO v_user_id FROM USER_INFO WHERE USERNAME = p_username;
        RETURN v_user_id;
    END;

    FUNCTION get_category_id(p_category_name VARCHAR2) RETURN NUMBER IS
        v_category_id NUMBER;
    BEGIN
        SELECT CATEGORY_ID INTO v_category_id FROM CATEGORY WHERE CATEGORY_NAME = p_category_name;
        RETURN v_category_id;
    END;

    FUNCTION get_product_id(p_product_name VARCHAR2) RETURN NUMBER IS
        v_product_id NUMBER;
    BEGIN
        SELECT PRODUCT_ID INTO v_product_id FROM PRODUCT WHERE PRODUCT_NAME = p_product_name;
        RETURN v_product_id;
    END;

    FUNCTION get_order_id(p_buyer_name VARCHAR2, p_product_name VARCHAR2) RETURN NUMBER IS
        v_order_id NUMBER;
        v_buyer_id NUMBER;
        v_product_id NUMBER;
    BEGIN
        v_buyer_id := get_user_id(p_buyer_name);
        v_product_id := get_product_id(p_product_name);

        SELECT o.ORDER_ID
          INTO v_order_id
          FROM ORDERS o
          JOIN ORDER_ITEM oi ON oi.ORDER_ID = o.ORDER_ID
         WHERE o.BUYER_ID = v_buyer_id
           AND oi.PRODUCT_ID = v_product_id
           AND ROWNUM = 1;
        RETURN v_order_id;
    END;

    FUNCTION get_chat_conversation_id(p_buyer_name VARCHAR2, p_product_name VARCHAR2) RETURN NUMBER IS
        v_conversation_id NUMBER;
        v_buyer_id NUMBER;
        v_product_id NUMBER;
    BEGIN
        v_buyer_id := get_user_id(p_buyer_name);
        v_product_id := get_product_id(p_product_name);

        SELECT cc.CONVERSATION_ID
          INTO v_conversation_id
          FROM CHAT_CONVERSATION cc
          JOIN PRODUCT p ON p.PRODUCT_ID = cc.PRODUCT_ID
         WHERE cc.BUYER_ID = v_buyer_id
           AND cc.PRODUCT_ID = v_product_id
           AND cc.SELLER_ID = p.SELLER_ID
           AND ROWNUM = 1;
        RETURN v_conversation_id;
    END;

    FUNCTION get_support_conversation_id(p_username VARCHAR2) RETURN NUMBER IS
        v_conversation_id NUMBER;
        v_user_id NUMBER;
    BEGIN
        v_user_id := get_user_id(p_username);

        SELECT CONVERSATION_ID
          INTO v_conversation_id
          FROM SUPPORT_CONVERSATION
         WHERE USER_ID = v_user_id;
        RETURN v_conversation_id;
    END;

    PROCEDURE add_category(p_category_name VARCHAR2) IS
    BEGIN
        DELETE FROM CATEGORY WHERE CATEGORY_NAME = p_category_name;
        INSERT INTO CATEGORY (CATEGORY_NAME) VALUES (p_category_name);
    END;

    PROCEDURE add_user(
        p_username VARCHAR2,
        p_email    VARCHAR2,
        p_phone    VARCHAR2,
        p_role     VARCHAR2,
        p_days_ago NUMBER
    ) IS
    BEGIN
        DELETE FROM USER_INFO WHERE USERNAME = p_username;
        INSERT INTO USER_INFO (USERNAME, PASSWORD, EMAIL, PHONE, ROLE, REGISTER_TIME)
        VALUES (p_username, v_default_password, p_email, p_phone, p_role, SYSDATE - p_days_ago);
    END;

    PROCEDURE add_product(
        p_name          VARCHAR2,
        p_description   VARCHAR2,
        p_price         NUMBER,
        p_seller_name   VARCHAR2,
        p_category_name VARCHAR2,
        p_listing_type  VARCHAR2,
        p_status        VARCHAR2,
        p_total_qty     NUMBER,
        p_sold_qty      NUMBER,
        p_reserved_qty  NUMBER,
        p_days_ago      NUMBER,
        p_audit_comment VARCHAR2
    ) IS
        v_seller_id NUMBER;
        v_category_id NUMBER;
    BEGIN
        v_seller_id := get_user_id(p_seller_name);
        v_category_id := get_category_id(p_category_name);

        DELETE FROM PRODUCT WHERE PRODUCT_NAME = p_name;

        INSERT INTO PRODUCT (
            PRODUCT_NAME,
            DESCRIPTION,
            PRICE,
            SELLER_ID,
            CATEGORY_ID,
            LISTING_TYPE,
            STATUS,
            TOTAL_QUANTITY,
            SOLD_QUANTITY,
            RESERVED_QUANTITY,
            CREATE_TIME,
            AUDIT_COMMENT
        ) VALUES (
            p_name,
            p_description,
            p_price,
            v_seller_id,
            v_category_id,
            p_listing_type,
            p_status,
            p_total_qty,
            p_sold_qty,
            p_reserved_qty,
            SYSDATE - p_days_ago,
            p_audit_comment
        );
    END;

    PROCEDURE add_product_log(
        p_product_name    VARCHAR2,
        p_operator_name   VARCHAR2,
        p_action_type     VARCHAR2,
        p_previous_status VARCHAR2,
        p_new_status      VARCHAR2,
        p_comment_text    VARCHAR2,
        p_days_ago        NUMBER
    ) IS
        v_product_id NUMBER;
        v_operator_id NUMBER;
    BEGIN
        v_product_id := get_product_id(p_product_name);
        v_operator_id := get_user_id(p_operator_name);

        INSERT INTO PRODUCT_AUDIT_LOG (
            PRODUCT_ID,
            OPERATOR_ID,
            ACTION_TYPE,
            PREVIOUS_STATUS,
            NEW_STATUS,
            COMMENT_TEXT,
            CREATE_TIME
        ) VALUES (
            v_product_id,
            v_operator_id,
            p_action_type,
            p_previous_status,
            p_new_status,
            p_comment_text,
            SYSDATE - p_days_ago
        );
    END;

    PROCEDURE add_order(
        p_buyer_name   VARCHAR2,
        p_product_name VARCHAR2,
        p_quantity     NUMBER,
        p_unit_price   NUMBER,
        p_status       VARCHAR2,
        p_remark       VARCHAR2,
        p_days_ago     NUMBER
    ) IS
        v_order_id NUMBER;
        v_buyer_id NUMBER;
        v_product_id NUMBER;
        v_existing_order_id NUMBER;
    BEGIN
        v_buyer_id := get_user_id(p_buyer_name);
        v_product_id := get_product_id(p_product_name);

        BEGIN
            v_existing_order_id := get_order_id(p_buyer_name, p_product_name);
            DELETE FROM ORDER_STATUS_LOG WHERE ORDER_ID = v_existing_order_id;
            DELETE FROM ORDER_ITEM WHERE ORDER_ID = v_existing_order_id;
            DELETE FROM ORDERS WHERE ORDER_ID = v_existing_order_id;
        EXCEPTION
            WHEN NO_DATA_FOUND THEN
                NULL;
        END;

        INSERT INTO ORDERS (
            BUYER_ID,
            ORDER_TIME,
            TOTAL_PRICE,
            ORDER_STATUS,
            ORDER_REMARK,
            EXPIRE_TIME
        ) VALUES (
            v_buyer_id,
            SYSDATE - p_days_ago,
            ROUND(p_unit_price * p_quantity, 2),
            p_status,
            p_remark,
            CASE WHEN p_status = c_order_pending THEN SYSDATE - p_days_ago + (30 / 1440) ELSE NULL END
        )
        RETURNING ORDER_ID INTO v_order_id;

        INSERT INTO ORDER_ITEM (ORDER_ID, PRODUCT_ID, QUANTITY, PRICE)
        VALUES (v_order_id, v_product_id, p_quantity, p_unit_price);
    END;

    PROCEDURE add_order_log(
        p_buyer_name       VARCHAR2,
        p_product_name     VARCHAR2,
        p_operator_name    VARCHAR2,
        p_action_type      VARCHAR2,
        p_previous_status  VARCHAR2,
        p_new_status       VARCHAR2,
        p_note_text        VARCHAR2,
        p_days_ago         NUMBER
    ) IS
        v_order_id NUMBER;
        v_operator_id NUMBER;
    BEGIN
        v_order_id := get_order_id(p_buyer_name, p_product_name);
        v_operator_id := get_user_id(p_operator_name);

        INSERT INTO ORDER_STATUS_LOG (
            ORDER_ID,
            OPERATOR_ID,
            ACTION_TYPE,
            PREVIOUS_STATUS,
            NEW_STATUS,
            NOTE_TEXT,
            CREATE_TIME
        ) VALUES (
            v_order_id,
            v_operator_id,
            p_action_type,
            p_previous_status,
            p_new_status,
            p_note_text,
            SYSDATE - p_days_ago
        );
    END;

    PROCEDURE add_review(
        p_username       VARCHAR2,
        p_product_name   VARCHAR2,
        p_rating         NUMBER,
        p_desc_score     NUMBER,
        p_comm_score     NUMBER,
        p_punctual_score NUMBER,
        p_comment_text   VARCHAR2,
        p_days_ago       NUMBER
    ) IS
        v_user_id NUMBER;
        v_product_id NUMBER;
    BEGIN
        v_user_id := get_user_id(p_username);
        v_product_id := get_product_id(p_product_name);

        DELETE FROM REVIEW
         WHERE USER_ID = v_user_id
           AND PRODUCT_ID = v_product_id;

        INSERT INTO REVIEW (
            USER_ID,
            PRODUCT_ID,
            RATING,
            DESCRIPTION_MATCH_SCORE,
            COMMUNICATION_SCORE,
            PUNCTUALITY_SCORE,
            COMMENT_TEXT,
            REVIEW_TIME
        ) VALUES (
            v_user_id,
            v_product_id,
            p_rating,
            p_desc_score,
            p_comm_score,
            p_punctual_score,
            p_comment_text,
            SYSDATE - p_days_ago
        );
    END;

    PROCEDURE add_report(
        p_reporter_name      VARCHAR2,
        p_product_name       VARCHAR2,
        p_reason             VARCHAR2,
        p_status             VARCHAR2,
        p_processed_note     VARCHAR2,
        p_report_days_ago    NUMBER,
        p_processed_days_ago NUMBER
    ) IS
        v_reporter_id NUMBER;
        v_product_id NUMBER;
    BEGIN
        v_reporter_id := get_user_id(p_reporter_name);
        v_product_id := get_product_id(p_product_name);

        DELETE FROM REPORT
         WHERE REPORTER_ID = v_reporter_id
           AND PRODUCT_ID = v_product_id;

        INSERT INTO REPORT (
            REPORTER_ID,
            PRODUCT_ID,
            REASON,
            REPORT_TIME,
            STATUS,
            PROCESSED_NOTE,
            PROCESSED_TIME
        ) VALUES (
            v_reporter_id,
            v_product_id,
            p_reason,
            SYSDATE - p_report_days_ago,
            p_status,
            p_processed_note,
            CASE WHEN p_processed_days_ago IS NULL THEN NULL ELSE SYSDATE - p_processed_days_ago END
        );
    END;

    PROCEDURE ensure_chat_conversation(
        p_buyer_name   VARCHAR2,
        p_product_name VARCHAR2,
        p_days_ago     NUMBER
    ) IS
        v_exists NUMBER;
        v_product_id NUMBER;
        v_seller_id NUMBER;
        v_buyer_id NUMBER;
    BEGIN
        v_product_id := get_product_id(p_product_name);
        v_buyer_id := get_user_id(p_buyer_name);

        SELECT SELLER_ID INTO v_seller_id FROM PRODUCT WHERE PRODUCT_ID = v_product_id;

        SELECT COUNT(*)
          INTO v_exists
          FROM CHAT_CONVERSATION
         WHERE PRODUCT_ID = v_product_id
           AND BUYER_ID = v_buyer_id
           AND SELLER_ID = v_seller_id;

        IF v_exists = 0 THEN
            INSERT INTO CHAT_CONVERSATION (
                PRODUCT_ID,
                BUYER_ID,
                SELLER_ID,
                CREATE_TIME,
                LAST_MESSAGE_TIME,
                LAST_MESSAGE_TYPE,
                LAST_MESSAGE_PREVIEW,
                BUYER_UNREAD_COUNT,
                SELLER_UNREAD_COUNT
            ) VALUES (
                v_product_id,
                v_buyer_id,
                v_seller_id,
                SYSDATE - p_days_ago,
                SYSDATE - p_days_ago,
                'SYSTEM',
                '商品咨询会话已创建',
                0,
                0
            );
        END IF;
    END;

    PROCEDURE add_chat_message(
        p_buyer_name            VARCHAR2,
        p_product_name          VARCHAR2,
        p_sender_name           VARCHAR2,
        p_message_type          VARCHAR2,
        p_message_text          VARCHAR2,
        p_read_by_counterparty  NUMBER,
        p_days_ago              NUMBER,
        p_offer_price           NUMBER DEFAULT NULL,
        p_offer_quantity        NUMBER DEFAULT NULL,
        p_offer_status          VARCHAR2 DEFAULT NULL
    ) IS
        v_conversation_id NUMBER;
        v_sender_id NUMBER;
        v_product_id NUMBER;
        v_price NUMBER;
        v_status VARCHAR2(20);
        v_category_name VARCHAR2(50);
        v_message_time DATE;
        v_preview VARCHAR2(200);
    BEGIN
        ensure_chat_conversation(p_buyer_name, p_product_name, p_days_ago);
        v_conversation_id := get_chat_conversation_id(p_buyer_name, p_product_name);
        v_sender_id := get_user_id(p_sender_name);
        v_product_id := get_product_id(p_product_name);
        v_message_time := SYSDATE - p_days_ago;

        IF p_message_type = 'PRODUCT_CARD' THEN
            SELECT p.PRICE, p.STATUS, c.CATEGORY_NAME
              INTO v_price, v_status, v_category_name
              FROM PRODUCT p
              JOIN CATEGORY c ON c.CATEGORY_ID = p.CATEGORY_ID
             WHERE p.PRODUCT_ID = v_product_id;

            INSERT INTO CHAT_MESSAGE (
                CONVERSATION_ID,
                SENDER_ID,
                MESSAGE_TYPE,
                SHARE_PRODUCT_ID,
                SHARE_PRODUCT_NAME,
                SHARE_PRODUCT_PRICE,
                SHARE_PRODUCT_STATUS,
                SHARE_CATEGORY_NAME,
                READ_BY_COUNTERPARTY,
                READ_TIME,
                CREATE_TIME
            ) VALUES (
                v_conversation_id,
                v_sender_id,
                'PRODUCT_CARD',
                v_product_id,
                p_product_name,
                v_price,
                v_status,
                v_category_name,
                p_read_by_counterparty,
                CASE WHEN p_read_by_counterparty = 1 THEN v_message_time + (5 / 1440) ELSE NULL END,
                v_message_time
            );
            v_preview := '[商品] ' || p_product_name;
        ELSIF p_message_type = 'OFFER_CARD' THEN
            INSERT INTO CHAT_MESSAGE (
                CONVERSATION_ID,
                SENDER_ID,
                MESSAGE_TYPE,
                MESSAGE_TEXT,
                OFFER_PRICE,
                OFFER_QUANTITY,
                OFFER_STATUS,
                READ_BY_COUNTERPARTY,
                READ_TIME,
                CREATE_TIME
            ) VALUES (
                v_conversation_id,
                v_sender_id,
                'OFFER_CARD',
                p_message_text,
                p_offer_price,
                p_offer_quantity,
                p_offer_status,
                p_read_by_counterparty,
                CASE WHEN p_read_by_counterparty = 1 THEN v_message_time + (5 / 1440) ELSE NULL END,
                v_message_time
            );
            v_preview := NVL(p_message_text, '买家发起了议价');
        ELSE
            INSERT INTO CHAT_MESSAGE (
                CONVERSATION_ID,
                SENDER_ID,
                MESSAGE_TYPE,
                MESSAGE_TEXT,
                READ_BY_COUNTERPARTY,
                READ_TIME,
                CREATE_TIME
            ) VALUES (
                v_conversation_id,
                v_sender_id,
                p_message_type,
                p_message_text,
                p_read_by_counterparty,
                CASE WHEN p_read_by_counterparty = 1 THEN v_message_time + (5 / 1440) ELSE NULL END,
                v_message_time
            );
            v_preview := SUBSTR(p_message_text, 1, 200);
        END IF;

        UPDATE CHAT_CONVERSATION
           SET LAST_MESSAGE_TIME = v_message_time,
               LAST_MESSAGE_TYPE = p_message_type,
               LAST_MESSAGE_PREVIEW = v_preview,
               LAST_SENDER_ID = v_sender_id
         WHERE CONVERSATION_ID = v_conversation_id;
    END;

    PROCEDURE set_chat_conversation_state(
        p_buyer_name    VARCHAR2,
        p_product_name  VARCHAR2,
        p_buyer_unread  NUMBER,
        p_seller_unread NUMBER
    ) IS
        v_conversation_id NUMBER;
    BEGIN
        v_conversation_id := get_chat_conversation_id(p_buyer_name, p_product_name);

        UPDATE CHAT_CONVERSATION
           SET BUYER_UNREAD_COUNT = p_buyer_unread,
               SELLER_UNREAD_COUNT = p_seller_unread
         WHERE CONVERSATION_ID = v_conversation_id;
    END;

    PROCEDURE ensure_support_conversation(
        p_username   VARCHAR2,
        p_ai_enabled NUMBER,
        p_days_ago   NUMBER
    ) IS
        v_exists NUMBER;
        v_user_id NUMBER;
    BEGIN
        v_user_id := get_user_id(p_username);

        SELECT COUNT(*)
          INTO v_exists
          FROM SUPPORT_CONVERSATION
         WHERE USER_ID = v_user_id;

        IF v_exists = 0 THEN
            INSERT INTO SUPPORT_CONVERSATION (
                USER_ID,
                CREATE_TIME,
                LAST_MESSAGE_TIME,
                LAST_MESSAGE_PREVIEW,
                USER_UNREAD_COUNT,
                ADMIN_UNREAD_COUNT,
                AI_ASSISTANT_ENABLED
            ) VALUES (
                v_user_id,
                SYSDATE - p_days_ago,
                SYSDATE - p_days_ago,
                '客服会话已创建',
                0,
                0,
                p_ai_enabled
            );
        END IF;
    END;

    PROCEDURE add_support_message(
        p_username               VARCHAR2,
        p_sender_name            VARCHAR2,
        p_message_text           VARCHAR2,
        p_read_by_counterparty   NUMBER,
        p_days_ago               NUMBER
    ) IS
        v_conversation_id NUMBER;
        v_sender_id NUMBER;
        v_message_time DATE;
    BEGIN
        ensure_support_conversation(p_username, 1, p_days_ago);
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

    PROCEDURE set_support_conversation_state(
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

    PROCEDURE add_notice(
        p_title         VARCHAR2,
        p_content       VARCHAR2,
        p_notice_type   VARCHAR2,
        p_notice_status VARCHAR2,
        p_pinned        NUMBER,
        p_days_ago      NUMBER
    ) IS
        v_admin_id NUMBER;
    BEGIN
        v_admin_id := get_user_id('admin');

        DELETE FROM SYSTEM_NOTICE WHERE TITLE = p_title;

        INSERT INTO SYSTEM_NOTICE (
            TITLE,
            CONTENT,
            NOTICE_TYPE,
            NOTICE_STATUS,
            PINNED,
            CREATED_BY,
            CREATED_TIME,
            UPDATED_TIME
        ) VALUES (
            p_title,
            TO_CLOB(p_content),
            p_notice_type,
            p_notice_status,
            p_pinned,
            v_admin_id,
            SYSDATE - p_days_ago,
            SYSDATE - p_days_ago
        );
    END;

    PROCEDURE add_notification(
        p_username           VARCHAR2,
        p_title              VARCHAR2,
        p_content            VARCHAR2,
        p_notification_type  VARCHAR2,
        p_target_path        VARCHAR2,
        p_read_status        NUMBER,
        p_days_ago           NUMBER
    ) IS
        v_user_id NUMBER;
    BEGIN
        v_user_id := get_user_id(p_username);

        DELETE FROM USER_NOTIFICATION
         WHERE USER_ID = v_user_id
           AND TITLE = p_title
           AND NVL(TARGET_PATH, '#') = NVL(p_target_path, '#');

        INSERT INTO USER_NOTIFICATION (
            USER_ID,
            TITLE,
            CONTENT,
            NOTIFICATION_TYPE,
            TARGET_PATH,
            READ_STATUS,
            CREATE_TIME,
            READ_TIME
        ) VALUES (
            v_user_id,
            p_title,
            p_content,
            p_notification_type,
            p_target_path,
            p_read_status,
            SYSDATE - p_days_ago,
            CASE WHEN p_read_status = 1 THEN SYSDATE - p_days_ago + (10 / 1440) ELSE NULL END
        );
    END;
BEGIN
    SELECT PASSWORD
      INTO v_default_password
      FROM USER_INFO
     WHERE USERNAME = 'admin';

    DELETE FROM USER_NOTIFICATION;
    DELETE FROM SUPPORT_MESSAGE;
    DELETE FROM SUPPORT_CONVERSATION;
    DELETE FROM CHAT_MESSAGE;
    DELETE FROM CHAT_CONVERSATION;
    DELETE FROM ORDER_STATUS_LOG;
    DELETE FROM PRODUCT_AUDIT_LOG;
    DELETE FROM REPORT;
    DELETE FROM REVIEW;
    DELETE FROM ORDER_ITEM;
    DELETE FROM ORDERS;
    DELETE FROM SYSTEM_NOTICE;
    DELETE FROM USER_SESSION;
    DELETE FROM PRODUCT;
    DELETE FROM CATEGORY;
    DELETE FROM USER_INFO WHERE USERNAME NOT IN ('admin', 'ai_support_bot');

    UPDATE USER_INFO
       SET EMAIL = 'admin@campus.local',
           PHONE = '13800000000',
           ROLE = 'ADMIN'
     WHERE USERNAME = 'admin';

    BEGIN
        UPDATE USER_INFO
           SET EMAIL = 'ai-support@campus.local',
               PHONE = '13800009999',
               ROLE = 'ADMIN'
         WHERE USERNAME = 'ai_support_bot';

        IF SQL%ROWCOUNT = 0 THEN
            INSERT INTO USER_INFO (USERNAME, PASSWORD, EMAIL, PHONE, ROLE, REGISTER_TIME)
            VALUES ('ai_support_bot', v_default_password, 'ai-support@campus.local', '13800009999', 'ADMIN', SYSDATE - 120);
        END IF;
    END;

    add_category('教材资料');
    add_category('数码设备');
    add_category('宿舍生活');
    add_category('服饰箱包');
    add_category('运动户外');

    add_user('张同学', 'zhang01@campus.local', '13800000001', 'USER', 90);
    add_user('李同学', 'li02@campus.local', '13800000002', 'USER', 82);
    add_user('王同学', 'wang03@campus.local', '13800000003', 'USER', 75);
    add_user('陈同学', 'chen04@campus.local', '13800000004', 'USER', 68);
    add_user('赵同学', 'zhao05@campus.local', '13800000005', 'USER', 61);
    add_user('周同学', 'zhou06@campus.local', '13800000006', 'USER', 54);
    add_user('吴同学', 'wu07@campus.local', '13800000007', 'USER', 47);
    add_user('郑同学', 'zheng08@campus.local', '13800000008', 'USER', 40);
    add_user('孙同学', 'sun09@campus.local', '13800000009', 'USER', 33);
    add_user('刘同学', 'liu10@campus.local', '13800000010', 'USER', 26);

    add_product('iPad 9 代 64G WLAN版', '2023 年购入，机身有正常使用痕迹，配原装充电器和保护壳，适合上网课、记笔记和追剧。', 1680.00, '张同学', '数码设备', 'SALE', c_product_on_sale, 1, 0, 1, 4.6, '已通过审核，当前有买家锁单。');
    add_product('罗技静音无线鼠标 M331', '按键安静，接收器齐全，滚轮顺滑，宿舍和图书馆使用都比较合适。', 129.00, '张同学', '数码设备', 'SALE', c_product_on_sale, 3, 2, 0, 19.0, '热销商品，剩余库存 1 件。');
    add_product('高等数学同济第七版教材', '书页整洁，重点章节有少量标注，适合大一和备考同学接手继续用。', 25.00, '李同学', '教材资料', 'SALE', c_product_sold, 1, 1, 0, 24.0, '商品已完成交易。');
    add_product('考研英语二真题解析', '近五年真题和解析都有，边角有翻阅痕迹，但内容完整，适合备考阶段使用。', 42.00, '李同学', '教材资料', 'SALE', c_product_on_sale, 5, 1, 0, 9.0, '已通过审核，处于稳定出单阶段。');
    add_product('宿舍折叠晾衣架', '安装简单，不占地方，平时晾衣服和毛巾都够用，搬宿舍也方便。', 36.00, '陈同学', '宿舍生活', 'SALE', c_product_on_sale, 4, 1, 0, 16.0, '销量稳定，适合继续展示。');
    add_product('小熊电煮锅 1.5L', '适合宿舍煮面和热饭，内胆干净，使用频率不高，等待补充功率说明。', 88.00, '陈同学', '宿舍生活', 'SALE', c_product_pending, 2, 0, 0, 1.7, '等待管理员审核补充功率说明。');
    add_product('羽毛球拍双拍套装', '两支拍子重量均衡，拍线状态正常，适合新手练习和宿舍双打。', 168.00, '周同学', '运动户外', 'SALE', c_product_on_sale, 5, 2, 1, 12.0, '近期咨询量高，已有一单待确认。');
    add_product('学院卫衣 M码 深灰', '版型偏宽松，衣服整体干净，但需要补充肩部细节图和尺码实测图。', 59.00, '周同学', '服饰箱包', 'SALE', c_product_rejected, 1, 0, 0, 2.4, '尺码和瑕疵说明不完整，请补图后再提交。');
    add_product('宿舍收纳推车 三层', '三层置物，带滑轮，适合放洗漱用品和零食，当前因描述不充分已下架。', 49.00, '吴同学', '宿舍生活', 'SALE', c_product_offline, 6, 1, 0, 7.2, '举报核实属实，商品下架整改。');
    add_product('小米手环 8 标准版', '表带和充电线齐全，屏幕无裂痕，步数和消息提醒功能正常。', 139.00, '吴同学', '数码设备', 'SALE', c_product_sold, 2, 1, 0, 14.5, '最近成交 1 件。');
    add_product('求购：27 英寸显示器', '想收一台宿舍可用的 27 英寸显示器，预算 450 左右，优先 IPS 屏和 HDMI 接口。', 450.00, '郑同学', '数码设备', 'WANTED', c_product_on_sale, 1, 0, 0, 3.1, '求购信息已通过审核。');
    add_product('求购：数据结构期末复习笔记', '想收整理清楚的期末复习笔记，最好带重点题型和常见考点。', 30.00, '孙同学', '教材资料', 'WANTED', c_product_on_sale, 1, 0, 0, 1.1, '求购信息已通过审核。');
    add_product('二手公路自行车 700C', '通勤代步够用，车架轻，刹车灵敏，近期刚做过基础保养。', 680.00, '郑同学', '运动户外', 'SALE', c_product_on_sale, 1, 0, 0, 6.4, '已通过审核，关注度较高。');
    add_product('九阳电热水壶 1.7L', '加热速度快，壶身干净，宿舍和办公室都能用，目前还有 1 件可卖。', 58.00, '刘同学', '宿舍生活', 'SALE', c_product_on_sale, 2, 1, 1, 10.2, '最近成交 1 件，另有 1 件待付款锁定。');
    add_product('索尼 WH-CH520 蓝牙耳机', '头梁和耳罩状态正常，续航稳定，适合日常通勤和图书馆学习。', 199.00, '张同学', '数码设备', 'SALE', c_product_sold, 1, 1, 0, 8.6, '商品已完成交易，评价较好。');

    add_product_log('iPad 9 代 64G WLAN版', '张同学', 'CREATE', NULL, c_product_pending, '已提交商品，等待管理员审核。', 4.8);
    add_product_log('iPad 9 代 64G WLAN版', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '图片和描述完整，审核通过。', 4.7);
    add_product_log('罗技静音无线鼠标 M331', '张同学', 'CREATE', NULL, c_product_pending, '已提交商品，等待管理员审核。', 19.2);
    add_product_log('罗技静音无线鼠标 M331', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '商品信息完整，审核通过。', 19.1);
    add_product_log('高等数学同济第七版教材', '李同学', 'CREATE', NULL, c_product_pending, '教材类商品已提交审核。', 24.2);
    add_product_log('高等数学同济第七版教材', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '教材信息清晰，审核通过。', 24.1);
    add_product_log('考研英语二真题解析', '李同学', 'CREATE', NULL, c_product_pending, '商品信息已提交审核。', 9.2);
    add_product_log('考研英语二真题解析', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '备考资料说明完整，审核通过。', 9.1);
    add_product_log('宿舍折叠晾衣架', '陈同学', 'CREATE', NULL, c_product_pending, '商品信息已提交审核。', 16.2);
    add_product_log('宿舍折叠晾衣架', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '生活用品图片完整，审核通过。', 16.1);
    add_product_log('小熊电煮锅 1.5L', '陈同学', 'CREATE', NULL, c_product_pending, '等待补充功率参数说明。', 1.8);
    add_product_log('羽毛球拍双拍套装', '周同学', 'CREATE', NULL, c_product_pending, '商品信息已提交审核。', 12.2);
    add_product_log('羽毛球拍双拍套装', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '运动类商品描述完整，审核通过。', 12.1);
    add_product_log('学院卫衣 M码 深灰', '周同学', 'CREATE', NULL, c_product_pending, '商品信息已提交审核。', 2.6);
    add_product_log('学院卫衣 M码 深灰', 'admin', 'AUDIT', c_product_pending, c_product_rejected, '尺码说明和细节图不足，暂不通过。', 2.5);
    add_product_log('宿舍收纳推车 三层', '吴同学', 'CREATE', NULL, c_product_pending, '商品信息已提交审核。', 7.4);
    add_product_log('宿舍收纳推车 三层', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '图片和描述可售，审核通过。', 7.3);
    add_product_log('宿舍收纳推车 三层', 'admin', 'REPORT_APPROVED', c_product_on_sale, c_product_offline, '举报核实属实，商品已下架整改。', 2.2);
    add_product_log('小米手环 8 标准版', '吴同学', 'CREATE', NULL, c_product_pending, '商品信息已提交审核。', 14.7);
    add_product_log('小米手环 8 标准版', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '数码商品审核通过。', 14.6);
    add_product_log('求购：27 英寸显示器', '郑同学', 'CREATE', NULL, c_product_pending, '求购信息已提交审核。', 3.2);
    add_product_log('求购：27 英寸显示器', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '求购条件明确，审核通过。', 3.15);
    add_product_log('求购：数据结构期末复习笔记', '孙同学', 'CREATE', NULL, c_product_pending, '求购信息已提交审核。', 1.2);
    add_product_log('求购：数据结构期末复习笔记', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '求购内容明确，审核通过。', 1.15);
    add_product_log('二手公路自行车 700C', '郑同学', 'CREATE', NULL, c_product_pending, '商品信息已提交审核。', 6.6);
    add_product_log('二手公路自行车 700C', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '车辆基础信息完整，审核通过。', 6.5);
    add_product_log('九阳电热水壶 1.7L', '刘同学', 'CREATE', NULL, c_product_pending, '商品信息已提交审核。', 10.4);
    add_product_log('九阳电热水壶 1.7L', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '生活用品审核通过。', 10.3);
    add_product_log('索尼 WH-CH520 蓝牙耳机', '张同学', 'CREATE', NULL, c_product_pending, '商品信息已提交审核。', 8.8);
    add_product_log('索尼 WH-CH520 蓝牙耳机', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '耳机类商品审核通过。', 8.7);

    add_order('王同学', '高等数学同济第七版教材', 1, 25.00, c_order_finished, '在教学楼门口当面交付，交易顺利。', 14.8);
    add_order('赵同学', '罗技静音无线鼠标 M331', 1, 129.00, c_order_finished, '图书馆门口面交，现场试用正常。', 13.2);
    add_order('郑同学', '罗技静音无线鼠标 M331', 1, 129.00, c_order_finished, '晚自习后在宿舍楼下交付。', 5.3);
    add_order('孙同学', '羽毛球拍双拍套装', 1, 168.00, c_order_finished, '体育馆门口交易，已确认收货。', 6.7);
    add_order('刘同学', 'iPad 9 代 64G WLAN版', 1, 1680.00, c_order_paid, '买家已付款，等待当面验货交接。', 1.2);
    add_order('王同学', '九阳电热水壶 1.7L', 1, 58.00, c_order_pending, '准备今晚付款后自提。', 0.8);
    add_order('赵同学', '小米手环 8 标准版', 1, 139.00, c_order_finished, '功能测试正常后完成交易。', 9.8);
    add_order('吴同学', '宿舍折叠晾衣架', 1, 36.00, c_order_finished, '晚间在宿舍楼下自提。', 11.6);
    add_order('张同学', '羽毛球拍双拍套装', 1, 168.00, c_order_finished, '社团活动后现场成交。', 2.9);
    add_order('王同学', '考研英语二真题解析', 1, 42.00, c_order_cancelled, '临时和室友拼单其他资料，主动取消。', 3.4);
    add_order('陈同学', '索尼 WH-CH520 蓝牙耳机', 1, 199.00, c_order_finished, '地铁口面交，试听无问题。', 7.9);
    add_order('刘同学', '羽毛球拍双拍套装', 1, 168.00, c_order_paid, '已付款，约周末体育馆见面。', 0.9);

    add_order_log('王同学', '高等数学同济第七版教材', '王同学', 'CREATE', NULL, c_order_pending, '订单已提交。', 14.82);
    add_order_log('王同学', '高等数学同济第七版教材', '王同学', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 14.81);
    add_order_log('王同学', '高等数学同济第七版教材', '王同学', 'COMPLETE', c_order_paid, c_order_finished, '交易完成，确认收货。', 14.79);
    add_order_log('赵同学', '罗技静音无线鼠标 M331', '赵同学', 'CREATE', NULL, c_order_pending, '订单已提交。', 13.22);
    add_order_log('赵同学', '罗技静音无线鼠标 M331', '赵同学', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 13.21);
    add_order_log('赵同学', '罗技静音无线鼠标 M331', '赵同学', 'COMPLETE', c_order_paid, c_order_finished, '买家确认收货。', 13.19);
    add_order_log('郑同学', '罗技静音无线鼠标 M331', '郑同学', 'CREATE', NULL, c_order_pending, '订单已提交。', 5.32);
    add_order_log('郑同学', '罗技静音无线鼠标 M331', '郑同学', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 5.31);
    add_order_log('郑同学', '罗技静音无线鼠标 M331', '郑同学', 'COMPLETE', c_order_paid, c_order_finished, '买家确认收货。', 5.29);
    add_order_log('孙同学', '羽毛球拍双拍套装', '孙同学', 'CREATE', NULL, c_order_pending, '订单已提交。', 6.72);
    add_order_log('孙同学', '羽毛球拍双拍套装', '孙同学', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 6.71);
    add_order_log('孙同学', '羽毛球拍双拍套装', '孙同学', 'COMPLETE', c_order_paid, c_order_finished, '买家确认收货。', 6.69);
    add_order_log('刘同学', 'iPad 9 代 64G WLAN版', '刘同学', 'CREATE', NULL, c_order_pending, '订单已提交。', 1.22);
    add_order_log('刘同学', 'iPad 9 代 64G WLAN版', '刘同学', 'PAY', c_order_pending, c_order_paid, '买家已付款，等待当面验货。', 1.21);
    add_order_log('王同学', '九阳电热水壶 1.7L', '王同学', 'CREATE', NULL, c_order_pending, '订单已提交，等待付款。', 0.82);
    add_order_log('赵同学', '小米手环 8 标准版', '赵同学', 'CREATE', NULL, c_order_pending, '订单已提交。', 9.82);
    add_order_log('赵同学', '小米手环 8 标准版', '赵同学', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 9.81);
    add_order_log('赵同学', '小米手环 8 标准版', '赵同学', 'COMPLETE', c_order_paid, c_order_finished, '交易完成。', 9.79);
    add_order_log('吴同学', '宿舍折叠晾衣架', '吴同学', 'CREATE', NULL, c_order_pending, '订单已提交。', 11.62);
    add_order_log('吴同学', '宿舍折叠晾衣架', '吴同学', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 11.61);
    add_order_log('吴同学', '宿舍折叠晾衣架', '吴同学', 'COMPLETE', c_order_paid, c_order_finished, '交易完成。', 11.59);
    add_order_log('张同学', '羽毛球拍双拍套装', '张同学', 'CREATE', NULL, c_order_pending, '订单已提交。', 2.92);
    add_order_log('张同学', '羽毛球拍双拍套装', '张同学', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 2.91);
    add_order_log('张同学', '羽毛球拍双拍套装', '张同学', 'COMPLETE', c_order_paid, c_order_finished, '买家确认收货。', 2.89);
    add_order_log('王同学', '考研英语二真题解析', '王同学', 'CREATE', NULL, c_order_pending, '订单已提交。', 3.42);
    add_order_log('王同学', '考研英语二真题解析', '王同学', 'CANCEL', c_order_pending, c_order_cancelled, '临时改变购买计划，主动取消。', 3.38);
    add_order_log('陈同学', '索尼 WH-CH520 蓝牙耳机', '陈同学', 'CREATE', NULL, c_order_pending, '订单已提交。', 7.92);
    add_order_log('陈同学', '索尼 WH-CH520 蓝牙耳机', '陈同学', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 7.91);
    add_order_log('陈同学', '索尼 WH-CH520 蓝牙耳机', '陈同学', 'COMPLETE', c_order_paid, c_order_finished, '试听后确认收货。', 7.89);
    add_order_log('刘同学', '羽毛球拍双拍套装', '刘同学', 'CREATE', NULL, c_order_pending, '订单已提交。', 0.92);
    add_order_log('刘同学', '羽毛球拍双拍套装', '刘同学', 'PAY', c_order_pending, c_order_paid, '买家已付款，等待见面。', 0.91);

    add_review('王同学', '高等数学同济第七版教材', 5, 5, 5, 5, '教材保存得很好，笔记也很清楚，拿来复习特别方便。', 14.5);
    add_review('赵同学', '罗技静音无线鼠标 M331', 5, 5, 5, 5, '鼠标手感不错，滚轮顺滑，和卖家描述一致。', 13.0);
    add_review('郑同学', '罗技静音无线鼠标 M331', 4, 4, 5, 5, '整体很好用，接收器配件齐全，沟通也很顺畅。', 5.0);
    add_review('孙同学', '羽毛球拍双拍套装', 5, 5, 4, 5, '拍子轻巧，适合新手练习，周同学回复也很快。', 6.4);
    add_review('吴同学', '宿舍折叠晾衣架', 4, 4, 4, 5, '安装比较方便，和描述差不多，作为宿舍备用够用了。', 11.2);
    add_review('赵同学', '小米手环 8 标准版', 5, 5, 5, 5, '功能正常，续航也可以，现场测试后很放心。', 9.5);
    add_review('张同学', '羽毛球拍双拍套装', 5, 5, 5, 4, '拍线状态不错，适合平时社团活动使用。', 2.6);
    add_review('陈同学', '索尼 WH-CH520 蓝牙耳机', 4, 4, 5, 5, '试听没问题，佩戴也舒服，交易过程很顺利。', 7.6);

    add_report('王同学', '宿舍收纳推车 三层', '页面里没有说明一处明显磕碰，实际成色和描述存在出入，建议管理员复核。', c_report_resolved, '举报属实，商品已下架并要求卖家补充细节说明。', 2.3, 2.2);
    add_report('赵同学', '二手公路自行车 700C', '商品页还没有写明车架尺寸和最近的维修情况，希望补充后再决定是否购买。', c_report_pending, NULL, 0.9, NULL);
    add_report('刘同学', '九阳电热水壶 1.7L', '商品页没有明确说明壶盖是否有松动，我想请管理员帮忙确认信息是否完整。', c_report_pending, NULL, 0.7, NULL);
    add_report('郑同学', '索尼 WH-CH520 蓝牙耳机', '耳罩磨损比图片里更明显一些，建议卖家后续上架时把细节图补得更完整。', c_report_resolved, '情况基本属实，已提醒卖家完善后续商品的细节展示。', 7.1, 6.9);

    COMMIT;
    RETURN;

    add_chat_message('刘同学', 'iPad 9 代 64G WLAN版', '刘同学', 'PRODUCT_CARD', NULL, 1, 1.19);
    add_chat_message('刘同学', 'iPad 9 代 64G WLAN版', '刘同学', 'TEXT', '你好，想问一下电池健康大概多少？外壳有没有明显磕碰？', 1, 1.18);
    add_chat_message('刘同学', 'iPad 9 代 64G WLAN版', '张同学', 'TEXT', '电池健康 89%，右上角有一点小划痕，功能都正常，今晚可以在图书馆门口面交。', 0, 1.15);
    set_chat_conversation_state('刘同学', 'iPad 9 代 64G WLAN版', 1, 0);

    add_chat_message('赵同学', '二手公路自行车 700C', '赵同学', 'PRODUCT_CARD', NULL, 1, 0.82);
    add_chat_message('赵同学', '二手公路自行车 700C', '赵同学', 'TEXT', '车架适合 175 左右身高吗？刹车和外胎最近换过没有？', 1, 0.81);
    add_chat_message('赵同学', '二手公路自行车 700C', '郑同学', 'TEXT', '我 173 骑着正合适，前后刹都调过，后胎上个月刚换新。', 1, 0.78);
    add_chat_message('赵同学', '二手公路自行车 700C', '赵同学', 'OFFER_CARD', '如果周末自提，620 元可以吗？', 0, 0.76, 620.00, 1, 'PENDING');
    set_chat_conversation_state('赵同学', '二手公路自行车 700C', 0, 1);

    add_chat_message('张同学', '羽毛球拍双拍套装', '张同学', 'PRODUCT_CARD', NULL, 1, 2.95);
    add_chat_message('张同学', '羽毛球拍双拍套装', '张同学', 'TEXT', '拍子线磅数大概多少？适不适合新手练习？', 1, 2.93);
    add_chat_message('张同学', '羽毛球拍双拍套装', '周同学', 'TEXT', '22 磅左右，拍子偏轻，刚入门和日常双打都挺合适。', 1, 2.90);
    set_chat_conversation_state('张同学', '羽毛球拍双拍套装', 0, 0);

    add_chat_message('王同学', '九阳电热水壶 1.7L', '王同学', 'PRODUCT_CARD', NULL, 1, 0.88);
    add_chat_message('王同学', '九阳电热水壶 1.7L', '王同学', 'TEXT', '壶盖会松吗？宿舍限功率情况下能正常用吗？', 0, 0.86);
    set_chat_conversation_state('王同学', '九阳电热水壶 1.7L', 0, 1);

    ensure_support_conversation('王同学', 1, 0.72);
    add_support_message('王同学', '王同学', '你好，我的待付款订单已经付了款，但订单中心还是显示待付款，想确认一下是不是状态还没同步。', 1, 0.72);
    add_support_message('王同学', 'ai_support_bot', '你好，这里是 AI 客服。建议你先在订单中心刷新一次，并确认支付时间和金额是否一致；如果仍未更新，我会继续转给人工客服跟进。', 1, 0.70);
    add_support_message('王同学', 'admin', '我们已经核对到支付成功，状态同步中，十分钟内会自动刷新；如果还没变化，我会继续帮你处理。', 0, 0.67);
    set_support_conversation_state('王同学', 1, 1, 0);

    ensure_support_conversation('刘同学', 0, 0.52);
    add_support_message('刘同学', '刘同学', '我举报的自行车商品现在是什么进度？如果需要补图或者聊天记录，我可以继续提供。', 1, 0.52);
    add_support_message('刘同学', 'admin', '已经进入人工复核，今天晚些时候会给你结论；如果需要补充材料，我们会在这里继续联系你。', 1, 0.49);
    add_support_message('刘同学', '刘同学', '好的，那我先等消息，谢谢。', 0, 0.46);
    set_support_conversation_state('刘同学', 0, 0, 1);

    ensure_support_conversation('赵同学', 1, 0.36);
    add_support_message('赵同学', '赵同学', '商品审核被驳回后，我已经补了细节图，还需要重新发布吗？', 1, 0.36);
    add_support_message('赵同学', 'ai_support_bot', '如果是在原商品里补充了图片和说明，可以直接重新提交审核，不需要重新创建新商品。', 0, 0.34);
    set_support_conversation_state('赵同学', 1, 1, 0);

    ensure_support_conversation('孙同学', 0, 0.22);
    add_support_message('孙同学', '孙同学', '订单取消后商品还没重新显示在我的主页，麻烦帮我看一下是不是缓存还没刷新。', 0, 0.22);
    set_support_conversation_state('孙同学', 0, 0, 1);

    add_notice('演示数据已更新为中文校园场景', '当前演示环境已切换为更贴近日常校园交易的中文数据，覆盖商品发布、求购、订单、评价、举报、买卖家沟通和客服会话等完整链路。', 'NOTICE', 'ACTIVE', 1, 0.40);
    add_notice('管理员后台联动能力已就绪', '现在可以直接在管理后台体验商品审核、订单中心、客服会话和举报处理之间的联动分析，便于演示 AI 总结、卖家画像和人工复核流程。', 'NOTICE', 'ACTIVE', 0, 0.25);
    add_notice('演示环境维护提醒', '今晚 23:30 后会进行一次演示环境备份，备份期间不影响浏览，但请尽量避免批量导入操作。', 'MAINTENANCE', 'INACTIVE', 0, 0.10);

    add_notification('admin', '新的客服会话待处理', '刘同学和孙同学的客服会话有新消息，建议优先打开客服会话页处理。', 'SYSTEM', '/support', 0, 0.18);
    add_notification('admin', '新的举报待复核', '关于二手公路自行车和九阳电热水壶的举报已进入待处理列表。', 'REPORT', '/admin?tab=reports', 0, 0.16);
    add_notification('admin', '新的待审商品', '小熊电煮锅 1.5L 目前仍在待审核状态，建议补充功率说明后再处理。', 'PRODUCT_AUDIT', '/admin?tab=products', 1, 0.14);
    add_notification('张同学', '买家已付款', '刘同学已支付 iPad 订单，请尽快与买家确认线下面交时间。', 'ORDER', '/orders', 0, 1.18);
    add_notification('王同学', '客服已回复你', '关于订单状态同步的问题，客服已在会话中给出最新处理进展。', 'SYSTEM', '/support', 0, 0.66);
    add_notification('赵同学', '商品审核建议已更新', '你的商品补充了细节图后，可以直接在原商品页重新提交审核。', 'PRODUCT_AUDIT', '/products/8', 1, 0.32);

    COMMIT;
END;
/
