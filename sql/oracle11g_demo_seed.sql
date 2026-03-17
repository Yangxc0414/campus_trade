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
                COMMENT_TEXT,
                REVIEW_TIME
            )
            VALUES (
                v_user_id,
                v_product_id,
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

BEGIN
    SELECT PASSWORD
      INTO v_default_password
      FROM USER_INFO
     WHERE USERNAME = 'student';

    ensure_user('seller_books',   'seller_books@campus.local',   '13600000001', 'USER', 30);
    ensure_user('seller_digital', 'seller_digital@campus.local', '13600000002', 'USER', 28);
    ensure_user('buyer_alice',    'buyer_alice@campus.local',    '13600000003', 'USER', 26);
    ensure_user('buyer_bob',      'buyer_bob@campus.local',      '13600000004', 'USER', 24);

    ensure_product('Python Crash Course Used', 'Clean pages with highlighted key sections for exam review.', 35.00, 'seller_books',   1, c_product_on_sale,  'Approved for listing.',            12);
    ensure_product('Desk Lamp for Dorm',       'Three light modes and stable base for late-night study.',    45.00, 'seller_books',   3, c_product_sold,     'Completed order.',                  11);
    ensure_product('Logitech Silent Mouse',    'Quiet clicks and reliable wireless connection.',              89.00, 'seller_digital', 2, c_product_sold,     'Completed order.',                  10);
    ensure_product('Dorm Warm Jacket',         'Size L and still in good condition for winter use.',         158.00, 'seller_digital', 4, c_product_sold,     'Paid order waiting confirmation.',   9);
    ensure_product('Xiaomi Power Bank 10000',  'Battery health is good and dual-port output works well.',    55.00, 'student',        2, c_product_sold,     'Order created and waiting payment.', 8);
    ensure_product('Foldable Storage Box',     'Useful for dorm moving and daily storage.',                   22.00, 'seller_books',   3, c_product_offline,  'Reported and taken offline.',        7);
    ensure_product('Camera Tripod Kit',        'Stable for club events and outdoor shooting.',                68.00, 'buyer_bob',      2, c_product_pending,  'Waiting admin review.',              6);
    ensure_product('Mini Rice Cooker',         'Compact and suitable for simple dorm cooking.',               96.00, 'seller_digital', 3, c_product_on_sale,  'Approved for listing.',              5);
    ensure_product('Data Structures Notes',    'Sorted chapter notes with clear summary tables.',             18.00, 'buyer_alice',    1, c_product_on_sale,  'Approved for listing.',              4);
    ensure_product('Stainless Kettle',         'Heats fast and works well in the shared pantry.',             32.00, 'seller_digital', 3, c_product_on_sale,  'Approved for listing.',              3);
    ensure_product('Old Lab Coat',             'Needs clearer photos and size details before sale.',          15.00, 'buyer_bob',      4, c_product_rejected, 'Rejected due to incomplete info.',   2);
    ensure_product('Bluetooth Speaker Mini',   'Small speaker with clear sound and decent battery life.',     48.00, 'student',        2, c_product_sold,     'Completed order.',                  1);

    ensure_product_log('Python Crash Course Used', 'seller_books',   'CREATE',          NULL,              c_product_pending,  'Created by seller and submitted.',      12.0);
    ensure_product_log('Python Crash Course Used', 'admin',          'AUDIT',           c_product_pending, c_product_on_sale,  'Approved for listing.',                  11.8);
    ensure_product_log('Python Crash Course Used', 'student',        'ORDER_CREATED',   c_product_on_sale, c_product_sold,     'Reserved by order creation.',            2.0);
    ensure_product_log('Python Crash Course Used', 'student',        'ORDER_CANCELLED', c_product_sold,    c_product_on_sale,  'Cancelled order and returned to sale.',  1.9);

    ensure_product_log('Desk Lamp for Dorm',      'seller_books',   'CREATE',        NULL,              c_product_pending,  'Created by seller and submitted.',      11.0);
    ensure_product_log('Desk Lamp for Dorm',      'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  'Approved for listing.',                  10.9);
    ensure_product_log('Desk Lamp for Dorm',      'student',        'ORDER_CREATED', c_product_on_sale, c_product_sold,     'Ordered by buyer.',                      6.1);

    ensure_product_log('Logitech Silent Mouse',   'seller_digital', 'CREATE',        NULL,              c_product_pending,  'Created by seller and submitted.',      10.0);
    ensure_product_log('Logitech Silent Mouse',   'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  'Approved for listing.',                   9.9);
    ensure_product_log('Logitech Silent Mouse',   'buyer_alice',    'ORDER_CREATED', c_product_on_sale, c_product_sold,     'Ordered by buyer.',                       5.1);

    ensure_product_log('Dorm Warm Jacket',        'seller_digital', 'CREATE',        NULL,              c_product_pending,  'Created by seller and submitted.',       9.0);
    ensure_product_log('Dorm Warm Jacket',        'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  'Approved for listing.',                   8.9);
    ensure_product_log('Dorm Warm Jacket',        'buyer_bob',      'ORDER_CREATED', c_product_on_sale, c_product_sold,     'Ordered by buyer.',                       4.1);

    ensure_product_log('Xiaomi Power Bank 10000', 'student',        'CREATE',        NULL,              c_product_pending,  'Created by seller and submitted.',       8.0);
    ensure_product_log('Xiaomi Power Bank 10000', 'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  'Approved for listing.',                   7.9);
    ensure_product_log('Xiaomi Power Bank 10000', 'admin',          'ORDER_CREATED', c_product_on_sale, c_product_sold,     'Ordered by buyer.',                       3.1);

    ensure_product_log('Foldable Storage Box',    'seller_books',   'CREATE',          NULL,              c_product_pending,  'Created by seller and submitted.',      7.0);
    ensure_product_log('Foldable Storage Box',    'admin',          'AUDIT',           c_product_pending, c_product_on_sale,  'Approved for listing.',                  6.9);
    ensure_product_log('Foldable Storage Box',    'admin',          'REPORT_APPROVED', c_product_on_sale, c_product_offline,  'Reported item was taken offline.',       1.1);

    ensure_product_log('Camera Tripod Kit',       'buyer_bob',      'CREATE',        NULL,              c_product_pending,  'Waiting admin review.',                  6.0);

    ensure_product_log('Mini Rice Cooker',        'seller_digital', 'CREATE',        NULL,              c_product_pending,  'Created by seller and submitted.',       5.0);
    ensure_product_log('Mini Rice Cooker',        'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  'Approved for listing.',                  4.9);

    ensure_product_log('Data Structures Notes',   'buyer_alice',    'CREATE',        NULL,              c_product_pending,  'Created by seller and submitted.',       4.0);
    ensure_product_log('Data Structures Notes',   'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  'Approved for listing.',                  3.9);

    ensure_product_log('Stainless Kettle',        'seller_digital', 'CREATE',        NULL,              c_product_pending,  'Created by seller and submitted.',       3.0);
    ensure_product_log('Stainless Kettle',        'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  'Approved for listing.',                  2.9);

    ensure_product_log('Old Lab Coat',            'buyer_bob',      'CREATE',        NULL,              c_product_pending,  'Created by seller and submitted.',       2.0);
    ensure_product_log('Old Lab Coat',            'admin',          'AUDIT',         c_product_pending, c_product_rejected, 'Rejected due to incomplete info.',       1.9);

    ensure_product_log('Bluetooth Speaker Mini',  'student',        'CREATE',        NULL,              c_product_pending,  'Created by seller and submitted.',       1.5);
    ensure_product_log('Bluetooth Speaker Mini',  'admin',          'AUDIT',         c_product_pending, c_product_on_sale,  'Approved for listing.',                  1.4);
    ensure_product_log('Bluetooth Speaker Mini',  'buyer_bob',      'ORDER_CREATED', c_product_on_sale, c_product_sold,     'Ordered by buyer.',                      0.9);

    ensure_notice(
        'Campus trade test accounts',
        'Use admin/123456 for the admin console. Use student/123456, seller_books/123456, buyer_alice/123456 and buyer_bob/123456 to test different user flows.',
        'NOTICE',
        'ACTIVE',
        1,
        'admin',
        0.7
    );

    ensure_notice(
        'Fresh demo data loaded',
        'Products, orders, reviews, reports and order logs were inserted into Oracle 11g. You can now test filters, product details, order state changes and admin statistics directly.',
        'NOTICE',
        'ACTIVE',
        0,
        'admin',
        0.4
    );

    ensure_order('student',     'Desk Lamp for Dorm',      1,  45.00, c_order_finished, 6.2);
    ensure_order('buyer_alice', 'Logitech Silent Mouse',   1,  89.00, c_order_finished, 5.2);
    ensure_order('buyer_bob',   'Dorm Warm Jacket',        1, 158.00, c_order_paid,     4.2);
    ensure_order('admin',       'Xiaomi Power Bank 10000', 1,  55.00, c_order_pending,  3.2);
    ensure_order('student',     'Python Crash Course Used',1,  35.00, c_order_cancelled,2.2);
    ensure_order('buyer_bob',   'Bluetooth Speaker Mini',  1,  48.00, c_order_finished, 1.2);

    ensure_order_log('student',     'Desk Lamp for Dorm',      'student',     'CREATE',   NULL,            c_order_pending,   'Order submitted.',              6.20);
    ensure_order_log('student',     'Desk Lamp for Dorm',      'student',     'PAY',      c_order_pending, c_order_paid,      'Payment completed.',            6.15);
    ensure_order_log('student',     'Desk Lamp for Dorm',      'student',     'COMPLETE', c_order_paid,    c_order_finished,  'Buyer confirmed completion.',   6.05);

    ensure_order_log('buyer_alice', 'Logitech Silent Mouse',   'buyer_alice', 'CREATE',   NULL,            c_order_pending,   'Order submitted.',              5.20);
    ensure_order_log('buyer_alice', 'Logitech Silent Mouse',   'buyer_alice', 'PAY',      c_order_pending, c_order_paid,      'Payment completed.',            5.15);
    ensure_order_log('buyer_alice', 'Logitech Silent Mouse',   'buyer_alice', 'COMPLETE', c_order_paid,    c_order_finished,  'Buyer confirmed completion.',   5.05);

    ensure_order_log('buyer_bob',   'Dorm Warm Jacket',        'buyer_bob',   'CREATE',   NULL,            c_order_pending,   'Order submitted.',              4.20);
    ensure_order_log('buyer_bob',   'Dorm Warm Jacket',        'buyer_bob',   'PAY',      c_order_pending, c_order_paid,      'Payment completed.',            4.10);

    ensure_order_log('admin',       'Xiaomi Power Bank 10000', 'admin',       'CREATE',   NULL,            c_order_pending,   'Order submitted and waiting payment.', 3.20);

    ensure_order_log('student',     'Python Crash Course Used','student',     'CREATE',   NULL,            c_order_pending,   'Order submitted.',              2.20);
    ensure_order_log('student',     'Python Crash Course Used','student',     'CANCEL',   c_order_pending, c_order_cancelled, 'Order cancelled by buyer.',     2.05);

    ensure_order_log('buyer_bob',   'Bluetooth Speaker Mini',  'buyer_bob',   'CREATE',   NULL,            c_order_pending,   'Order submitted.',              1.20);
    ensure_order_log('buyer_bob',   'Bluetooth Speaker Mini',  'buyer_bob',   'PAY',      c_order_pending, c_order_paid,      'Payment completed.',            1.10);
    ensure_order_log('buyer_bob',   'Bluetooth Speaker Mini',  'buyer_bob',   'COMPLETE', c_order_paid,    c_order_finished,  'Buyer confirmed completion.',   1.00);

    ensure_review('student',     'Desk Lamp for Dorm',     4, 'Lamp is stable and exactly as described.',    5.9);
    ensure_review('buyer_alice', 'Logitech Silent Mouse',  5, 'Mouse feels great and works quietly.',        4.9);
    ensure_review('buyer_bob',   'Bluetooth Speaker Mini', 5, 'Sound is clear and battery life is solid.',   0.8);

    ensure_report('buyer_bob', 'Python Crash Course Used', 'Item description may not fully match the actual condition. Please verify.', c_report_pending,  NULL,                                             0.6, NULL);
    ensure_report('student',   'Foldable Storage Box',    'Listing photos were inconsistent with the stated condition.',                 c_report_resolved, 'Issue confirmed and item taken offline for correction.', 1.3, 1.1);

    force_product_state('Python Crash Course Used',  c_product_on_sale,  'Cancelled order and product is listed again.');
    force_product_state('Desk Lamp for Dorm',        c_product_sold,     'Completed order.');
    force_product_state('Logitech Silent Mouse',     c_product_sold,     'Completed order.');
    force_product_state('Dorm Warm Jacket',          c_product_sold,     'Paid order waiting confirmation.');
    force_product_state('Xiaomi Power Bank 10000',   c_product_sold,     'Order created and waiting payment.');
    force_product_state('Foldable Storage Box',      c_product_offline,  'Reported and taken offline.');
    force_product_state('Camera Tripod Kit',         c_product_pending,  'Waiting admin review.');
    force_product_state('Mini Rice Cooker',          c_product_on_sale,  'Approved for listing.');
    force_product_state('Data Structures Notes',     c_product_on_sale,  'Approved for listing.');
    force_product_state('Stainless Kettle',          c_product_on_sale,  'Approved for listing.');
    force_product_state('Old Lab Coat',              c_product_rejected, 'Rejected due to incomplete info.');
    force_product_state('Bluetooth Speaker Mini',    c_product_sold,     'Completed order.');

    COMMIT;
END;
/
