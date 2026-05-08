PROMPT Cleaning invalid admin-owned marketplace records...

DECLARE
    v_admin_id NUMBER;
    v_default_seller_id NUMBER;
    v_updated NUMBER := 0;
BEGIN
    SELECT USER_ID INTO v_admin_id FROM USER_INFO WHERE USERNAME = 'admin';

    BEGIN
        SELECT USER_ID INTO v_default_seller_id FROM USER_INFO WHERE USERNAME = 'seller_digital';
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            SELECT USER_ID INTO v_default_seller_id FROM USER_INFO WHERE USERNAME = 'student';
    END;

    UPDATE PRODUCT
       SET SELLER_ID = v_default_seller_id,
           AUDIT_COMMENT = 'Seller account corrected to a normal user for marketplace consistency.'
     WHERE PRODUCT_ID = 2
       AND SELLER_ID = v_admin_id
       AND NOT EXISTS (SELECT 1 FROM ORDER_ITEM oi WHERE oi.PRODUCT_ID = PRODUCT.PRODUCT_ID)
       AND NOT EXISTS (SELECT 1 FROM REVIEW r WHERE r.PRODUCT_ID = PRODUCT.PRODUCT_ID)
       AND NOT EXISTS (SELECT 1 FROM CHAT_CONVERSATION c WHERE c.PRODUCT_ID = PRODUCT.PRODUCT_ID);

    v_updated := SQL%ROWCOUNT;

    IF v_updated > 0 THEN
        INSERT INTO PRODUCT_AUDIT_LOG (
            PRODUCT_ID,
            OPERATOR_ID,
            ACTION_TYPE,
            PREVIOUS_STATUS,
            NEW_STATUS,
            COMMENT_TEXT,
            CREATE_TIME
        )
        SELECT PRODUCT_ID,
               v_admin_id,
               'DATA_FIX',
               STATUS,
               STATUS,
               'Seller corrected to a normal user account for chat consistency.',
               SYSDATE
          FROM PRODUCT
         WHERE PRODUCT_ID = 2
           AND SELLER_ID = v_default_seller_id;
    END IF;

    DELETE FROM CHAT_MESSAGE
     WHERE CONVERSATION_ID IN (
         SELECT c.CONVERSATION_ID
           FROM CHAT_CONVERSATION c
           JOIN USER_INFO buyer ON buyer.USER_ID = c.BUYER_ID
           JOIN USER_INFO seller ON seller.USER_ID = c.SELLER_ID
          WHERE buyer.ROLE = 'ADMIN'
             OR seller.ROLE = 'ADMIN'
     );

    DELETE FROM CHAT_CONVERSATION
     WHERE CONVERSATION_ID IN (
         SELECT c.CONVERSATION_ID
           FROM CHAT_CONVERSATION c
           JOIN USER_INFO buyer ON buyer.USER_ID = c.BUYER_ID
           JOIN USER_INFO seller ON seller.USER_ID = c.SELLER_ID
          WHERE buyer.ROLE = 'ADMIN'
             OR seller.ROLE = 'ADMIN'
     );

    COMMIT;
END;
/

PROMPT Product and chat cleanup finished.
