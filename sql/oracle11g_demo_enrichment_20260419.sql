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

    v_default_password  USER_INFO.PASSWORD%TYPE;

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

    FUNCTION get_order_id(p_buyer_username VARCHAR2, p_product_name VARCHAR2) RETURN NUMBER IS
        v_order_id NUMBER;
        v_buyer_id NUMBER;
        v_product_id NUMBER;
    BEGIN
        v_buyer_id := get_user_id(p_buyer_username);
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

    FUNCTION get_chat_conversation_id(p_buyer_username VARCHAR2, p_product_name VARCHAR2) RETURN NUMBER IS
        v_conversation_id NUMBER;
        v_buyer_id NUMBER;
        v_product_id NUMBER;
        v_seller_id NUMBER;
    BEGIN
        v_buyer_id := get_user_id(p_buyer_username);
        v_product_id := get_product_id(p_product_name);

        SELECT SELLER_ID
          INTO v_seller_id
          FROM PRODUCT
         WHERE PRODUCT_ID = v_product_id;

        SELECT CONVERSATION_ID
          INTO v_conversation_id
          FROM CHAT_CONVERSATION
         WHERE PRODUCT_ID = v_product_id
           AND BUYER_ID = v_buyer_id
           AND SELLER_ID = v_seller_id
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

    PROCEDURE ensure_user(
        p_username    VARCHAR2,
        p_email       VARCHAR2,
        p_phone       VARCHAR2,
        p_role        VARCHAR2,
        p_days_ago    NUMBER
    ) IS
        v_exists NUMBER;
    BEGIN
        SELECT COUNT(*)
          INTO v_exists
          FROM USER_INFO
         WHERE USERNAME = p_username;

        IF v_exists = 0 THEN
            INSERT INTO USER_INFO (USERNAME, PASSWORD, EMAIL, PHONE, ROLE, REGISTER_TIME)
            VALUES (p_username, v_default_password, p_email, p_phone, p_role, SYSDATE - p_days_ago);
        ELSE
            UPDATE USER_INFO
               SET EMAIL = p_email,
                   PHONE = p_phone,
                   ROLE = p_role
             WHERE USERNAME = p_username;
        END IF;
    END;

    PROCEDURE ensure_product(
        p_name            VARCHAR2,
        p_description     VARCHAR2,
        p_price           NUMBER,
        p_seller_name     VARCHAR2,
        p_category_name   VARCHAR2,
        p_listing_type    VARCHAR2,
        p_status          VARCHAR2,
        p_total_quantity  NUMBER,
        p_sold_quantity   NUMBER,
        p_reserved_qty    NUMBER,
        p_audit_comment   VARCHAR2,
        p_days_ago        NUMBER
    ) IS
        v_exists NUMBER;
        v_seller_id NUMBER;
        v_category_id NUMBER;
    BEGIN
        v_seller_id := get_user_id(p_seller_name);
        v_category_id := get_category_id(p_category_name);

        SELECT COUNT(*)
          INTO v_exists
          FROM PRODUCT
         WHERE PRODUCT_NAME = p_name;

        IF v_exists = 0 THEN
            INSERT INTO PRODUCT (
                PRODUCT_NAME,
                DESCRIPTION,
                PRICE,
                SELLER_ID,
                CATEGORY_ID,
                LISTING_TYPE,
                STATUS,
                CREATE_TIME,
                AUDIT_COMMENT,
                TOTAL_QUANTITY,
                SOLD_QUANTITY,
                RESERVED_QUANTITY
            )
            VALUES (
                p_name,
                p_description,
                p_price,
                v_seller_id,
                v_category_id,
                p_listing_type,
                p_status,
                SYSDATE - p_days_ago,
                p_audit_comment,
                p_total_quantity,
                p_sold_quantity,
                p_reserved_qty
            );
        ELSE
            UPDATE PRODUCT
               SET DESCRIPTION = p_description,
                   PRICE = p_price,
                   SELLER_ID = v_seller_id,
                   CATEGORY_ID = v_category_id,
                   LISTING_TYPE = p_listing_type,
                   STATUS = p_status,
                   CREATE_TIME = SYSDATE - p_days_ago,
                   AUDIT_COMMENT = p_audit_comment,
                   TOTAL_QUANTITY = p_total_quantity,
                   SOLD_QUANTITY = p_sold_quantity,
                   RESERVED_QUANTITY = p_reserved_qty
             WHERE PRODUCT_NAME = p_name;
        END IF;
    END;

    PROCEDURE ensure_product_log(
        p_product_name     VARCHAR2,
        p_operator_name    VARCHAR2,
        p_action_type      VARCHAR2,
        p_previous_status  VARCHAR2,
        p_new_status       VARCHAR2,
        p_comment_text     VARCHAR2,
        p_days_ago         NUMBER
    ) IS
        v_exists NUMBER;
        v_product_id NUMBER;
        v_operator_id NUMBER;
    BEGIN
        v_product_id := get_product_id(p_product_name);
        v_operator_id := get_user_id(p_operator_name);

        SELECT COUNT(*)
          INTO v_exists
          FROM PRODUCT_AUDIT_LOG
         WHERE PRODUCT_ID = v_product_id
           AND ACTION_TYPE = p_action_type
           AND NVL(PREVIOUS_STATUS, '#') = NVL(p_previous_status, '#')
           AND NVL(NEW_STATUS, '#') = NVL(p_new_status, '#')
           AND NVL(COMMENT_TEXT, '#') = NVL(p_comment_text, '#');

        IF v_exists = 0 THEN
            INSERT INTO PRODUCT_AUDIT_LOG (
                PRODUCT_ID,
                OPERATOR_ID,
                ACTION_TYPE,
                PREVIOUS_STATUS,
                NEW_STATUS,
                COMMENT_TEXT,
                CREATE_TIME
            )
            VALUES (
                v_product_id,
                v_operator_id,
                p_action_type,
                p_previous_status,
                p_new_status,
                p_comment_text,
                SYSDATE - p_days_ago
            );
        END IF;
    END;

    PROCEDURE ensure_order(
        p_buyer_name    VARCHAR2,
        p_product_name  VARCHAR2,
        p_quantity      NUMBER,
        p_price         NUMBER,
        p_status        VARCHAR2,
        p_remark        VARCHAR2,
        p_days_ago      NUMBER
    ) IS
        v_order_id NUMBER;
        v_buyer_id NUMBER;
        v_product_id NUMBER;
    BEGIN
        v_buyer_id := get_user_id(p_buyer_name);
        v_product_id := get_product_id(p_product_name);

        BEGIN
            v_order_id := get_order_id(p_buyer_name, p_product_name);
        EXCEPTION
            WHEN NO_DATA_FOUND THEN
                v_order_id := NULL;
        END;

        IF v_order_id IS NULL THEN
            INSERT INTO ORDERS (
                BUYER_ID,
                ORDER_TIME,
                TOTAL_PRICE,
                ORDER_STATUS,
                ORDER_REMARK,
                EXPIRE_TIME
            )
            VALUES (
                v_buyer_id,
                SYSDATE - p_days_ago,
                ROUND(p_price * p_quantity, 2),
                p_status,
                p_remark,
                CASE
                    WHEN p_status = c_order_pending THEN SYSDATE - p_days_ago + (30 / 1440)
                    ELSE NULL
                END
            )
            RETURNING ORDER_ID INTO v_order_id;
        ELSE
            UPDATE ORDERS
               SET ORDER_TIME = SYSDATE - p_days_ago,
                   TOTAL_PRICE = ROUND(p_price * p_quantity, 2),
                   ORDER_STATUS = p_status,
                   ORDER_REMARK = p_remark,
                   EXPIRE_TIME = CASE
                       WHEN p_status = c_order_pending THEN SYSDATE - p_days_ago + (30 / 1440)
                       ELSE NULL
                   END
             WHERE ORDER_ID = v_order_id;
        END IF;

        UPDATE ORDER_ITEM
           SET QUANTITY = p_quantity,
               PRICE = p_price
         WHERE ORDER_ID = v_order_id
           AND PRODUCT_ID = v_product_id;

        IF SQL%ROWCOUNT = 0 THEN
            INSERT INTO ORDER_ITEM (ORDER_ID, PRODUCT_ID, QUANTITY, PRICE)
            VALUES (v_order_id, v_product_id, p_quantity, p_price);
        END IF;
    END;

    PROCEDURE ensure_order_log(
        p_buyer_name       VARCHAR2,
        p_product_name     VARCHAR2,
        p_operator_name    VARCHAR2,
        p_action_type      VARCHAR2,
        p_previous_status  VARCHAR2,
        p_new_status       VARCHAR2,
        p_note_text        VARCHAR2,
        p_days_ago         NUMBER
    ) IS
        v_exists NUMBER;
        v_order_id NUMBER;
        v_operator_id NUMBER;
    BEGIN
        v_order_id := get_order_id(p_buyer_name, p_product_name);
        v_operator_id := get_user_id(p_operator_name);

        SELECT COUNT(*)
          INTO v_exists
          FROM ORDER_STATUS_LOG
         WHERE ORDER_ID = v_order_id
           AND ACTION_TYPE = p_action_type
           AND NVL(PREVIOUS_STATUS, '#') = NVL(p_previous_status, '#')
           AND NVL(NEW_STATUS, '#') = NVL(p_new_status, '#')
           AND NVL(NOTE_TEXT, '#') = NVL(p_note_text, '#');

        IF v_exists = 0 THEN
            INSERT INTO ORDER_STATUS_LOG (
                ORDER_ID,
                OPERATOR_ID,
                ACTION_TYPE,
                PREVIOUS_STATUS,
                NEW_STATUS,
                NOTE_TEXT,
                CREATE_TIME
            )
            VALUES (
                v_order_id,
                v_operator_id,
                p_action_type,
                p_previous_status,
                p_new_status,
                p_note_text,
                SYSDATE - p_days_ago
            );
        END IF;
    END;

    PROCEDURE ensure_review(
        p_username        VARCHAR2,
        p_product_name    VARCHAR2,
        p_rating          NUMBER,
        p_desc_score      NUMBER,
        p_comm_score      NUMBER,
        p_punctual_score  NUMBER,
        p_comment_text    VARCHAR2,
        p_days_ago        NUMBER
    ) IS
        v_exists NUMBER;
        v_user_id NUMBER;
        v_product_id NUMBER;
    BEGIN
        v_user_id := get_user_id(p_username);
        v_product_id := get_product_id(p_product_name);

        SELECT COUNT(*)
          INTO v_exists
          FROM REVIEW
         WHERE USER_ID = v_user_id
           AND PRODUCT_ID = v_product_id;

        IF v_exists = 0 THEN
            INSERT INTO REVIEW (
                USER_ID,
                PRODUCT_ID,
                RATING,
                DESCRIPTION_MATCH_SCORE,
                COMMUNICATION_SCORE,
                PUNCTUALITY_SCORE,
                COMMENT_TEXT,
                REVIEW_TIME
            )
            VALUES (
                v_user_id,
                v_product_id,
                p_rating,
                p_desc_score,
                p_comm_score,
                p_punctual_score,
                p_comment_text,
                SYSDATE - p_days_ago
            );
        ELSE
            UPDATE REVIEW
               SET RATING = p_rating,
                   DESCRIPTION_MATCH_SCORE = p_desc_score,
                   COMMUNICATION_SCORE = p_comm_score,
                   PUNCTUALITY_SCORE = p_punctual_score,
                   COMMENT_TEXT = p_comment_text,
                   REVIEW_TIME = SYSDATE - p_days_ago
             WHERE USER_ID = v_user_id
               AND PRODUCT_ID = v_product_id;
        END IF;
    END;

    PROCEDURE ensure_report(
        p_reporter_name      VARCHAR2,
        p_product_name       VARCHAR2,
        p_reason             VARCHAR2,
        p_status             VARCHAR2,
        p_processed_note     VARCHAR2,
        p_report_days_ago    NUMBER,
        p_processed_days_ago NUMBER
    ) IS
        v_report_id NUMBER;
        v_reporter_id NUMBER;
        v_product_id NUMBER;
    BEGIN
        v_reporter_id := get_user_id(p_reporter_name);
        v_product_id := get_product_id(p_product_name);

        BEGIN
            SELECT REPORT_ID
              INTO v_report_id
              FROM REPORT
             WHERE REPORTER_ID = v_reporter_id
               AND PRODUCT_ID = v_product_id;
        EXCEPTION
            WHEN NO_DATA_FOUND THEN
                v_report_id := NULL;
        END;

        IF v_report_id IS NULL THEN
            INSERT INTO REPORT (
                REPORTER_ID,
                PRODUCT_ID,
                REASON,
                REPORT_TIME,
                STATUS,
                PROCESSED_NOTE,
                PROCESSED_TIME
            )
            VALUES (
                v_reporter_id,
                v_product_id,
                p_reason,
                SYSDATE - p_report_days_ago,
                p_status,
                p_processed_note,
                CASE WHEN p_processed_days_ago IS NULL THEN NULL ELSE SYSDATE - p_processed_days_ago END
            );
        ELSE
            UPDATE REPORT
               SET REASON = p_reason,
                   REPORT_TIME = SYSDATE - p_report_days_ago,
                   STATUS = p_status,
                   PROCESSED_NOTE = p_processed_note,
                   PROCESSED_TIME = CASE WHEN p_processed_days_ago IS NULL THEN NULL ELSE SYSDATE - p_processed_days_ago END
             WHERE REPORT_ID = v_report_id;
        END IF;
    END;

    PROCEDURE ensure_chat_conversation(
        p_buyer_name    VARCHAR2,
        p_product_name  VARCHAR2,
        p_days_ago      NUMBER
    ) IS
        v_exists NUMBER;
        v_buyer_id NUMBER;
        v_product_id NUMBER;
        v_seller_id NUMBER;
    BEGIN
        v_buyer_id := get_user_id(p_buyer_name);
        v_product_id := get_product_id(p_product_name);

        SELECT SELLER_ID
          INTO v_seller_id
          FROM PRODUCT
         WHERE PRODUCT_ID = v_product_id;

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
                LAST_SENDER_ID,
                BUYER_UNREAD_COUNT,
                SELLER_UNREAD_COUNT
            )
            VALUES (
                v_product_id,
                v_buyer_id,
                v_seller_id,
                SYSDATE - p_days_ago,
                SYSDATE - p_days_ago,
                'SYSTEM',
                '已创建商品咨询会话',
                NULL,
                0,
                0
            );
        END IF;
    END;

    PROCEDURE ensure_chat_message(
        p_buyer_name            VARCHAR2,
        p_product_name          VARCHAR2,
        p_sender_name           VARCHAR2,
        p_message_type          VARCHAR2,
        p_message_text          VARCHAR2,
        p_read_by_counterparty  NUMBER,
        p_days_ago              NUMBER
    ) IS
        v_exists NUMBER;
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

        SELECT COUNT(*)
          INTO v_exists
          FROM CHAT_MESSAGE
         WHERE CONVERSATION_ID = v_conversation_id
           AND SENDER_ID = v_sender_id
           AND MESSAGE_TYPE = p_message_type
           AND NVL(MESSAGE_TEXT, '#') = NVL(p_message_text, '#');

        IF p_message_type = 'PRODUCT_CARD' THEN
            SELECT p.PRICE, p.STATUS, c.CATEGORY_NAME
              INTO v_price, v_status, v_category_name
              FROM PRODUCT p
              JOIN CATEGORY c ON c.CATEGORY_ID = p.CATEGORY_ID
             WHERE p.PRODUCT_ID = v_product_id;
            v_preview := '[商品] ' || p_product_name;

            IF v_exists = 0 THEN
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
                )
                VALUES (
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
            END IF;
        ELSE
            v_preview := SUBSTR(NVL(p_message_text, p_message_type), 1, 200);

            IF v_exists = 0 THEN
                INSERT INTO CHAT_MESSAGE (
                    CONVERSATION_ID,
                    SENDER_ID,
                    MESSAGE_TYPE,
                    MESSAGE_TEXT,
                    READ_BY_COUNTERPARTY,
                    READ_TIME,
                    CREATE_TIME
                )
                VALUES (
                    v_conversation_id,
                    v_sender_id,
                    p_message_type,
                    p_message_text,
                    p_read_by_counterparty,
                    CASE WHEN p_read_by_counterparty = 1 THEN v_message_time + (5 / 1440) ELSE NULL END,
                    v_message_time
                );
            END IF;
        END IF;

        UPDATE CHAT_CONVERSATION
           SET LAST_MESSAGE_TIME = v_message_time,
               LAST_MESSAGE_TYPE = p_message_type,
               LAST_MESSAGE_PREVIEW = v_preview,
               LAST_SENDER_ID = v_sender_id
         WHERE CONVERSATION_ID = v_conversation_id;
    END;

    PROCEDURE set_chat_conversation_state(
        p_buyer_name      VARCHAR2,
        p_product_name    VARCHAR2,
        p_buyer_unread    NUMBER,
        p_seller_unread   NUMBER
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
        p_username      VARCHAR2,
        p_ai_enabled    NUMBER,
        p_days_ago      NUMBER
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
                LAST_SENDER_ID,
                USER_UNREAD_COUNT,
                ADMIN_UNREAD_COUNT,
                AI_ASSISTANT_ENABLED
            )
            VALUES (
                v_user_id,
                SYSDATE - p_days_ago,
                SYSDATE - p_days_ago,
                '已创建客服会话',
                NULL,
                0,
                0,
                p_ai_enabled
            );
        ELSE
            UPDATE SUPPORT_CONVERSATION
               SET AI_ASSISTANT_ENABLED = p_ai_enabled
             WHERE USER_ID = v_user_id;
        END IF;
    END;

    PROCEDURE ensure_support_message(
        p_username               VARCHAR2,
        p_sender_name            VARCHAR2,
        p_message_text           VARCHAR2,
        p_read_by_counterparty   NUMBER,
        p_days_ago               NUMBER
    ) IS
        v_exists NUMBER;
        v_conversation_id NUMBER;
        v_sender_id NUMBER;
        v_message_time DATE;
    BEGIN
        ensure_support_conversation(p_username, 1, p_days_ago);
        v_conversation_id := get_support_conversation_id(p_username);
        v_sender_id := get_user_id(p_sender_name);
        v_message_time := SYSDATE - p_days_ago;

        SELECT COUNT(*)
          INTO v_exists
          FROM SUPPORT_MESSAGE
         WHERE CONVERSATION_ID = v_conversation_id
           AND SENDER_ID = v_sender_id
           AND MESSAGE_TEXT = p_message_text;

        IF v_exists = 0 THEN
            INSERT INTO SUPPORT_MESSAGE (
                CONVERSATION_ID,
                SENDER_ID,
                MESSAGE_TEXT,
                READ_BY_COUNTERPARTY,
                READ_TIME,
                CREATE_TIME
            )
            VALUES (
                v_conversation_id,
                v_sender_id,
                p_message_text,
                p_read_by_counterparty,
                CASE WHEN p_read_by_counterparty = 1 THEN v_message_time + (5 / 1440) ELSE NULL END,
                v_message_time
            );
        END IF;

        UPDATE SUPPORT_CONVERSATION
           SET LAST_MESSAGE_TIME = v_message_time,
               LAST_MESSAGE_PREVIEW = SUBSTR(p_message_text, 1, 200),
               LAST_SENDER_ID = v_sender_id
         WHERE CONVERSATION_ID = v_conversation_id;
    END;

    PROCEDURE set_support_conversation_state(
        p_username         VARCHAR2,
        p_ai_enabled       NUMBER,
        p_user_unread      NUMBER,
        p_admin_unread     NUMBER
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

    PROCEDURE ensure_notice(
        p_title         VARCHAR2,
        p_content       VARCHAR2,
        p_notice_type   VARCHAR2,
        p_notice_status VARCHAR2,
        p_pinned        NUMBER,
        p_creator_name  VARCHAR2,
        p_days_ago      NUMBER
    ) IS
        v_exists NUMBER;
        v_creator_id NUMBER;
    BEGIN
        v_creator_id := get_user_id(p_creator_name);

        SELECT COUNT(*)
          INTO v_exists
          FROM SYSTEM_NOTICE
         WHERE TITLE = p_title;

        IF v_exists = 0 THEN
            INSERT INTO SYSTEM_NOTICE (
                TITLE,
                CONTENT,
                NOTICE_TYPE,
                NOTICE_STATUS,
                PINNED,
                CREATED_BY,
                CREATED_TIME,
                UPDATED_TIME
            )
            VALUES (
                p_title,
                TO_CLOB(p_content),
                p_notice_type,
                p_notice_status,
                p_pinned,
                v_creator_id,
                SYSDATE - p_days_ago,
                SYSDATE - p_days_ago
            );
        ELSE
            UPDATE SYSTEM_NOTICE
               SET CONTENT = TO_CLOB(p_content),
                   NOTICE_TYPE = p_notice_type,
                   NOTICE_STATUS = p_notice_status,
                   PINNED = p_pinned,
                   CREATED_BY = v_creator_id,
                   CREATED_TIME = SYSDATE - p_days_ago,
                   UPDATED_TIME = SYSDATE - p_days_ago
             WHERE TITLE = p_title;
        END IF;
    END;

    PROCEDURE ensure_notification(
        p_username           VARCHAR2,
        p_title              VARCHAR2,
        p_content            VARCHAR2,
        p_type               VARCHAR2,
        p_target_path        VARCHAR2,
        p_read_status        NUMBER,
        p_days_ago           NUMBER
    ) IS
        v_exists NUMBER;
        v_user_id NUMBER;
    BEGIN
        v_user_id := get_user_id(p_username);

        SELECT COUNT(*)
          INTO v_exists
          FROM USER_NOTIFICATION
         WHERE USER_ID = v_user_id
           AND TITLE = p_title
           AND CONTENT = p_content;

        IF v_exists = 0 THEN
            INSERT INTO USER_NOTIFICATION (
                USER_ID,
                TITLE,
                CONTENT,
                NOTIFICATION_TYPE,
                TARGET_PATH,
                READ_STATUS,
                CREATE_TIME,
                READ_TIME
            )
            VALUES (
                v_user_id,
                p_title,
                p_content,
                p_type,
                p_target_path,
                p_read_status,
                SYSDATE - p_days_ago,
                CASE WHEN p_read_status = 1 THEN SYSDATE - p_days_ago + (10 / 1440) ELSE NULL END
            );
        END IF;
    END;

BEGIN
    SELECT PASSWORD
      INTO v_default_password
      FROM USER_INFO
     WHERE USERNAME = 'student';

    UPDATE PRODUCT
       SET PRODUCT_NAME = '宿舍抽屉分隔收纳盒（联调样例）',
           DESCRIPTION = '该记录来自历史重复点击下单联调样例，现统一整理为中文名称，便于前端演示异常订单与取消流程。',
           AUDIT_COMMENT = '历史联调样例，保留用于重复提交与取消订单场景演示。'
     WHERE PRODUCT_NAME = 'double_click_order_test_0414230125';

    ensure_user('陈知远', 'chen.zhiyuan@campus.local', '13810010001', 'USER', 18);
    ensure_user('林知夏', 'lin.zhixia@campus.local', '13810010002', 'USER', 16);
    ensure_user('赵一鸣', 'zhao.yiming@campus.local', '13810010003', 'USER', 12);
    ensure_user('沈嘉宁', 'shen.jianing@campus.local', '13810010004', 'USER', 10);
    ensure_user('苏晚晴', 'su.wanqing@campus.local', '13810010005', 'USER', 9);
    ensure_user('王可心', 'wang.kexin@campus.local', '13910020001', 'USER', 8);
    ensure_user('周沐晨', 'zhou.muchen@campus.local', '13910020002', 'USER', 8);
    ensure_user('刘子涵', 'liu.zihan@campus.local', '13910020003', 'USER', 7);
    ensure_user('许嘉禾', 'xu.jiahe@campus.local', '13910020004', 'USER', 7);
    ensure_user('唐思远', 'tang.siyuan@campus.local', '13910020005', 'USER', 6);
    ensure_user('高若宁', 'gao.ruoning@campus.local', '13910020006', 'USER', 6);

    ensure_product(
        '九成新 iPad 9 64G WiFi版',
        '仅用于上课记笔记和看网课，屏幕无明显划痕，电池健康正常，附原装充电器与保护壳，支持当面验机。',
        1680.00, '陈知远', '电子产品', 'SALE', c_product_sold, 1, 1, 0,
        '交易已完成，适合作为高单价热销样例。', 4.8
    );
    ensure_product(
        '小米手环 8 标准版',
        '三条腕带一起出，心率和睡眠监测功能正常，适合晨跑、健身和日常记步，支持食堂或操场当面自提。',
        129.00, '陈知远', '电子产品', 'SALE', c_product_on_sale, 4, 3, 0,
        '库存余 1 件，近期咨询量高。', 2.4
    );
    ensure_product(
        'Anker 65W 氮化镓充电器',
        '双口快充，适合笔记本和手机一起充电，插头边角轻微磨损但功能正常，附一条 Type-C 线。',
        119.00, '陈知远', '电子产品', 'SALE', c_product_on_sale, 3, 2, 0,
        '近期转化稳定，适合做配件类热销分析。', 1.9
    );
    ensure_product(
        '考研政治肖秀荣资料合集',
        '包含核心考点小册、冲刺背诵笔记和做题标记，书页完整，适合二战或跨考同学节省备考成本。',
        42.00, '林知夏', '书籍', 'SALE', c_product_on_sale, 3, 2, 0,
        '审核通过，资料类商品成交稳定。', 3.6
    );
    ensure_product(
        '宿舍折叠电脑桌',
        '桌面宽度够放 14 寸笔记本和教材，支架稳固，可折叠收纳，适合宿舍床上学习和追剧使用。',
        68.00, '林知夏', '生活用品', 'SALE', c_product_on_sale, 5, 1, 0,
        '浏览量较高但转化一般，适合做滞销分析。', 1.6
    );
    ensure_product(
        '晨跑速干运动外套 L码',
        '轻薄透气，适合春秋晨跑和晚自习回宿舍穿，袖口无明显起球，洗后干得很快。',
        49.00, '林知夏', '服装', 'SALE', c_product_on_sale, 2, 0, 0,
        '审核通过，等待更多咨询与成交。', 1.2
    );
    ensure_product(
        '迪卡侬瑜伽垫 8mm',
        '厚度足够做拉伸和宿舍跟练，表面防滑，颜色耐脏，支持打包带一起带走，适合做高销量运动类样例。',
        36.00, '赵一鸣', '运动器材与健身', 'SALE', c_product_on_sale, 6, 5, 0,
        '近期卖得很快，库存仅剩 1 件。', 3.1
    );
    ensure_product(
        '羽毛球训练拍 单拍',
        '适合校队训练和周末约球，拍框无裂痕，线床弹性正常，拍柄手胶刚换不久。',
        88.00, '赵一鸣', '运动器材与健身', 'SALE', c_product_on_sale, 2, 0, 0,
        '新近上架，等待首批成交。', 0.8
    );
    ensure_product(
        '毕业答辩便携投影仪',
        '体积小，接口齐全，适合宿舍试片和毕业答辩临时演示，已上传基础图片，等待管理员复核细节。',
        299.00, '赵一鸣', '电子产品', 'SALE', c_product_pending, 1, 0, 0,
        '等待管理员审核接口与亮度说明。', 0.3
    );
    ensure_product(
        '宿舍小冰箱 8L 静音款',
        '适合放酸奶、饮料和面膜，制冷功能正常，但近期因描述细节不完整被举报核实，现已下架整改。',
        169.00, '沈嘉宁', '生活用品', 'SALE', c_product_offline, 2, 0, 0,
        '举报成立，已下架并要求补充功耗与噪音说明。', 2.8
    );
    ensure_product(
        'ins风床边地毯 1.2米',
        '浅米色短绒地毯，适合宿舍床边或衣柜前使用，边缘有轻微卷边，拍照氛围感不错。',
        29.00, '沈嘉宁', '生活用品', 'SALE', c_product_on_sale, 2, 1, 0,
        '已产生真实成交，但评价反馈一般。', 5.2
    );
    ensure_product(
        '学院风针织马甲 S码',
        '版型偏修身，适合衬衫叠穿，颜色是低饱和燕麦色，适合春季课堂和拍证件照穿搭。',
        39.00, '沈嘉宁', '服装', 'SALE', c_product_on_sale, 3, 0, 0,
        '近期有取消订单，需继续观察成交稳定性。', 0.7
    );
    ensure_product(
        '春季针织开衫 女款M码',
        '厚薄适中，适合教室空调房和早晚通勤，扣子完整，颜色温和，拍照和日常搭配都很实穿。',
        59.00, '苏晚晴', '服装', 'SALE', c_product_on_sale, 2, 1, 0,
        '审核通过，成交反馈较好。', 4.2
    );
    ensure_product(
        '宿舍收纳推车 三层',
        '三层滚轮推车，适合放零食、洗护用品和打印纸，轮子顺滑，女生宿舍搬动也不费劲。',
        38.00, '苏晚晴', '生活用品', 'SALE', c_product_on_sale, 4, 2, 0,
        '成交稳定，适合生活用品复购分析。', 2.2
    );
    ensure_product(
        '社团主持礼服外套 L码',
        '黑色基础款礼服外套，适合主持和答辩场景，但当前缺少上身图与尺码细节，已驳回补充。',
        79.00, '苏晚晴', '服装', 'SALE', c_product_rejected, 1, 0, 0,
        '图片缺少正反面与尺码说明，已驳回。', 0.5
    );
    ensure_product(
        '想收 27 寸显示器',
        '优先想收 2K 分辨率或 IPS 面板的 27 寸显示器，接口正常即可，预算 450 元左右，可在图书馆北门面交。',
        450.00, '王可心', '电子产品', 'WANTED', c_product_on_sale, 1, 0, 0,
        '求购信息完整，可直接进入沟通。', 1.1
    );
    ensure_product(
        '求购考研数学李永乐复习全书',
        '想收一套纸张干净、无大面积笔记的复习全书和讲义，最好是近两年版本，价格可合理协商。',
        65.00, '刘子涵', '书籍', 'WANTED', c_product_on_sale, 1, 0, 0,
        '求购信息完整，适合做求购场景演示。', 0.9
    );
    ensure_product(
        '想收宿舍午休折叠床垫',
        '想收一张宿舍午休用的轻薄折叠床垫，宽度 0.8 米左右即可，希望方便卷起收纳。',
        55.00, '唐思远', '生活用品', 'WANTED', c_product_pending, 1, 0, 0,
        '信息已提交，等待管理员审核。', 0.4
    );

    ensure_product_log('九成新 iPad 9 64G WiFi版', '陈知远', 'CREATE', NULL, c_product_pending, '卖家提交高价值数码商品，等待审核。', 4.95);
    ensure_product_log('九成新 iPad 9 64G WiFi版', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '管理员核验图片与序列号说明后通过。', 4.85);
    ensure_product_log('九成新 iPad 9 64G WiFi版', '王可心', 'ORDER_COMPLETED', c_product_on_sale, c_product_sold, '交易完成，商品已售出。', 4.50);

    ensure_product_log('小米手环 8 标准版', '陈知远', 'CREATE', NULL, c_product_pending, '卖家已提交运动穿戴商品，等待审核。', 2.55);
    ensure_product_log('小米手环 8 标准版', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '审核通过，保留 1 件库存继续售卖。', 2.45);

    ensure_product_log('Anker 65W 氮化镓充电器', '陈知远', 'CREATE', NULL, c_product_pending, '卖家提交快充配件商品，等待审核。', 2.05);
    ensure_product_log('Anker 65W 氮化镓充电器', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '审核通过，支持多件库存演示。', 1.95);

    ensure_product_log('考研政治肖秀荣资料合集', '林知夏', 'CREATE', NULL, c_product_pending, '卖家提交考研资料，等待审核。', 3.75);
    ensure_product_log('考研政治肖秀荣资料合集', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '资料说明清晰，审核通过。', 3.65);

    ensure_product_log('宿舍折叠电脑桌', '林知夏', 'CREATE', NULL, c_product_pending, '卖家提交宿舍桌类商品，等待审核。', 1.75);
    ensure_product_log('宿舍折叠电脑桌', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '审核通过，商品已展示。', 1.65);

    ensure_product_log('晨跑速干运动外套 L码', '林知夏', 'CREATE', NULL, c_product_pending, '卖家提交服装商品，等待审核。', 1.35);
    ensure_product_log('晨跑速干运动外套 L码', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '审核通过，等待成交。', 1.25);

    ensure_product_log('迪卡侬瑜伽垫 8mm', '赵一鸣', 'CREATE', NULL, c_product_pending, '卖家提交运动用品，等待审核。', 3.25);
    ensure_product_log('迪卡侬瑜伽垫 8mm', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '审核通过，支持多件库存售卖。', 3.15);

    ensure_product_log('羽毛球训练拍 单拍', '赵一鸣', 'CREATE', NULL, c_product_pending, '卖家提交运动器材，等待审核。', 0.95);
    ensure_product_log('羽毛球训练拍 单拍', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '审核通过，商品已上架。', 0.85);

    ensure_product_log('毕业答辩便携投影仪', '赵一鸣', 'CREATE', NULL, c_product_pending, '已提交基础资料，等待管理员审核亮度与接口信息。', 0.35);

    ensure_product_log('宿舍小冰箱 8L 静音款', '沈嘉宁', 'CREATE', NULL, c_product_pending, '卖家提交家电类商品，等待审核。', 3.00);
    ensure_product_log('宿舍小冰箱 8L 静音款', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '初审通过，先进入前台展示。', 2.95);
    ensure_product_log('宿舍小冰箱 8L 静音款', 'admin', 'REPORT_APPROVED', c_product_on_sale, c_product_offline, '举报成立，已下架并要求卖家补充核心参数。', 2.70);

    ensure_product_log('ins风床边地毯 1.2米', '沈嘉宁', 'CREATE', NULL, c_product_pending, '卖家提交生活用品，等待审核。', 5.40);
    ensure_product_log('ins风床边地毯 1.2米', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '审核通过，允许展示。', 5.30);

    ensure_product_log('学院风针织马甲 S码', '沈嘉宁', 'CREATE', NULL, c_product_pending, '卖家提交服装商品，等待审核。', 0.90);
    ensure_product_log('学院风针织马甲 S码', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '审核通过，商品已上架。', 0.80);

    ensure_product_log('春季针织开衫 女款M码', '苏晚晴', 'CREATE', NULL, c_product_pending, '卖家提交开衫商品，等待审核。', 4.35);
    ensure_product_log('春季针织开衫 女款M码', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '审核通过，商品已展示。', 4.25);

    ensure_product_log('宿舍收纳推车 三层', '苏晚晴', 'CREATE', NULL, c_product_pending, '卖家提交收纳类商品，等待审核。', 2.35);
    ensure_product_log('宿舍收纳推车 三层', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '审核通过，适合宿舍生活场景展示。', 2.25);

    ensure_product_log('社团主持礼服外套 L码', '苏晚晴', 'CREATE', NULL, c_product_pending, '卖家提交礼服外套，等待审核。', 0.60);
    ensure_product_log('社团主持礼服外套 L码', 'admin', 'AUDIT', c_product_pending, c_product_rejected, '缺少尺码和上身图，审核驳回。', 0.50);

    ensure_product_log('想收 27 寸显示器', '王可心', 'CREATE', NULL, c_product_pending, '已提交求购信息，等待审核。', 1.20);
    ensure_product_log('想收 27 寸显示器', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '求购信息完整，审核通过。', 1.10);

    ensure_product_log('求购考研数学李永乐复习全书', '刘子涵', 'CREATE', NULL, c_product_pending, '已提交求购信息，等待审核。', 1.00);
    ensure_product_log('求购考研数学李永乐复习全书', 'admin', 'AUDIT', c_product_pending, c_product_on_sale, '求购信息清晰，审核通过。', 0.90);

    ensure_product_log('想收宿舍午休折叠床垫', '唐思远', 'CREATE', NULL, c_product_pending, '已提交求购信息，等待管理员审核。', 0.45);

    ensure_order('王可心', '九成新 iPad 9 64G WiFi版', 1, 1680.00, c_order_finished, '图书馆东门当面验机后成交。', 4.5);
    ensure_order('周沐晨', '小米手环 8 标准版', 2, 129.00, c_order_finished, '晨跑社团同学一起收走两件。', 2.1);
    ensure_order('刘子涵', '小米手环 8 标准版', 1, 129.00, c_order_finished, '晚自习后食堂门口自提。', 1.9);
    ensure_order('高若宁', 'Anker 65W 氮化镓充电器', 2, 119.00, c_order_finished, '同宿舍一起拼单，已确认收货。', 1.6);
    ensure_order('许嘉禾', '考研政治肖秀荣资料合集', 1, 42.00, c_order_finished, '图书馆门口面交完成。', 3.2);
    ensure_order('唐思远', '考研政治肖秀荣资料合集', 1, 42.00, c_order_finished, '教学楼下当面交易完成。', 2.7);
    ensure_order('高若宁', '宿舍折叠电脑桌', 1, 68.00, c_order_cancelled, '尺寸和床铺不太匹配，买家取消。', 1.3);
    ensure_order('周沐晨', '迪卡侬瑜伽垫 8mm', 2, 36.00, c_order_finished, '健身搭子一起下单。', 2.7);
    ensure_order('王可心', '迪卡侬瑜伽垫 8mm', 3, 36.00, c_order_finished, '社团团购三件，已完成。', 2.5);
    ensure_order('高若宁', 'ins风床边地毯 1.2米', 1, 29.00, c_order_finished, '宿舍试铺后确认收货。', 4.9);
    ensure_order('刘子涵', '学院风针织马甲 S码', 1, 39.00, c_order_cancelled, '尺码偏小，沟通后取消订单。', 0.6);
    ensure_order('王可心', '春季针织开衫 女款M码', 1, 59.00, c_order_finished, '周末社团活动前自提。', 3.8);
    ensure_order('周沐晨', '宿舍收纳推车 三层', 2, 38.00, c_order_finished, '宿舍拼单，两件一起带走。', 1.8);

    ensure_order_log('王可心', '九成新 iPad 9 64G WiFi版', '王可心', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 4.52);
    ensure_order_log('王可心', '九成新 iPad 9 64G WiFi版', '王可心', 'PAY', c_order_pending, c_order_paid, '买家已付款并预约验机。', 4.51);
    ensure_order_log('王可心', '九成新 iPad 9 64G WiFi版', '王可心', 'COMPLETE', c_order_paid, c_order_finished, '交易完成，买家已确认收货。', 4.49);

    ensure_order_log('周沐晨', '小米手环 8 标准版', '周沐晨', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 2.12);
    ensure_order_log('周沐晨', '小米手环 8 标准版', '周沐晨', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 2.11);
    ensure_order_log('周沐晨', '小米手环 8 标准版', '周沐晨', 'COMPLETE', c_order_paid, c_order_finished, '买家已确认收货。', 2.09);

    ensure_order_log('刘子涵', '小米手环 8 标准版', '刘子涵', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 1.92);
    ensure_order_log('刘子涵', '小米手环 8 标准版', '刘子涵', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 1.91);
    ensure_order_log('刘子涵', '小米手环 8 标准版', '刘子涵', 'COMPLETE', c_order_paid, c_order_finished, '买家已确认收货。', 1.89);

    ensure_order_log('高若宁', 'Anker 65W 氮化镓充电器', '高若宁', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 1.62);
    ensure_order_log('高若宁', 'Anker 65W 氮化镓充电器', '高若宁', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 1.61);
    ensure_order_log('高若宁', 'Anker 65W 氮化镓充电器', '高若宁', 'COMPLETE', c_order_paid, c_order_finished, '买家已确认收货。', 1.59);

    ensure_order_log('许嘉禾', '考研政治肖秀荣资料合集', '许嘉禾', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 3.22);
    ensure_order_log('许嘉禾', '考研政治肖秀荣资料合集', '许嘉禾', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 3.21);
    ensure_order_log('许嘉禾', '考研政治肖秀荣资料合集', '许嘉禾', 'COMPLETE', c_order_paid, c_order_finished, '买家已确认收货。', 3.19);

    ensure_order_log('唐思远', '考研政治肖秀荣资料合集', '唐思远', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 2.72);
    ensure_order_log('唐思远', '考研政治肖秀荣资料合集', '唐思远', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 2.71);
    ensure_order_log('唐思远', '考研政治肖秀荣资料合集', '唐思远', 'COMPLETE', c_order_paid, c_order_finished, '买家已确认收货。', 2.69);

    ensure_order_log('高若宁', '宿舍折叠电脑桌', '高若宁', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 1.32);
    ensure_order_log('高若宁', '宿舍折叠电脑桌', '高若宁', 'CANCEL', c_order_pending, c_order_cancelled, '因尺寸不合适取消订单。', 1.28);

    ensure_order_log('周沐晨', '迪卡侬瑜伽垫 8mm', '周沐晨', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 2.72);
    ensure_order_log('周沐晨', '迪卡侬瑜伽垫 8mm', '周沐晨', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 2.71);
    ensure_order_log('周沐晨', '迪卡侬瑜伽垫 8mm', '周沐晨', 'COMPLETE', c_order_paid, c_order_finished, '买家已确认收货。', 2.69);

    ensure_order_log('王可心', '迪卡侬瑜伽垫 8mm', '王可心', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 2.52);
    ensure_order_log('王可心', '迪卡侬瑜伽垫 8mm', '王可心', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 2.51);
    ensure_order_log('王可心', '迪卡侬瑜伽垫 8mm', '王可心', 'COMPLETE', c_order_paid, c_order_finished, '买家已确认收货。', 2.49);

    ensure_order_log('高若宁', 'ins风床边地毯 1.2米', '高若宁', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 4.92);
    ensure_order_log('高若宁', 'ins风床边地毯 1.2米', '高若宁', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 4.91);
    ensure_order_log('高若宁', 'ins风床边地毯 1.2米', '高若宁', 'COMPLETE', c_order_paid, c_order_finished, '买家已确认收货。', 4.89);

    ensure_order_log('刘子涵', '学院风针织马甲 S码', '刘子涵', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 0.62);
    ensure_order_log('刘子涵', '学院风针织马甲 S码', '刘子涵', 'CANCEL', c_order_pending, c_order_cancelled, '尺码不合适，订单取消。', 0.58);

    ensure_order_log('王可心', '春季针织开衫 女款M码', '王可心', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 3.82);
    ensure_order_log('王可心', '春季针织开衫 女款M码', '王可心', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 3.81);
    ensure_order_log('王可心', '春季针织开衫 女款M码', '王可心', 'COMPLETE', c_order_paid, c_order_finished, '买家已确认收货。', 3.79);

    ensure_order_log('周沐晨', '宿舍收纳推车 三层', '周沐晨', 'CREATE', NULL, c_order_pending, '买家已提交订单。', 1.82);
    ensure_order_log('周沐晨', '宿舍收纳推车 三层', '周沐晨', 'PAY', c_order_pending, c_order_paid, '买家已付款。', 1.81);
    ensure_order_log('周沐晨', '宿舍收纳推车 三层', '周沐晨', 'COMPLETE', c_order_paid, c_order_finished, '买家已确认收货。', 1.79);

    ensure_review('王可心', '九成新 iPad 9 64G WiFi版', 5, 5, 5, 5, '成色和描述基本一致，现场验机很顺利，卖家准备得也比较充分。', 4.4);
    ensure_review('周沐晨', '小米手环 8 标准版', 5, 5, 5, 4, '手环电量和表带情况都不错，卖家回复快，适合做运动用。', 2.0);
    ensure_review('刘子涵', '小米手环 8 标准版', 5, 5, 4, 5, '约在操场边面交，体验很好，和图里看到的差不多。', 1.8);
    ensure_review('高若宁', 'Anker 65W 氮化镓充电器', 4, 4, 5, 5, '充电速度正常，带回宿舍就能用，整体满意。', 1.5);
    ensure_review('许嘉禾', '考研政治肖秀荣资料合集', 5, 5, 5, 5, '重点标记很实用，适合冲刺阶段，卖家也主动说明了笔记情况。', 3.0);
    ensure_review('唐思远', '考研政治肖秀荣资料合集', 4, 4, 5, 4, '资料比较齐，内容和描述吻合，面交也准时。', 2.6);
    ensure_review('周沐晨', '迪卡侬瑜伽垫 8mm', 5, 5, 5, 5, '垫子厚度合适，没有明显异味，宿舍跟练很够用。', 2.6);
    ensure_review('王可心', '迪卡侬瑜伽垫 8mm', 4, 4, 4, 5, '整体不错，适合团练使用，就是边角有一点压痕。', 2.4);
    ensure_review('高若宁', 'ins风床边地毯 1.2米', 2, 2, 3, 3, '颜色比图片偏暗，铺开后边角卷得比较明显，和预期有差距。', 4.8);
    ensure_review('王可心', '春季针织开衫 女款M码', 5, 5, 5, 5, '版型和颜色都很适合日常上课穿，卖家沟通也很细致。', 3.7);
    ensure_review('周沐晨', '宿舍收纳推车 三层', 4, 4, 4, 5, '推起来比较顺，放零食和洗护用品很方便，整体实用。', 1.7);

    ensure_report('唐思远', '宿舍小冰箱 8L 静音款', '页面上没有写清楚功耗、噪音和制冷方式，担心买回宿舍后不适合使用，申请管理员核实。', c_report_resolved,
        '经核查，商品核心参数说明确实不完整，举报成立，已下架并通知卖家补充信息。', 2.75, 2.65);
    ensure_report('周沐晨', 'ins风床边地毯 1.2米', '实物颜色和图片存在差异，地毯边缘卷边较明显，建议管理员进一步核实是否需要补充说明。', c_report_pending,
        NULL, 4.75, NULL);
    ensure_report('王可心', '羽毛球训练拍 单拍', '想确认一下拍框和拍线是否有更近距离实拍图，目前信息基本够用，但我希望管理员帮忙再看一眼。', c_report_pending,
        NULL, 0.65, NULL);

    ensure_chat_message('王可心', '九成新 iPad 9 64G WiFi版', '王可心', 'PRODUCT_CARD', NULL, 1, 4.72);
    ensure_chat_message('王可心', '九成新 iPad 9 64G WiFi版', '王可心', 'TEXT', '你好，请问这台 iPad 电池健康和配件情况怎么样？可以当面验机吗？', 1, 4.70);
    ensure_chat_message('王可心', '九成新 iPad 9 64G WiFi版', '陈知远', 'TEXT', '可以的，原装充电器和保护壳都在，今晚七点后能在图书馆东门当面验机。', 1, 4.67);
    ensure_chat_message('王可心', '九成新 iPad 9 64G WiFi版', '王可心', 'TEXT', '那我今晚过去看看，如果没问题就直接成交。', 1, 4.64);
    set_chat_conversation_state('王可心', '九成新 iPad 9 64G WiFi版', 0, 0);

    ensure_chat_message('高若宁', '宿舍折叠电脑桌', '高若宁', 'PRODUCT_CARD', NULL, 1, 1.52);
    ensure_chat_message('高若宁', '宿舍折叠电脑桌', '高若宁', 'TEXT', '请问桌腿高度固定吗？我宿舍床铺空间比较小，怕放不下。', 1, 1.50);
    ensure_chat_message('高若宁', '宿舍折叠电脑桌', '林知夏', 'TEXT', '高度是固定的，我可以拍一张展开后的尺寸图给你参考。', 1, 1.46);
    ensure_chat_message('高若宁', '宿舍折叠电脑桌', '高若宁', 'TEXT', '我量了一下还是略大一点，这单我先不拍了，抱歉。', 1, 1.41);
    set_chat_conversation_state('高若宁', '宿舍折叠电脑桌', 0, 0);

    ensure_chat_message('陈知远', '想收 27 寸显示器', '陈知远', 'PRODUCT_CARD', NULL, 1, 0.98);
    ensure_chat_message('陈知远', '想收 27 寸显示器', '陈知远', 'TEXT', '我这边有一台 27 寸 IPS 显示器想出，接口正常，你预算 450 左右的话可以聊。', 1, 0.95);
    ensure_chat_message('陈知远', '想收 27 寸显示器', '王可心', 'TEXT', '可以，我更在意亮点和色偏问题，如果方便的话麻烦拍一下纯白底和接口图。', 0, 0.91);
    set_chat_conversation_state('陈知远', '想收 27 寸显示器', 0, 1);

    ensure_support_conversation('王可心', 1, 0.55);
    ensure_support_message('王可心', '王可心', '你好，我想问一下订单完成后在哪里可以查看交易凭证？如果后续需要售后，是不是还可以继续在这里联系客服？', 1, 0.54);
    ensure_support_message('王可心', 'ai_support_bot', '你好，这里是 AI 客服。交易完成后可以先到订单中心查看详情和状态记录；如果后续涉及售后、举报或订单处理，你仍然可以继续在本会话补充信息，我们会视情况转人工客服跟进。', 1, 0.52);
    set_support_conversation_state('王可心', 1, 0, 0);

    ensure_support_conversation('唐思远', 0, 0.32);
    ensure_support_message('唐思远', '唐思远', '你好，我之前提交的小冰箱举报现在是什么进度？我主要想确认管理员是不是已经看到并处理了。', 0, 0.31);
    ensure_support_message('唐思远', 'admin', '已经收到你的举报并完成核查，当前该商品已被下架整改。后续如果卖家重新提交，我们会重新审核关键参数后再决定是否恢复展示。', 1, 0.27);
    ensure_support_message('唐思远', '唐思远', '好的，明白了，谢谢回复。', 1, 0.24);
    set_support_conversation_state('唐思远', 0, 0, 0);

    ensure_support_conversation('高若宁', 0, 0.18);
    ensure_support_message('高若宁', '高若宁', '订单取消以后商品又重新上架了，我想确认一下这种情况是不是正常逻辑？', 0, 0.17);
    set_support_conversation_state('高若宁', 0, 0, 1);

    ensure_notice(
        '毕业季闲置热卖专题已开放',
        '平台已补充一批更贴近中国校园场景的演示数据，包含数码、考研资料、宿舍收纳、服饰和运动用品等类型，可用于首页筛选、后台统计、卖家画像和热销分析演示。',
        'NOTICE', 'ACTIVE', 1, 'admin', 0.40
    );
    ensure_notice(
        '管理员看板演示提示',
        '当前演示环境已补充热销商品、滞销商品、待审商品、举报成立商品、AI 客服会话和人工客服会话样本，便于展示订单中心、客服会话、个人信息和管理后台联动分析。',
        'NOTICE', 'ACTIVE', 0, 'admin', 0.25
    );

    ensure_notification('admin', '有新的待处理举报', '请关注“羽毛球训练拍 单拍”和“ins风床边地毯 1.2米”的用户反馈。', 'REPORT', '/admin?tab=reports', 0, 0.20);
    ensure_notification('admin', '有新的待审核商品', '“毕业答辩便携投影仪”和“想收宿舍午休折叠床垫”正在等待审核。', 'AUDIT', '/admin?tab=products', 0, 0.18);
    ensure_notification('高若宁', '订单已取消', '你的“宿舍折叠电脑桌”订单已取消，商品已恢复可售状态。', 'ORDER', '/orders', 0, 1.25);
    ensure_notification('王可心', '商品咨询有新回复', '你在“想收 27 寸显示器”中的沟通收到了新的卖家回复。', 'CHAT', '/messages', 0, 0.88);

    COMMIT;
END;
/

