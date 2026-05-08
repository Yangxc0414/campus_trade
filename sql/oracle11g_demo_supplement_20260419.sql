PROMPT Applying supplemental demo data for defense presentation...
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
SET SERVEROUTPUT ON

DECLARE
    c_admin_name        CONSTANT VARCHAR2(30) := 'admin';
    c_prod_pending      CONSTANT VARCHAR2(20) := UNISTR('\5F85\5BA1\6838');
    c_prod_sale         CONSTANT VARCHAR2(20) := UNISTR('\5728\552E');
    c_order_wait_pay    CONSTANT VARCHAR2(20) := UNISTR('\5F85\652F\4ED8');
    c_order_paid        CONSTANT VARCHAR2(20) := UNISTR('\5DF2\652F\4ED8');
    c_order_cancel      CONSTANT VARCHAR2(20) := UNISTR('\5DF2\53D6\6D88');
    c_cat_ticket        CONSTANT VARCHAR2(50) := UNISTR('\7968\5238\670D\52A1');
    c_cat_bag           CONSTANT VARCHAR2(50) := UNISTR('\670D\9970\7BB1\5305');
    c_user_huang        CONSTANT VARCHAR2(30) := UNISTR('\9EC4\540C\5B66');
    c_user_feng         CONSTANT VARCHAR2(30) := UNISTR('\51AF\540C\5B66');
    c_user_zhou         CONSTANT VARCHAR2(30) := UNISTR('\5468\540C\5B66');
    c_user_xie          CONSTANT VARCHAR2(30) := UNISTR('\8C22\540C\5B66');
    c_prod_ticket       CONSTANT VARCHAR2(100) := UNISTR('\6821\56ED\8BDD\5267\7968\8F6C\8BA9 1 \5F20');
    c_prod_grad_robe    CONSTANT VARCHAR2(100) := UNISTR('\6C42\8D2D\FF1A\6BD5\4E1A\5178\793C\5B66\58EB\670D\4E00\5957');
    c_prod_suitcase     CONSTANT VARCHAR2(100) := UNISTR('24 \5BF8\4E07\5411\8F6E\884C\674E\7BB1');
    c_notice_title      CONSTANT VARCHAR2(100) := UNISTR('\5386\53F2\6D3B\52A8\516C\544A\FF08\5DF2\505C\7528\FF09');
    c_ticket_desc       CONSTANT VARCHAR2(500) := UNISTR('\793E\56E2\670B\53CB\4E34\65F6\6709\4E8B\53BB\4E0D\4E86\4E86\FF0C\8FD9\5468\4E94\665A\4E0A\7684\6821\56ED\539F\521B\8BDD\5267\7968 1 \5F20\8F6C\8BA9\3002\652F\6301\6F14\51FA\524D\73B0\573A\6838\9A8C\5EA7\4F4D\4E0E\8F6C\8D60\8BB0\5F55\FF0C\4E5F\53EF\4EE5\5728\5357\95E8\5F53\9762\5B8C\6210\7968\7801\4EA4\63A5\3002');
    c_grad_robe_desc    CONSTANT VARCHAR2(500) := UNISTR('\60F3\6536\4E00\5957\6BD5\4E1A\5178\793C\53EF\7A7F\7684\5B66\58EB\670D\FF0C\8EAB\9AD8 172 \5DE6\53F3\53EF\7A7F\5373\53EF\FF0C\9884\7B97 40 \5230 70 \5143\FF0C\4F18\5148\6821\5185\9762\4EA4\FF0C\5178\793C\524D\4E00\5468\90FD\80FD\8054\7CFB\3002');
    c_ticket_audit      CONSTANT VARCHAR2(200) := UNISTR('\7968\5238\4F7F\7528\65F6\95F4\3001\8F6C\8D60\65B9\5F0F\548C\73B0\573A\6838\9A8C\8BF4\660E\5B8C\6574\FF0C\9002\5408\7528\4E8E\7968\5238\7C7B\5546\54C1\6F14\793A\3002');
    c_grad_robe_audit   CONSTANT VARCHAR2(200) := UNISTR('\6C42\8D2D\9884\7B97\3001\5C3A\7801\9700\6C42\548C\4EA4\6613\65B9\5F0F\8BF4\660E\6E05\6670\FF0C\53EF\4EE5\76F4\63A5\5C55\793A\3002');
    c_notice_content    CONSTANT VARCHAR2(500) := UNISTR('\7528\4E8E\6F14\793A\7BA1\7406\5458\5BF9\516C\544A\72B6\6001\7684\542F\505C\7BA1\7406\FF0C\5F53\524D\4E0D\4F1A\5728\524D\53F0\516C\544A\533A\5C55\793A\3002');
    c_paid_remark       CONSTANT VARCHAR2(200) := UNISTR('\6F14\51FA\524D\5728\5357\95E8\5B8C\6210\7968\7801\8F6C\8D60\FF0C\4E70\5BB6\5DF2\4ED8\6B3E\7B49\5F85\5356\5BB6\5904\7406\3002');
    c_paid_note         CONSTANT VARCHAR2(500) := UNISTR('\6F14\793A\8865\5145\FF1A\4E70\5BB6\5DF2\4ED8\6B3E\FF0C\7B49\5F85\5356\5BB6\5B8C\6210\7968\7801\8F6C\8D60\3002');
    c_cancel_remark     CONSTANT VARCHAR2(200) := UNISTR('\539F\8BA1\5212\5468\672B\56DE\5BB6\53D6\7BB1\5B50\FF0C\4E34\65F6\6539\4E86\884C\7A0B\FF0C\5148\53D6\6D88\8BA2\5355\3002');
    c_cancel_note       CONSTANT VARCHAR2(500) := UNISTR('\6F14\793A\8865\5145\FF1A\4E70\5BB6\4E3B\52A8\53D6\6D88\8BA2\5355\FF0C\5E93\5B58\4FDD\6301\53EF\552E\3002');
    c_prod_submit_note  CONSTANT VARCHAR2(500) := UNISTR('\6F14\793A\8865\5145\FF1A\5546\54C1\5DF2\5F55\5165\6570\636E\5E93\5E76\7B49\5F85\5BA1\6838\3002');
    c_order_create_note CONSTANT VARCHAR2(500) := UNISTR('\6F14\793A\8865\5145\FF1A\8BA2\5355\5DF2\521B\5EFA\3002');
    c_chat_seller_text  CONSTANT VARCHAR2(1000) := UNISTR('\53EF\4EE5\5148\4ED8\6B3E\FF0C\6211\4F1A\5728\5F00\573A\524D\5341\5206\949F\628A\8F6C\8D60\622A\56FE\548C\7968\7801\4E00\8D77\53D1\7ED9\4F60\3002');
    c_chat_buyer_text   CONSTANT VARCHAR2(1000) := UNISTR('\8FD9\5F20\8BDD\5267\7968\662F\5468\4E94\665A\4E0A\7684 A \533A\5EA7\4F4D\5417\FF1F\5982\679C\6211\5148\4ED8\6B3E\FF0C\80FD\5728\5F00\573A\524D\8F6C\7ED9\6211\5417\FF1F');
    c_support_text      CONSTANT VARCHAR2(1000) := UNISTR('\6211\8FD9\8FB9\7684\8BDD\5267\7968\5DF2\7ECF\6709\4E70\5BB6\4ED8\6B3E\4E86\FF0C\60F3\786E\8BA4\7968\5238\7C7B\8BA2\5355\9700\8981\4FDD\7559\54EA\4E9B\622A\56FE\FF0C\540E\7EED\7B54\8FA9\6F14\793A\65F6\4E5F\60F3\987A\4FBF\5C55\793A\4E00\4E0B\3002');
    c_ntf_paid_title    CONSTANT VARCHAR2(100) := UNISTR('\8BDD\5267\7968\8BA2\5355\5DF2\4ED8\6B3E\FF0C\7B49\5F85\5356\5BB6\8F6C\8D60');
    c_ntf_paid_content  CONSTANT VARCHAR2(500) := UNISTR('\4F60\8D2D\4E70\7684\6821\56ED\8BDD\5267\7968\5DF2\8BB0\5F55\4E3A\5DF2\652F\4ED8\FF0C\5356\5BB6\5C06\5728\6F14\51FA\524D\5B8C\6210\7968\7801\8F6C\8D60\FF0C\53EF\5728\8BA2\5355\4E2D\5FC3\67E5\770B\8FDB\5EA6\3002');
    c_ntf_seller_title  CONSTANT VARCHAR2(100) := UNISTR('\6709\4E00\7B14\7968\5238\8BA2\5355\5F85\7EE7\7EED\5C65\7EA6');
    c_ntf_seller_text   CONSTANT VARCHAR2(500) := UNISTR('\9EC4\540C\5B66\5DF2\652F\4ED8\6821\56ED\8BDD\5267\7968\8BA2\5355\FF0C\5EFA\8BAE\5C3D\5FEB\5728\6F14\51FA\524D\5B8C\6210\7968\7801\8F6C\8D60\5E76\4FDD\7559\622A\56FE\3002');
    c_ntf_cancel_title  CONSTANT VARCHAR2(100) := UNISTR('\884C\674E\7BB1\8BA2\5355\5DF2\53D6\6D88');
    c_ntf_cancel_text   CONSTANT VARCHAR2(500) := UNISTR('\4F60\53D1\8D77\7684 24 \5BF8\4E07\5411\8F6E\884C\674E\7BB1\8BA2\5355\5DF2\53D6\6D88\FF0C\5982\9700\7EE7\7EED\8D2D\4E70\53EF\91CD\65B0\4E0E\5356\5BB6\6C9F\901A\3002');
    c_ntf_admin_title   CONSTANT VARCHAR2(100) := UNISTR('\65B0\589E\7968\5238\5C65\7EA6\54A8\8BE2\5F85\5904\7406');
    c_ntf_admin_text    CONSTANT VARCHAR2(500) := UNISTR('\51AF\540C\5B66\53D1\8D77\4E86\5173\4E8E\5DF2\652F\4ED8\7968\5238\8BA2\5355\7684\54A8\8BE2\FF0C\5EFA\8BAE\5728\5BA2\670D\4F1A\8BDD\4E2D\7EE7\7EED\8DDF\8FDB\3002');
    v_paid_order_id     NUMBER;
    v_cancel_order_id   NUMBER;
    v_support_conv_id   NUMBER;

    FUNCTION user_id_of(p_username VARCHAR2) RETURN NUMBER IS
        v_id NUMBER;
    BEGIN
        SELECT user_id
          INTO v_id
          FROM user_info
         WHERE username = p_username;

        RETURN v_id;
    END;

    FUNCTION cat_id_of(p_category_name VARCHAR2) RETURN NUMBER IS
        v_id NUMBER;
    BEGIN
        SELECT category_id
          INTO v_id
          FROM category
         WHERE category_name = p_category_name;

        RETURN v_id;
    END;

    FUNCTION prod_id_of(p_product_name VARCHAR2) RETURN NUMBER IS
        v_id NUMBER;
    BEGIN
        SELECT product_id
          INTO v_id
          FROM product
         WHERE product_name = p_product_name;

        RETURN v_id;
    END;

    FUNCTION prod_id_opt(p_product_name VARCHAR2) RETURN NUMBER IS
        v_id NUMBER;
    BEGIN
        SELECT MAX(product_id)
          INTO v_id
          FROM product
         WHERE product_name = p_product_name;

        RETURN v_id;
    END;

    FUNCTION notice_id_opt(p_title VARCHAR2) RETURN NUMBER IS
        v_id NUMBER;
    BEGIN
        SELECT MAX(notice_id)
          INTO v_id
          FROM system_notice
         WHERE title = p_title;

        RETURN v_id;
    END;

    FUNCTION order_id_opt(
        p_buyer_name   VARCHAR2,
        p_product_name VARCHAR2,
        p_order_remark VARCHAR2
    ) RETURN NUMBER IS
        v_id NUMBER;
    BEGIN
        SELECT MAX(o.order_id)
          INTO v_id
          FROM orders o
          JOIN user_info u
            ON u.user_id = o.buyer_id
          JOIN order_item oi
            ON oi.order_id = o.order_id
          JOIN product p
            ON p.product_id = oi.product_id
         WHERE u.username = p_buyer_name
           AND p.product_name = p_product_name
           AND o.order_remark = p_order_remark;

        RETURN v_id;
    END;

    FUNCTION chat_conv_opt(
        p_buyer_name   VARCHAR2,
        p_product_name VARCHAR2
    ) RETURN NUMBER IS
        v_id NUMBER;
    BEGIN
        SELECT MAX(cc.conversation_id)
          INTO v_id
          FROM chat_conversation cc
          JOIN user_info buyer
            ON buyer.user_id = cc.buyer_id
          JOIN product p
            ON p.product_id = cc.product_id
         WHERE buyer.username = p_buyer_name
           AND p.product_name = p_product_name;

        RETURN v_id;
    END;

    FUNCTION sup_conv_opt(p_username VARCHAR2) RETURN NUMBER IS
        v_id NUMBER;
    BEGIN
        SELECT MAX(sc.conversation_id)
          INTO v_id
          FROM support_conversation sc
          JOIN user_info u
            ON u.user_id = sc.user_id
         WHERE u.username = p_username;

        RETURN v_id;
    END;

    FUNCTION chat_msg_cnt(
        p_conv_id      NUMBER,
        p_sender_id    NUMBER,
        p_type         VARCHAR2,
        p_text         VARCHAR2,
        p_share_prod   NUMBER
    ) RETURN NUMBER IS
        v_cnt NUMBER;
    BEGIN
        SELECT COUNT(*)
          INTO v_cnt
          FROM chat_message
         WHERE conversation_id = p_conv_id
           AND sender_id = p_sender_id
           AND message_type = p_type
           AND NVL(message_text, '#NULL#') = NVL(p_text, '#NULL#')
           AND NVL(share_product_id, -1) = NVL(p_share_prod, -1);

        RETURN v_cnt;
    END;

    FUNCTION support_msg_cnt(
        p_conv_id   NUMBER,
        p_sender_id NUMBER,
        p_text      VARCHAR2
    ) RETURN NUMBER IS
        v_cnt NUMBER;
    BEGIN
        SELECT COUNT(*)
          INTO v_cnt
          FROM support_message
         WHERE conversation_id = p_conv_id
           AND sender_id = p_sender_id
           AND message_text = p_text;

        RETURN v_cnt;
    END;

    PROCEDURE ins_prod(
        p_product_name    VARCHAR2,
        p_description     VARCHAR2,
        p_price           NUMBER,
        p_seller_name     VARCHAR2,
        p_category_name   VARCHAR2,
        p_status          VARCHAR2,
        p_listing_type    VARCHAR2,
        p_create_time     DATE,
        p_audit_comment   VARCHAR2,
        p_total_quantity  NUMBER,
        p_sold_quantity   NUMBER,
        p_reserved_qty    NUMBER
    ) IS
        v_product_id  NUMBER;
        v_seller_id   NUMBER := user_id_of(p_seller_name);
        v_category_id NUMBER := cat_id_of(p_category_name);
        v_admin_id    NUMBER := user_id_of(c_admin_name);
        v_exists      NUMBER;
    BEGIN
        v_product_id := prod_id_opt(p_product_name);

        IF v_product_id IS NULL THEN
            v_product_id := product_seq.NEXTVAL;

            INSERT INTO product (
                product_id,
                product_name,
                description,
                price,
                seller_id,
                category_id,
                status,
                listing_type,
                create_time,
                audit_comment,
                total_quantity,
                sold_quantity,
                reserved_quantity
            ) VALUES (
                v_product_id,
                p_product_name,
                p_description,
                p_price,
                v_seller_id,
                v_category_id,
                p_status,
                p_listing_type,
                p_create_time,
                p_audit_comment,
                p_total_quantity,
                p_sold_quantity,
                p_reserved_qty
            );
        END IF;

        SELECT COUNT(*)
          INTO v_exists
          FROM product_audit_log
         WHERE product_id = v_product_id
           AND action_type = 'DEMO_SUBMIT';

        IF v_exists = 0 THEN
            INSERT INTO product_audit_log (
                log_id,
                product_id,
                operator_id,
                action_type,
                previous_status,
                new_status,
                comment_text,
                create_time
            ) VALUES (
                product_audit_log_seq.NEXTVAL,
                v_product_id,
                v_admin_id,
                'DEMO_SUBMIT',
                NULL,
                c_prod_pending,
                c_prod_submit_note,
                p_create_time - (90 / 1440)
            );
        END IF;

        SELECT COUNT(*)
          INTO v_exists
          FROM product_audit_log
         WHERE product_id = v_product_id
           AND action_type = 'DEMO_APPROVE';

        IF v_exists = 0 THEN
            INSERT INTO product_audit_log (
                log_id,
                product_id,
                operator_id,
                action_type,
                previous_status,
                new_status,
                comment_text,
                create_time
            ) VALUES (
                product_audit_log_seq.NEXTVAL,
                v_product_id,
                v_admin_id,
                'DEMO_APPROVE',
                c_prod_pending,
                p_status,
                p_audit_comment,
                p_create_time - (45 / 1440)
            );
        END IF;
    END;

    PROCEDURE ins_notice(
        p_title         VARCHAR2,
        p_content       VARCHAR2,
        p_notice_type   VARCHAR2,
        p_notice_status VARCHAR2,
        p_pinned        NUMBER,
        p_created_time  DATE
    ) IS
        v_notice_id NUMBER := notice_id_opt(p_title);
        v_admin_id  NUMBER := user_id_of(c_admin_name);
    BEGIN
        IF v_notice_id IS NULL THEN
            INSERT INTO system_notice (
                notice_id,
                title,
                content,
                notice_type,
                notice_status,
                pinned,
                created_by,
                created_time,
                updated_time
            ) VALUES (
                notice_seq.NEXTVAL,
                p_title,
                p_content,
                p_notice_type,
                p_notice_status,
                p_pinned,
                v_admin_id,
                p_created_time,
                p_created_time
            );
        ELSE
            UPDATE system_notice
               SET content = p_content,
                   notice_type = p_notice_type,
                   notice_status = p_notice_status,
                   pinned = p_pinned
             WHERE notice_id = v_notice_id;
        END IF;
    END;

    PROCEDURE ins_order(
        p_buyer_name     VARCHAR2,
        p_product_name   VARCHAR2,
        p_quantity       NUMBER,
        p_price          NUMBER,
        p_order_status   VARCHAR2,
        p_order_remark   VARCHAR2,
        p_order_time     DATE,
        p_expire_time    DATE,
        p_followup_time  DATE,
        p_followup_note  VARCHAR2,
        p_inventory_mode VARCHAR2
    ) IS
        v_order_id   NUMBER := order_id_opt(p_buyer_name, p_product_name, p_order_remark);
        v_buyer_id   NUMBER := user_id_of(p_buyer_name);
        v_product_id NUMBER := prod_id_of(p_product_name);
        v_total      NUMBER := p_quantity * p_price;
        v_exists     NUMBER;
    BEGIN
        IF v_order_id IS NULL THEN
            v_order_id := order_seq.NEXTVAL;

            INSERT INTO orders (
                order_id,
                buyer_id,
                order_time,
                total_price,
                order_status,
                order_remark,
                expire_time
            ) VALUES (
                v_order_id,
                v_buyer_id,
                p_order_time,
                v_total,
                p_order_status,
                p_order_remark,
                p_expire_time
            );

            INSERT INTO order_item (
                item_id,
                order_id,
                product_id,
                quantity,
                price
            ) VALUES (
                order_item_seq.NEXTVAL,
                v_order_id,
                v_product_id,
                p_quantity,
                p_price
            );

            IF p_inventory_mode = 'RESERVE' THEN
                UPDATE product
                   SET reserved_quantity = reserved_quantity + p_quantity
                 WHERE product_id = v_product_id;
            ELSIF p_inventory_mode = 'SELL' THEN
                UPDATE product
                   SET sold_quantity = sold_quantity + p_quantity
                 WHERE product_id = v_product_id;
            END IF;
        END IF;

        SELECT COUNT(*)
          INTO v_exists
          FROM order_status_log
         WHERE order_id = v_order_id
           AND action_type = 'DEMO_CREATE';

        IF v_exists = 0 THEN
            INSERT INTO order_status_log (
                log_id,
                order_id,
                operator_id,
                action_type,
                previous_status,
                new_status,
                note_text,
                create_time
            ) VALUES (
                order_status_log_seq.NEXTVAL,
                v_order_id,
                v_buyer_id,
                'DEMO_CREATE',
                NULL,
                c_order_wait_pay,
                c_order_create_note,
                p_order_time
            );
        END IF;

        IF p_order_status = c_order_paid THEN
            SELECT COUNT(*)
              INTO v_exists
              FROM order_status_log
             WHERE order_id = v_order_id
               AND action_type = 'DEMO_PAY';

            IF v_exists = 0 THEN
                INSERT INTO order_status_log (
                    log_id,
                    order_id,
                    operator_id,
                    action_type,
                    previous_status,
                    new_status,
                    note_text,
                    create_time
                ) VALUES (
                    order_status_log_seq.NEXTVAL,
                    v_order_id,
                    v_buyer_id,
                    'DEMO_PAY',
                    c_order_wait_pay,
                    c_order_paid,
                    p_followup_note,
                    p_followup_time
                );
            END IF;
        ELSIF p_order_status = c_order_cancel THEN
            SELECT COUNT(*)
              INTO v_exists
              FROM order_status_log
             WHERE order_id = v_order_id
               AND action_type = 'DEMO_CANCEL';

            IF v_exists = 0 THEN
                INSERT INTO order_status_log (
                    log_id,
                    order_id,
                    operator_id,
                    action_type,
                    previous_status,
                    new_status,
                    note_text,
                    create_time
                ) VALUES (
                    order_status_log_seq.NEXTVAL,
                    v_order_id,
                    v_buyer_id,
                    'DEMO_CANCEL',
                    c_order_wait_pay,
                    c_order_cancel,
                    p_followup_note,
                    p_followup_time
                );
            END IF;
        END IF;
    END;

    PROCEDURE ins_ticket_chat IS
        v_conv_id     NUMBER := chat_conv_opt(c_user_huang, c_prod_ticket);
        v_product_id  NUMBER := prod_id_of(c_prod_ticket);
        v_buyer_id    NUMBER := user_id_of(c_user_huang);
        v_seller_id   NUMBER;
        v_category    VARCHAR2(50);
    BEGIN
        SELECT seller_id
          INTO v_seller_id
          FROM product
         WHERE product_id = v_product_id;

        SELECT c.category_name
          INTO v_category
          FROM product p
          JOIN category c
            ON c.category_id = p.category_id
         WHERE p.product_id = v_product_id;

        IF v_conv_id IS NULL THEN
            v_conv_id := chat_conversation_seq.NEXTVAL;

            INSERT INTO chat_conversation (
                conversation_id,
                product_id,
                buyer_id,
                seller_id,
                create_time,
                last_message_time,
                last_message_type,
                last_message_preview,
                last_sender_id,
                buyer_unread_count,
                seller_unread_count
            ) VALUES (
                v_conv_id,
                v_product_id,
                v_buyer_id,
                v_seller_id,
                TO_DATE('202604181942', 'yyyymmddhh24mi'),
                TO_DATE('202604181948', 'yyyymmddhh24mi'),
                'TEXT',
                c_chat_seller_text,
                v_seller_id,
                1,
                0
            );
        ELSE
            UPDATE chat_conversation
               SET last_message_time = TO_DATE('202604181948', 'yyyymmddhh24mi'),
                   last_message_type = 'TEXT',
                   last_message_preview = c_chat_seller_text,
                   last_sender_id = v_seller_id,
                   buyer_unread_count = 1,
                   seller_unread_count = 0
             WHERE conversation_id = v_conv_id;
        END IF;

        IF chat_msg_cnt(v_conv_id, v_buyer_id, 'PRODUCT_CARD', NULL, v_product_id) = 0 THEN
            INSERT INTO chat_message (
                message_id,
                conversation_id,
                sender_id,
                message_type,
                message_text,
                share_product_id,
                share_product_name,
                share_product_price,
                share_product_status,
                share_category_name,
                read_by_counterparty,
                read_time,
                create_time
            ) VALUES (
                chat_message_seq.NEXTVAL,
                v_conv_id,
                v_buyer_id,
                'PRODUCT_CARD',
                NULL,
                v_product_id,
                c_prod_ticket,
                68,
                c_prod_sale,
                v_category,
                1,
                TO_DATE('202604181943', 'yyyymmddhh24mi'),
                TO_DATE('202604181942', 'yyyymmddhh24mi')
            );
        END IF;

        IF chat_msg_cnt(v_conv_id, v_buyer_id, 'TEXT', c_chat_buyer_text, NULL) = 0 THEN
            INSERT INTO chat_message (
                message_id,
                conversation_id,
                sender_id,
                message_type,
                message_text,
                read_by_counterparty,
                read_time,
                create_time
            ) VALUES (
                chat_message_seq.NEXTVAL,
                v_conv_id,
                v_buyer_id,
                'TEXT',
                c_chat_buyer_text,
                1,
                TO_DATE('202604181946', 'yyyymmddhh24mi'),
                TO_DATE('202604181945', 'yyyymmddhh24mi')
            );
        END IF;

        IF chat_msg_cnt(v_conv_id, v_seller_id, 'TEXT', c_chat_seller_text, NULL) = 0 THEN
            INSERT INTO chat_message (
                message_id,
                conversation_id,
                sender_id,
                message_type,
                message_text,
                read_by_counterparty,
                read_time,
                create_time
            ) VALUES (
                chat_message_seq.NEXTVAL,
                v_conv_id,
                v_seller_id,
                'TEXT',
                c_chat_seller_text,
                0,
                NULL,
                TO_DATE('202604181948', 'yyyymmddhh24mi')
            );
        END IF;
    END;

    PROCEDURE ins_support_conv IS
        v_conv_id NUMBER := sup_conv_opt(c_user_feng);
        v_user_id NUMBER := user_id_of(c_user_feng);
    BEGIN
        IF v_conv_id IS NULL THEN
            v_conv_id := support_conversation_seq.NEXTVAL;

            INSERT INTO support_conversation (
                conversation_id,
                user_id,
                create_time,
                last_message_time,
                last_message_preview,
                last_sender_id,
                user_unread_count,
                admin_unread_count,
                ai_assistant_enabled
            ) VALUES (
                v_conv_id,
                v_user_id,
                TO_DATE('202604191018', 'yyyymmddhh24mi'),
                TO_DATE('202604191018', 'yyyymmddhh24mi'),
                c_support_text,
                v_user_id,
                0,
                1,
                0
            );
        ELSE
            UPDATE support_conversation
               SET last_message_time = TO_DATE('202604191018', 'yyyymmddhh24mi'),
                   last_message_preview = c_support_text,
                   last_sender_id = v_user_id,
                   user_unread_count = 0,
                   admin_unread_count = 1,
                   ai_assistant_enabled = 0
             WHERE conversation_id = v_conv_id;
        END IF;

        IF support_msg_cnt(v_conv_id, v_user_id, c_support_text) = 0 THEN
            INSERT INTO support_message (
                message_id,
                conversation_id,
                sender_id,
                message_text,
                read_by_counterparty,
                read_time,
                create_time
            ) VALUES (
                support_message_seq.NEXTVAL,
                v_conv_id,
                v_user_id,
                c_support_text,
                0,
                NULL,
                TO_DATE('202604191018', 'yyyymmddhh24mi')
            );
        END IF;
    END;

    PROCEDURE ins_ntf(
        p_username          VARCHAR2,
        p_title             VARCHAR2,
        p_content           VARCHAR2,
        p_notification_type VARCHAR2,
        p_related_id        NUMBER,
        p_target_path       VARCHAR2,
        p_read_status       NUMBER,
        p_create_time       DATE
    ) IS
        v_user_id NUMBER := user_id_of(p_username);
        v_exists  NUMBER;
    BEGIN
        SELECT COUNT(*)
          INTO v_exists
          FROM user_notification
         WHERE user_id = v_user_id
           AND title = p_title
           AND NVL(target_path, '#NULL#') = NVL(p_target_path, '#NULL#');

        IF v_exists = 0 THEN
            INSERT INTO user_notification (
                notification_id,
                user_id,
                title,
                content,
                notification_type,
                related_id,
                target_path,
                read_status,
                create_time,
                read_time
            ) VALUES (
                user_notification_seq.NEXTVAL,
                v_user_id,
                p_title,
                p_content,
                p_notification_type,
                p_related_id,
                p_target_path,
                p_read_status,
                p_create_time,
                CASE
                    WHEN p_read_status = 1 THEN p_create_time + (20 / 1440)
                    ELSE NULL
                END
            );
        END IF;
    END;

