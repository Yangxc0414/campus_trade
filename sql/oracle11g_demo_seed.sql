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
        END IF;
    END;

    PROCEDURE ensure_product(
        p_name          VARCHAR2,
        p_description   VARCHAR2,
        p_price         NUMBER,
        p_seller_name   VARCHAR2,
        p_category_id   NUMBER,
        p_status        VARCHAR2,
        p_audit_comment VARCHAR2,
        p_days_ago      NUMBER
    ) IS
        v_exists NUMBER;
        v_seller_id NUMBER;
    BEGIN
        SELECT COUNT(*)
          INTO v_exists
          FROM PRODUCT
         WHERE PRODUCT_NAME = p_name;

        IF v_exists = 0 THEN
            v_seller_id := get_user_id(p_seller_name);
            INSERT INTO PRODUCT (
                PRODUCT_NAME,
                DESCRIPTION,
                PRICE,
                SELLER_ID,
                CATEGORY_ID,
                STATUS,
                CREATE_TIME,
                AUDIT_COMMENT
            )
            VALUES (
                p_name,
                p_description,
                p_price,
                v_seller_id,
                p_category_id,
                p_status,
                SYSDATE - p_days_ago,
                p_audit_comment
            );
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
        SELECT COUNT(*)
          INTO v_exists
          FROM SYSTEM_NOTICE
         WHERE TITLE = p_title;

        IF v_exists = 0 THEN
            v_creator_id := get_user_id(p_creator_name);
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
        END IF;
    END;

    PROCEDURE ensure_order(
        p_buyer_name    VARCHAR2,
        p_product_name  VARCHAR2,
        p_quantity      NUMBER,
        p_price         NUMBER,
        p_status        VARCHAR2,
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
            INSERT INTO ORDERS (BUYER_ID, ORDER_TIME, TOTAL_PRICE, ORDER_STATUS)
            VALUES (
                v_buyer_id,
                SYSDATE - p_days_ago,
                ROUND(p_price * p_quantity, 2),
                p_status
            )
            RETURNING ORDER_ID INTO v_order_id;
        ELSE
            UPDATE ORDERS
               SET ORDER_TIME = SYSDATE - p_days_ago,
                   TOTAL_PRICE = ROUND(p_price * p_quantity, 2),
                   ORDER_STATUS = p_status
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
        p_username      VARCHAR2,
        p_product_name  VARCHAR2,
        p_rating        NUMBER,
        p_comment_text  VARCHAR2,
        p_days_ago      NUMBER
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
                p_rating,
                p_rating,
                p_rating,
                p_comment_text,
                SYSDATE - p_days_ago
            );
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

    PROCEDURE force_product_state(
        p_product_name   VARCHAR2,
        p_status         VARCHAR2,
        p_audit_comment  VARCHAR2
    ) IS
    BEGIN
        UPDATE PRODUCT
           SET STATUS = p_status,
               AUDIT_COMMENT = p_audit_comment
         WHERE PRODUCT_NAME = p_product_name;
    END;

    FUNCTION get_conversation_id(p_buyer_username VARCHAR2, p_product_name VARCHAR2) RETURN NUMBER IS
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
                'Conversation created for product consultation.',
                0,
                0
            );
        END IF;
    END;

    PROCEDURE ensure_chat_message(
        p_buyer_name      VARCHAR2,
        p_product_name    VARCHAR2,
        p_sender_name     VARCHAR2,
        p_message_type    VARCHAR2,
        p_message_text    VARCHAR2,
        p_buyer_unread    NUMBER,
        p_seller_unread   NUMBER,
        p_days_ago        NUMBER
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
        v_conversation_id := get_conversation_id(p_buyer_name, p_product_name);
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
                    CREATE_TIME
                )
                VALUES (
                    v_conversation_id,
                    v_sender_id,
                    p_message_type,
                    v_product_id,
                    p_product_name,
                    v_price,
                    v_status,
                    v_category_name,
                    0,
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
                    CREATE_TIME
                )
                VALUES (
                    v_conversation_id,
                    v_sender_id,
                    p_message_type,
                    p_message_text,
                    0,
                    v_message_time
                );
            END IF;
        END IF;

        UPDATE CHAT_CONVERSATION
           SET LAST_MESSAGE_TIME = v_message_time,
               LAST_MESSAGE_TYPE = p_message_type,
               LAST_MESSAGE_PREVIEW = v_preview,
               LAST_SENDER_ID = v_sender_id,
               BUYER_UNREAD_COUNT = p_buyer_unread,
               SELLER_UNREAD_COUNT = p_seller_unread
         WHERE CONVERSATION_ID = v_conversation_id;
    END;

    PROCEDURE mark_chat_read(
        p_buyer_name    VARCHAR2,
        p_product_name  VARCHAR2,
        p_reader_name   VARCHAR2,
        p_days_ago      NUMBER
    ) IS
        v_conversation_id NUMBER;
        v_reader_id NUMBER;
        v_buyer_id NUMBER;
    BEGIN
        v_conversation_id := get_conversation_id(p_buyer_name, p_product_name);
        v_reader_id := get_user_id(p_reader_name);
        v_buyer_id := get_user_id(p_buyer_name);

        UPDATE CHAT_MESSAGE
           SET READ_BY_COUNTERPARTY = 1,
               READ_TIME = SYSDATE - p_days_ago
         WHERE CONVERSATION_ID = v_conversation_id
           AND SENDER_ID <> v_reader_id
           AND NVL(READ_BY_COUNTERPARTY, 0) = 0;

        IF v_reader_id = v_buyer_id THEN
            UPDATE CHAT_CONVERSATION
               SET BUYER_UNREAD_COUNT = 0
             WHERE CONVERSATION_ID = v_conversation_id;
        ELSE
            UPDATE CHAT_CONVERSATION
               SET SELLER_UNREAD_COUNT = 0
             WHERE CONVERSATION_ID = v_conversation_id;
        END IF;
    END;

