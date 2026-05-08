PROMPT Seeding chat conversations for product consultation...

DECLARE
    FUNCTION get_user_id(p_username VARCHAR2) RETURN NUMBER IS
        v_user_id NUMBER;
    BEGIN
        SELECT USER_ID
          INTO v_user_id
          FROM USER_INFO
         WHERE USERNAME = p_username;

        RETURN v_user_id;
    END;

    FUNCTION get_product_id(p_product_name VARCHAR2) RETURN NUMBER IS
        v_product_id NUMBER;
    BEGIN
        SELECT PRODUCT_ID
          INTO v_product_id
          FROM PRODUCT
         WHERE PRODUCT_NAME = p_product_name;

        RETURN v_product_id;
    END;

    FUNCTION get_conversation_id(
        p_buyer_name   VARCHAR2,
        p_product_name VARCHAR2
    ) RETURN NUMBER IS
        v_conversation_id NUMBER;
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
        p_buyer_name   VARCHAR2,
        p_product_name VARCHAR2,
        p_days_ago     NUMBER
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
        p_buyer_name    VARCHAR2,
        p_product_name  VARCHAR2,
        p_sender_name   VARCHAR2,
        p_message_type  VARCHAR2,
        p_message_text  VARCHAR2,
        p_buyer_unread  NUMBER,
        p_seller_unread NUMBER,
        p_days_ago      NUMBER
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

            v_preview := '[PRODUCT] ' || p_product_name;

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
        p_buyer_name   VARCHAR2,
        p_product_name VARCHAR2,
        p_reader_name  VARCHAR2,
        p_days_ago     NUMBER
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
    ensure_chat_message('buyer_alice', '不锈钢烧水壶', 'buyer_alice', 'PRODUCT_CARD', NULL, 0, 1, 0.55);
    ensure_chat_message('buyer_alice', '不锈钢烧水壶', 'buyer_alice', 'TEXT',
        '你好，这个烧水壶现在还在吗？今晚方便当面看看吗？', 0, 2, 0.53);
    ensure_chat_message('buyer_alice', '不锈钢烧水壶', 'seller_digital', 'TEXT',
        '在的，功能正常，今晚七点后可以在宿舍楼下看。', 1, 0, 0.50);
    mark_chat_read('buyer_alice', '不锈钢烧水壶', 'seller_digital', 0.49);

    ensure_chat_message('student', '数据结构复习笔记', 'student', 'PRODUCT_CARD', NULL, 0, 1, 0.35);
    ensure_chat_message('student', '数据结构复习笔记', 'student', 'TEXT',
        '这套笔记可以帮我留到明天下午吗？', 0, 2, 0.33);

    ensure_chat_message('buyer_bob', '宿舍三档护眼台灯', 'buyer_bob', 'PRODUCT_CARD', NULL, 0, 1, 0.24);
    ensure_chat_message('buyer_bob', '宿舍三档护眼台灯', 'buyer_bob', 'TEXT',
        '这盏台灯会不会闪烁？三档亮度现在都正常吗？', 0, 2, 0.22);
    ensure_chat_message('buyer_bob', '宿舍三档护眼台灯', 'seller_books', 'TEXT',
        '灯光很稳定，三档亮度目前都可以正常使用。', 1, 0, 0.20);

    COMMIT;
END;
/

PROMPT Chat seed finished.