BEGIN
    ins_prod(
        p_product_name   => c_prod_ticket,
        p_description    => c_ticket_desc,
        p_price          => 68,
        p_seller_name    => c_user_feng,
        p_category_name  => c_cat_ticket,
        p_status         => c_prod_sale,
        p_listing_type   => 'SALE',
        p_create_time    => TO_DATE('202604181210', 'yyyymmddhh24mi'),
        p_audit_comment  => c_ticket_audit,
        p_total_quantity => 1,
        p_sold_quantity  => 0,
        p_reserved_qty   => 0
    );

    ins_prod(
        p_product_name   => c_prod_grad_robe,
        p_description    => c_grad_robe_desc,
        p_price          => 58,
        p_seller_name    => c_user_xie,
        p_category_name  => c_cat_bag,
        p_status         => c_prod_sale,
        p_listing_type   => 'WANTED',
        p_create_time    => TO_DATE('202604190915', 'yyyymmddhh24mi'),
        p_audit_comment  => c_grad_robe_audit,
        p_total_quantity => 1,
        p_sold_quantity  => 0,
        p_reserved_qty   => 0
    );

    ins_notice(
        p_title         => c_notice_title,
        p_content       => c_notice_content,
        p_notice_type   => 'NOTICE',
        p_notice_status => 'INACTIVE',
        p_pinned        => 0,
        p_created_time  => TO_DATE('202604160900', 'yyyymmddhh24mi')
    );

    ins_order(
        p_buyer_name     => c_user_huang,
        p_product_name   => c_prod_ticket,
        p_quantity       => 1,
        p_price          => 68,
        p_order_status   => c_order_paid,
        p_order_remark   => c_paid_remark,
        p_order_time     => TO_DATE('202604181955', 'yyyymmddhh24mi'),
        p_expire_time    => TO_DATE('202604192230', 'yyyymmddhh24mi'),
        p_followup_time  => TO_DATE('202604182002', 'yyyymmddhh24mi'),
        p_followup_note  => c_paid_note,
        p_inventory_mode => 'RESERVE'
    );

    ins_order(
        p_buyer_name     => c_user_zhou,
        p_product_name   => c_prod_suitcase,
        p_quantity       => 1,
        p_price          => 118,
        p_order_status   => c_order_cancel,
        p_order_remark   => c_cancel_remark,
        p_order_time     => TO_DATE('202604180930', 'yyyymmddhh24mi'),
        p_expire_time    => TO_DATE('202604191800', 'yyyymmddhh24mi'),
        p_followup_time  => TO_DATE('202604180942', 'yyyymmddhh24mi'),
        p_followup_note  => c_cancel_note,
        p_inventory_mode => 'NONE'
    );

    ins_ticket_chat;
    ins_support_conv;

    v_paid_order_id := order_id_opt(c_user_huang, c_prod_ticket, c_paid_remark);
    v_cancel_order_id := order_id_opt(c_user_zhou, c_prod_suitcase, c_cancel_remark);
    v_support_conv_id := sup_conv_opt(c_user_feng);

    ins_ntf(
        p_username          => c_user_huang,
        p_title             => c_ntf_paid_title,
        p_content           => c_ntf_paid_content,
        p_notification_type => 'ORDER',
        p_related_id        => v_paid_order_id,
        p_target_path       => '/orders',
        p_read_status       => 0,
        p_create_time       => TO_DATE('202604182003', 'yyyymmddhh24mi')
    );

    ins_ntf(
        p_username          => c_user_feng,
        p_title             => c_ntf_seller_title,
        p_content           => c_ntf_seller_text,
        p_notification_type => 'ORDER',
        p_related_id        => v_paid_order_id,
        p_target_path       => '/orders',
        p_read_status       => 0,
        p_create_time       => TO_DATE('202604182004', 'yyyymmddhh24mi')
    );

    ins_ntf(
        p_username          => c_user_zhou,
        p_title             => c_ntf_cancel_title,
        p_content           => c_ntf_cancel_text,
        p_notification_type => 'ORDER',
        p_related_id        => v_cancel_order_id,
        p_target_path       => '/orders',
        p_read_status       => 0,
        p_create_time       => TO_DATE('202604180945', 'yyyymmddhh24mi')
    );

    ins_ntf(
        p_username          => c_admin_name,
        p_title             => c_ntf_admin_title,
        p_content           => c_ntf_admin_text,
        p_notification_type => 'SYSTEM',
        p_related_id        => v_support_conv_id,
        p_target_path       => '/support',
        p_read_status       => 0,
        p_create_time       => TO_DATE('202604191020', 'yyyymmddhh24mi')
    );

    COMMIT;
    DBMS_OUTPUT.PUT_LINE('Supplemental demo data applied successfully.');
END;
/

PROMPT Supplemental demo data applied successfully.