BEGIN
    SELECT PASSWORD
      INTO v_default_password
      FROM USER_INFO
     WHERE USERNAME = 'student';

    ensure_user('seller_books',   'seller_books@campus.local',   '13600000001', 'USER', 30);
    ensure_user('seller_digital', 'seller_digital@campus.local', '13600000002', 'USER', 28);
    ensure_user('buyer_alice',    'buyer_alice@campus.local',    '13600000003', 'USER', 26);
    ensure_user('buyer_bob',      'buyer_bob@campus.local',      '13600000004', 'USER', 24);

    ensure_product('二手 Python 入门教材', '书页整体整洁，重点章节有少量划线，适合期末复习和入门自学。',         35.00, 'seller_books',   1, c_product_on_sale,  '审核通过，已上架。',               12);
    ensure_product('宿舍三档护眼台灯',       '三档亮度可调，底座稳固，适合晚自习和宿舍床头使用。',                 45.00, 'seller_books',   3, c_product_sold,     '订单已完成。',                     11);
    ensure_product('罗技静音无线鼠标',       '按键声音轻，连接稳定，日常上课和图书馆使用都很方便。',               89.00, 'seller_digital', 2, c_product_sold,     '订单已完成。',                     10);
    ensure_product('加厚保暖棉服外套',       'L 码，冬天穿着保暖性不错，整体成色正常，没有明显破损。',             158.00, 'seller_digital', 4, c_product_sold,     '订单已支付，等待买家确认。',        9);
    ensure_product('小米 10000mAh 充电宝',   '电池健康度正常，双口输出可用，日常给手机和平板补电没有问题。',       55.00, 'student',        2, c_product_sold,     '订单已创建，等待买家付款。',        8);
    ensure_product('可折叠宿舍收纳箱',       '适合搬宿舍和日常收纳衣物杂物，不用时可以折叠收起。',                 22.00, 'seller_books',   3, c_product_offline,  '举报核实通过，商品已下架。',        7);
    ensure_product('相机三脚架套装',         '支撑稳定，适合社团活动拍摄和日常户外取景，目前等待管理员审核。',       68.00, 'buyer_bob',      2, c_product_pending,  '等待管理员审核。',                 6);
    ensure_product('迷你宿舍电饭煲',         '体积小巧，适合宿舍简单做饭，煮粥和热饭都比较方便。',                 96.00, 'seller_digital', 3, c_product_on_sale,  '审核通过，已上架。',               5);
    ensure_product('数据结构复习笔记',       '按章节整理了重点和常考题，适合平时复习和考前快速回顾。',             18.00, 'buyer_alice',    1, c_product_on_sale,  '审核通过，已上架。',               4);
    ensure_product('不锈钢烧水壶',           '加热速度快，放在公共茶水间或宿舍使用都比较顺手。',                   32.00, 'seller_digital', 3, c_product_on_sale,  '审核通过，已上架。',               3);
    ensure_product('旧实验服',               '尺码和细节照片说明还不够完整，补充后更适合再次提交审核。',             15.00, 'buyer_bob',      4, c_product_rejected, '信息不完整，审核未通过。',          2);
    ensure_product('迷你蓝牙音箱',           '体积小巧，声音清晰，日常听歌和宿舍使用的续航表现都不错。',             48.00, 'student',        2, c_product_sold,     '订单已完成。',                     1);

    ensure_product_log('二手 Python 入门教材', 'seller_books',   'CREATE',          NULL,              c_product_pending,  '卖家已提交商品，等待审核。',             12.0);
    ensure_product_log('二手 Python 入门教材', 'admin',          'AUDIT',           c_product_pending, c_product_on_sale,  '审核通过，已上架。',                    11.8);
    ensure_product_log('二手 Python 入门教材', 'student',        'ORDER_CREATED',   c_product_on_sale, c_product_on_sale,  '订单创建后已锁定库存。',                2.0);
    ensure_product_log('二手 Python 入门教材', 'student',        'ORDER_CANCELLED', c_product_on_sale, c_product_on_sale,  '订单取消，已释放锁定库存。',            1.9);

    ensure_product_log('宿舍三档护眼台灯',      'seller_books',   'CREATE',        NULL,              c_product_pending,  '卖家已提交商品，等待审核。',             11.0);
    ensure_product_log('宿舍三档护眼台灯',      'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  '审核通过，已上架。',                    10.9);
    ensure_product_log('宿舍三档护眼台灯',      'student',        'ORDER_CREATED', c_product_on_sale, c_product_on_sale,  '订单创建后已锁定库存。',                6.1);
    ensure_product_log('宿舍三档护眼台灯',      'student',        'ORDER_COMPLETED', c_product_on_sale, c_product_sold,   '交易完成，单件商品已售出。',            6.0);

    ensure_product_log('罗技静音无线鼠标',      'seller_digital', 'CREATE',        NULL,              c_product_pending,  '卖家已提交商品，等待审核。',             10.0);
    ensure_product_log('罗技静音无线鼠标',      'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  '审核通过，已上架。',                     9.9);
    ensure_product_log('罗技静音无线鼠标',      'buyer_alice',    'ORDER_CREATED', c_product_on_sale, c_product_on_sale,  '订单创建后已锁定库存。',                5.1);
    ensure_product_log('罗技静音无线鼠标',      'buyer_alice',    'ORDER_COMPLETED', c_product_on_sale, c_product_sold,   '交易完成，单件商品已售出。',            5.0);

    ensure_product_log('加厚保暖棉服外套',      'seller_digital', 'CREATE',        NULL,              c_product_pending,  '卖家已提交商品，等待审核。',              9.0);
    ensure_product_log('加厚保暖棉服外套',      'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  '审核通过，已上架。',                     8.9);
    ensure_product_log('加厚保暖棉服外套',      'buyer_bob',      'ORDER_CREATED', c_product_on_sale, c_product_on_sale,  '订单创建后已锁定库存。',                4.1);

    ensure_product_log('小米 10000mAh 充电宝',   'student',        'CREATE',        NULL,              c_product_pending,  '卖家已提交商品，等待审核。',              8.0);
    ensure_product_log('小米 10000mAh 充电宝',   'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  '审核通过，已上架。',                     7.9);
    ensure_product_log('小米 10000mAh 充电宝',   'admin',          'ORDER_CREATED', c_product_on_sale, c_product_on_sale,  '订单创建后已锁定库存。',                3.1);

    ensure_product_log('可折叠宿舍收纳箱',      'seller_books',   'CREATE',          NULL,              c_product_pending,  '卖家已提交商品，等待审核。',             7.0);
    ensure_product_log('可折叠宿舍收纳箱',      'admin',          'AUDIT',           c_product_pending, c_product_on_sale,  '审核通过，已上架。',                    6.9);
    ensure_product_log('可折叠宿舍收纳箱',      'admin',          'REPORT_APPROVED', c_product_on_sale, c_product_offline,  '举报通过，商品已下架处理。',            1.1);

    ensure_product_log('相机三脚架套装',        'buyer_bob',      'CREATE',        NULL,              c_product_pending,  '等待管理员审核。',                      6.0);

    ensure_product_log('迷你宿舍电饭煲',        'seller_digital', 'CREATE',        NULL,              c_product_pending,  '卖家已提交商品，等待审核。',              5.0);
    ensure_product_log('迷你宿舍电饭煲',        'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  '审核通过，已上架。',                    4.9);

    ensure_product_log('数据结构复习笔记',      'buyer_alice',    'CREATE',        NULL,              c_product_pending,  '卖家已提交商品，等待审核。',              4.0);
    ensure_product_log('数据结构复习笔记',      'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  '审核通过，已上架。',                    3.9);

    ensure_product_log('不锈钢烧水壶',          'seller_digital', 'CREATE',        NULL,              c_product_pending,  '卖家已提交商品，等待审核。',              3.0);
    ensure_product_log('不锈钢烧水壶',          'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  '审核通过，已上架。',                    2.9);

    ensure_product_log('旧实验服',              'buyer_bob',      'CREATE',        NULL,              c_product_pending,  '卖家已提交商品，等待审核。',              2.0);
    ensure_product_log('旧实验服',              'admin',          'AUDIT',         c_product_pending, c_product_rejected, '信息不完整，审核未通过。',              1.9);

    ensure_product_log('迷你蓝牙音箱',          'student',        'CREATE',        NULL,              c_product_pending,  '卖家已提交商品，等待审核。',              1.5);
    ensure_product_log('迷你蓝牙音箱',          'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  '审核通过，已上架。',                    1.4);
    ensure_product_log('迷你蓝牙音箱',          'buyer_bob',      'ORDER_CREATED', c_product_on_sale, c_product_on_sale,  '订单创建后已锁定库存。',                0.9);
    ensure_product_log('迷你蓝牙音箱',          'buyer_bob',      'ORDER_COMPLETED', c_product_on_sale, c_product_sold,   '交易完成，单件商品已售出。',            0.8);

    ensure_notice(
        '校园集市测试账号',
        '管理员端可使用 admin/123456 登录；普通流程可使用 student/123456、seller_books/123456、buyer_alice/123456 和 buyer_bob/123456 进行体验。',
        'NOTICE',
        'ACTIVE',
        1,
        'admin',
        0.7
    );

    ensure_notice(
        '演示数据已加载',
        '商品、订单、评价、举报和订单日志演示数据已写入 Oracle 11g，现在可以直接体验筛选、商品详情、订单状态流转和管理员统计功能。',
        'NOTICE',
        'ACTIVE',
        0,
        'admin',
        0.4
    );

    ensure_order('student',     '宿舍三档护眼台灯',      1,  45.00, c_order_finished, 6.2);
    ensure_order('buyer_alice', '罗技静音无线鼠标',      1,  89.00, c_order_finished, 5.2);
    ensure_order('buyer_bob',   '加厚保暖棉服外套',      1, 158.00, c_order_paid,     4.2);
    ensure_order('admin',       '小米 10000mAh 充电宝', 1,  55.00, c_order_pending,  3.2);
    ensure_order('student',     '二手 Python 入门教材',  1,  35.00, c_order_cancelled,2.2);
    ensure_order('buyer_bob',   '迷你蓝牙音箱',          1,  48.00, c_order_finished, 1.2);

    ensure_order_log('student',     '宿舍三档护眼台灯',      'student',     'CREATE',   NULL,            c_order_pending,   '订单已提交。',                   6.20);
    ensure_order_log('student',     '宿舍三档护眼台灯',      'student',     'PAY',      c_order_pending, c_order_paid,      '买家已付款。',                   6.15);
    ensure_order_log('student',     '宿舍三档护眼台灯',      'student',     'COMPLETE', c_order_paid,    c_order_finished,  '买家已确认收货。',               6.05);

    ensure_order_log('buyer_alice', '罗技静音无线鼠标',      'buyer_alice', 'CREATE',   NULL,            c_order_pending,   '订单已提交。',                   5.20);
    ensure_order_log('buyer_alice', '罗技静音无线鼠标',      'buyer_alice', 'PAY',      c_order_pending, c_order_paid,      '买家已付款。',                   5.15);
    ensure_order_log('buyer_alice', '罗技静音无线鼠标',      'buyer_alice', 'COMPLETE', c_order_paid,    c_order_finished,  '买家已确认收货。',               5.05);

    ensure_order_log('buyer_bob',   '加厚保暖棉服外套',      'buyer_bob',   'CREATE',   NULL,            c_order_pending,   '订单已提交。',                   4.20);
    ensure_order_log('buyer_bob',   '加厚保暖棉服外套',      'buyer_bob',   'PAY',      c_order_pending, c_order_paid,      '买家已付款。',                   4.10);

    ensure_order_log('admin',       '小米 10000mAh 充电宝', 'admin',       'CREATE',   NULL,            c_order_pending,   '订单已提交，等待付款。',         3.20);

    ensure_order_log('student',     '二手 Python 入门教材',  'student',     'CREATE',   NULL,            c_order_pending,   '订单已提交。',                   2.20);
    ensure_order_log('student',     '二手 Python 入门教材',  'student',     'CANCEL',   c_order_pending, c_order_cancelled, '买家已取消订单。',               2.05);

    ensure_order_log('buyer_bob',   '迷你蓝牙音箱',          'buyer_bob',   'CREATE',   NULL,            c_order_pending,   '订单已提交。',                   1.20);
    ensure_order_log('buyer_bob',   '迷你蓝牙音箱',          'buyer_bob',   'PAY',      c_order_pending, c_order_paid,      '买家已付款。',                   1.10);
    ensure_order_log('buyer_bob',   '迷你蓝牙音箱',          'buyer_bob',   'COMPLETE', c_order_paid,    c_order_finished,  '买家已确认收货。',               1.00);

    ensure_review('student',     '宿舍三档护眼台灯',     4, '台灯亮度稳定，和描述基本一致。',                 5.9);
    ensure_review('buyer_alice', '罗技静音无线鼠标',    5, '鼠标手感不错，点击基本没有噪音。',               4.9);
    ensure_review('buyer_bob',   '迷你蓝牙音箱',        5, '音质清晰，续航表现也比较稳定。',                 0.8);

    ensure_report('buyer_bob', '二手 Python 入门教材', '商品描述和实际成色可能不完全一致，建议进一步核实。', c_report_pending,  NULL,                                   0.6, NULL);
    ensure_report('student',   '可折叠宿舍收纳箱',   '商品图片与描述中的成色说明存在不一致。',             c_report_resolved, '问题属实，商品已下架并通知卖家整改。', 1.3, 1.1);

    ensure_chat_message('buyer_alice', '不锈钢烧水壶', 'buyer_alice', 'PRODUCT_CARD', NULL, 0, 1, 0.55);
    ensure_chat_message('buyer_alice', '不锈钢烧水壶', 'buyer_alice', 'TEXT', '你好，这个烧水壶现在还在吗？', 0, 2, 0.53);
    ensure_chat_message('buyer_alice', '不锈钢烧水壶', 'seller_digital', 'TEXT', '在的，功能正常，今晚可以在宿舍楼下当面看。', 1, 0, 0.50);
    mark_chat_read('buyer_alice', '不锈钢烧水壶', 'seller_digital', 0.49);

    ensure_chat_message('student', '二手 Python 入门教材', 'student', 'PRODUCT_CARD', NULL, 0, 1, 0.35);
    ensure_chat_message('student', '二手 Python 入门教材', 'student', 'TEXT', '你好，这本教材还在吗？价格还能再便宜一点吗？', 0, 2, 0.33);

    force_product_state('二手 Python 入门教材',   c_product_on_sale,  '订单已取消，商品重新恢复上架。');
    force_product_state('宿舍三档护眼台灯',       c_product_sold,     '订单已完成。');
    force_product_state('罗技静音无线鼠标',       c_product_sold,     '订单已完成。');
    force_product_state('加厚保暖棉服外套',       c_product_on_sale,  '库存已锁定，等待订单完成。');
    force_product_state('小米 10000mAh 充电宝',  c_product_on_sale,  '库存已锁定，等待买家付款。');
    force_product_state('可折叠宿舍收纳箱',       c_product_offline,  '举报核实通过，商品已下架。');
    force_product_state('相机三脚架套装',         c_product_pending,  '等待管理员审核。');
    force_product_state('迷你宿舍电饭煲',         c_product_on_sale,  '审核通过，已上架。');
    force_product_state('数据结构复习笔记',       c_product_on_sale,  '审核通过，已上架。');
    force_product_state('不锈钢烧水壶',           c_product_on_sale,  '审核通过，已上架。');
    force_product_state('旧实验服',               c_product_rejected, '信息不完整，审核未通过。');
    force_product_state('迷你蓝牙音箱',           c_product_sold,     '订单已完成。');

    UPDATE PRODUCT
       SET TOTAL_QUANTITY = 1,
           SOLD_QUANTITY = 0,
           RESERVED_QUANTITY = 0;

    UPDATE PRODUCT
       SET SOLD_QUANTITY = 1
     WHERE PRODUCT_NAME IN (
        '宿舍三档护眼台灯',
        '罗技静音无线鼠标',
        '迷你蓝牙音箱'
     );

    UPDATE PRODUCT
       SET RESERVED_QUANTITY = 1
     WHERE PRODUCT_NAME IN (
        '加厚保暖棉服外套',
        '小米 10000mAh 充电宝'
     );

    COMMIT;
END;
/
