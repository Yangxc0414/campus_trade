PROMPT Upgrading Oracle security layering, audit trail, and scheduler snapshot features...
SET DEFINE OFF;

BEGIN DBMS_SCHEDULER.DROP_JOB('JOB_REFRESH_TRADE_SNAPSHOT', TRUE); EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP MATERIALIZED VIEW MV_USER_TRADE_SNAPSHOT'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP TRIGGER trg_audit_system_notice'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP TRIGGER trg_audit_orders'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP TRIGGER trg_audit_product'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP TRIGGER trg_audit_user_info'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP TRIGGER trg_business_audit_log_id'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP FUNCTION fn_audit_escape'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP PROCEDURE refresh_user_trade_snapshot'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP PROCEDURE write_business_audit_log'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP TABLE BUSINESS_AUDIT_LOG CASCADE CONSTRAINTS'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP SEQUENCE business_audit_log_seq'; EXCEPTION WHEN OTHERS THEN NULL; END;
/

CREATE TABLE BUSINESS_AUDIT_LOG (
    AUDIT_ID NUMBER,
    ENTITY_TYPE VARCHAR2(40) NOT NULL,
    ENTITY_KEY VARCHAR2(200) NOT NULL,
    ACTION_TYPE VARCHAR2(20) NOT NULL,
    DB_USER_NAME VARCHAR2(30) NOT NULL,
    CLIENT_IDENTIFIER VARCHAR2(256),
    MODULE_NAME VARCHAR2(64),
    ACTION_NAME VARCHAR2(64),
    CHANGED_AT DATE DEFAULT SYSDATE NOT NULL,
    OLD_DATA CLOB,
    NEW_DATA CLOB,
    REMARK VARCHAR2(200),
    CONSTRAINT PK_BUSINESS_AUDIT_LOG PRIMARY KEY (AUDIT_ID),
    CONSTRAINT CK_BUSINESS_AUDIT_ACTION CHECK (ACTION_TYPE IN ('INSERT', 'UPDATE', 'DELETE'))
) LOB (OLD_DATA) STORE AS (TABLESPACE CAMPUS_TRADE_LOB)
  LOB (NEW_DATA) STORE AS (TABLESPACE CAMPUS_TRADE_LOB);

CREATE SEQUENCE BUSINESS_AUDIT_LOG_SEQ START WITH 1 INCREMENT BY 1 NOCACHE;

CREATE OR REPLACE TRIGGER trg_business_audit_log_id
BEFORE INSERT ON BUSINESS_AUDIT_LOG
FOR EACH ROW
BEGIN
    IF :NEW.AUDIT_ID IS NULL THEN
        SELECT BUSINESS_AUDIT_LOG_SEQ.NEXTVAL INTO :NEW.AUDIT_ID FROM DUAL;
    END IF;
END;
/

CREATE OR REPLACE FUNCTION fn_audit_escape(
    p_value IN VARCHAR2
)
RETURN VARCHAR2
IS
BEGIN
    RETURN REPLACE(
        REPLACE(
            REPLACE(
                REPLACE(NVL(p_value, ''), '\', '\\'),
                '"',
                '\"'
            ),
            CHR(10),
            '\n'
        ),
        CHR(13),
        '\r'
    );
END;
/

CREATE OR REPLACE PROCEDURE write_business_audit_log(
    p_entity_type IN VARCHAR2,
    p_entity_key IN VARCHAR2,
    p_action_type IN VARCHAR2,
    p_old_data IN CLOB,
    p_new_data IN CLOB,
    p_remark IN VARCHAR2 DEFAULT NULL
)
IS
BEGIN
    INSERT INTO BUSINESS_AUDIT_LOG (
        ENTITY_TYPE,
        ENTITY_KEY,
        ACTION_TYPE,
        DB_USER_NAME,
        CLIENT_IDENTIFIER,
        MODULE_NAME,
        ACTION_NAME,
        OLD_DATA,
        NEW_DATA,
        REMARK
    ) VALUES (
        SUBSTR(p_entity_type, 1, 40),
        SUBSTR(p_entity_key, 1, 200),
        SUBSTR(p_action_type, 1, 20),
        USER,
        SUBSTR(SYS_CONTEXT('USERENV', 'CLIENT_IDENTIFIER'), 1, 256),
        SUBSTR(SYS_CONTEXT('USERENV', 'MODULE'), 1, 64),
        SUBSTR(SYS_CONTEXT('USERENV', 'ACTION'), 1, 64),
        p_old_data,
        p_new_data,
        SUBSTR(p_remark, 1, 200)
    );
END;
/

CREATE OR REPLACE TRIGGER trg_audit_user_info
AFTER INSERT OR UPDATE OR DELETE ON USER_INFO
FOR EACH ROW
DECLARE
    v_old_data CLOB;
    v_new_data CLOB;
BEGIN
    IF INSERTING OR UPDATING THEN
        v_new_data := TO_CLOB('{"userId":' || NVL(TO_CHAR(:NEW.USER_ID), 'null')
            || ',"username":"' || fn_audit_escape(:NEW.USERNAME)
            || '","email":"' || fn_audit_escape(:NEW.EMAIL)
            || '","phone":"' || fn_audit_escape(:NEW.PHONE)
            || '","role":"' || fn_audit_escape(:NEW.ROLE)
            || '","registerTime":"' || TO_CHAR(:NEW.REGISTER_TIME, 'YYYY-MM-DD HH24:MI:SS')
            || '"}');
    END IF;

    IF UPDATING OR DELETING THEN
        v_old_data := TO_CLOB('{"userId":' || NVL(TO_CHAR(:OLD.USER_ID), 'null')
            || ',"username":"' || fn_audit_escape(:OLD.USERNAME)
            || '","email":"' || fn_audit_escape(:OLD.EMAIL)
            || '","phone":"' || fn_audit_escape(:OLD.PHONE)
            || '","role":"' || fn_audit_escape(:OLD.ROLE)
            || '","registerTime":"' || TO_CHAR(:OLD.REGISTER_TIME, 'YYYY-MM-DD HH24:MI:SS')
            || '"}');
    END IF;

    IF INSERTING THEN
        write_business_audit_log('USER_INFO', TO_CHAR(:NEW.USER_ID), 'INSERT', NULL, v_new_data, 'USER_INFO inserted');
    ELSIF UPDATING THEN
        write_business_audit_log('USER_INFO', TO_CHAR(:NEW.USER_ID), 'UPDATE', v_old_data, v_new_data, 'USER_INFO updated');
    ELSIF DELETING THEN
        write_business_audit_log('USER_INFO', TO_CHAR(:OLD.USER_ID), 'DELETE', v_old_data, NULL, 'USER_INFO deleted');
    END IF;
END;
/

CREATE OR REPLACE TRIGGER trg_audit_product
AFTER INSERT OR UPDATE OR DELETE ON PRODUCT
FOR EACH ROW
DECLARE
    v_old_data CLOB;
    v_new_data CLOB;
BEGIN
    IF INSERTING OR UPDATING THEN
        v_new_data := TO_CLOB('{"productId":' || NVL(TO_CHAR(:NEW.PRODUCT_ID), 'null')
            || ',"productName":"' || fn_audit_escape(:NEW.PRODUCT_NAME)
            || '","price":' || NVL(TO_CHAR(:NEW.PRICE), 'null')
            || ',"sellerId":' || NVL(TO_CHAR(:NEW.SELLER_ID), 'null')
            || ',"categoryId":' || NVL(TO_CHAR(:NEW.CATEGORY_ID), 'null')
            || ',"status":"' || fn_audit_escape(:NEW.STATUS)
            || '","listingType":"' || fn_audit_escape(:NEW.LISTING_TYPE)
            || '","auditComment":"' || fn_audit_escape(:NEW.AUDIT_COMMENT)
            || '","totalQuantity":' || NVL(TO_CHAR(:NEW.TOTAL_QUANTITY), 'null')
            || ',"soldQuantity":' || NVL(TO_CHAR(:NEW.SOLD_QUANTITY), 'null')
            || ',"reservedQuantity":' || NVL(TO_CHAR(:NEW.RESERVED_QUANTITY), 'null')
            || '}');
    END IF;

    IF UPDATING OR DELETING THEN
        v_old_data := TO_CLOB('{"productId":' || NVL(TO_CHAR(:OLD.PRODUCT_ID), 'null')
            || ',"productName":"' || fn_audit_escape(:OLD.PRODUCT_NAME)
            || '","price":' || NVL(TO_CHAR(:OLD.PRICE), 'null')
            || ',"sellerId":' || NVL(TO_CHAR(:OLD.SELLER_ID), 'null')
            || ',"categoryId":' || NVL(TO_CHAR(:OLD.CATEGORY_ID), 'null')
            || ',"status":"' || fn_audit_escape(:OLD.STATUS)
            || '","listingType":"' || fn_audit_escape(:OLD.LISTING_TYPE)
            || '","auditComment":"' || fn_audit_escape(:OLD.AUDIT_COMMENT)
            || '","totalQuantity":' || NVL(TO_CHAR(:OLD.TOTAL_QUANTITY), 'null')
            || ',"soldQuantity":' || NVL(TO_CHAR(:OLD.SOLD_QUANTITY), 'null')
            || ',"reservedQuantity":' || NVL(TO_CHAR(:OLD.RESERVED_QUANTITY), 'null')
            || '}');
    END IF;

    IF INSERTING THEN
        write_business_audit_log('PRODUCT', TO_CHAR(:NEW.PRODUCT_ID), 'INSERT', NULL, v_new_data, 'PRODUCT inserted');
    ELSIF UPDATING THEN
        write_business_audit_log('PRODUCT', TO_CHAR(:NEW.PRODUCT_ID), 'UPDATE', v_old_data, v_new_data, 'PRODUCT updated');
    ELSIF DELETING THEN
        write_business_audit_log('PRODUCT', TO_CHAR(:OLD.PRODUCT_ID), 'DELETE', v_old_data, NULL, 'PRODUCT deleted');
    END IF;
END;
/

CREATE OR REPLACE TRIGGER trg_audit_orders
AFTER INSERT OR UPDATE OR DELETE ON ORDERS
FOR EACH ROW
DECLARE
    v_old_data CLOB;
    v_new_data CLOB;
BEGIN
    IF INSERTING OR UPDATING THEN
        v_new_data := TO_CLOB('{"orderId":' || NVL(TO_CHAR(:NEW.ORDER_ID), 'null')
            || ',"buyerId":' || NVL(TO_CHAR(:NEW.BUYER_ID), 'null')
            || ',"totalPrice":' || NVL(TO_CHAR(:NEW.TOTAL_PRICE), 'null')
            || ',"orderStatus":"' || fn_audit_escape(:NEW.ORDER_STATUS)
            || '","orderRemark":"' || fn_audit_escape(:NEW.ORDER_REMARK)
            || '","orderTime":"' || TO_CHAR(:NEW.ORDER_TIME, 'YYYY-MM-DD HH24:MI:SS')
            || '","expireTime":"' || CASE WHEN :NEW.EXPIRE_TIME IS NULL THEN '' ELSE TO_CHAR(:NEW.EXPIRE_TIME, 'YYYY-MM-DD HH24:MI:SS') END
            || '"}');
    END IF;

    IF UPDATING OR DELETING THEN
        v_old_data := TO_CLOB('{"orderId":' || NVL(TO_CHAR(:OLD.ORDER_ID), 'null')
            || ',"buyerId":' || NVL(TO_CHAR(:OLD.BUYER_ID), 'null')
            || ',"totalPrice":' || NVL(TO_CHAR(:OLD.TOTAL_PRICE), 'null')
            || ',"orderStatus":"' || fn_audit_escape(:OLD.ORDER_STATUS)
            || '","orderRemark":"' || fn_audit_escape(:OLD.ORDER_REMARK)
            || '","orderTime":"' || TO_CHAR(:OLD.ORDER_TIME, 'YYYY-MM-DD HH24:MI:SS')
            || '","expireTime":"' || CASE WHEN :OLD.EXPIRE_TIME IS NULL THEN '' ELSE TO_CHAR(:OLD.EXPIRE_TIME, 'YYYY-MM-DD HH24:MI:SS') END
            || '"}');
    END IF;

    IF INSERTING THEN
        write_business_audit_log('ORDERS', TO_CHAR(:NEW.ORDER_ID), 'INSERT', NULL, v_new_data, 'ORDERS inserted');
    ELSIF UPDATING THEN
        write_business_audit_log('ORDERS', TO_CHAR(:NEW.ORDER_ID), 'UPDATE', v_old_data, v_new_data, 'ORDERS updated');
    ELSIF DELETING THEN
        write_business_audit_log('ORDERS', TO_CHAR(:OLD.ORDER_ID), 'DELETE', v_old_data, NULL, 'ORDERS deleted');
    END IF;
END;
/

CREATE OR REPLACE TRIGGER trg_audit_system_notice
AFTER INSERT OR UPDATE OR DELETE ON SYSTEM_NOTICE
FOR EACH ROW
DECLARE
    v_old_data CLOB;
    v_new_data CLOB;
BEGIN
    IF INSERTING OR UPDATING THEN
        v_new_data := TO_CLOB('{"noticeId":' || NVL(TO_CHAR(:NEW.NOTICE_ID), 'null')
            || ',"title":"' || fn_audit_escape(:NEW.TITLE)
            || '","noticeType":"' || fn_audit_escape(:NEW.NOTICE_TYPE)
            || '","noticeStatus":"' || fn_audit_escape(:NEW.NOTICE_STATUS)
            || '","pinned":' || NVL(TO_CHAR(:NEW.PINNED), '0')
            || ',"createdBy":' || NVL(TO_CHAR(:NEW.CREATED_BY), 'null')
            || ',"content":"' || fn_audit_escape(DBMS_LOB.SUBSTR(:NEW.CONTENT, 1200, 1))
            || '"}');
    END IF;

    IF UPDATING OR DELETING THEN
        v_old_data := TO_CLOB('{"noticeId":' || NVL(TO_CHAR(:OLD.NOTICE_ID), 'null')
            || ',"title":"' || fn_audit_escape(:OLD.TITLE)
            || '","noticeType":"' || fn_audit_escape(:OLD.NOTICE_TYPE)
            || '","noticeStatus":"' || fn_audit_escape(:OLD.NOTICE_STATUS)
            || '","pinned":' || NVL(TO_CHAR(:OLD.PINNED), '0')
            || ',"createdBy":' || NVL(TO_CHAR(:OLD.CREATED_BY), 'null')
            || ',"content":"' || fn_audit_escape(DBMS_LOB.SUBSTR(:OLD.CONTENT, 1200, 1))
            || '"}');
    END IF;

    IF INSERTING THEN
        write_business_audit_log('SYSTEM_NOTICE', TO_CHAR(:NEW.NOTICE_ID), 'INSERT', NULL, v_new_data, 'SYSTEM_NOTICE inserted');
    ELSIF UPDATING THEN
        write_business_audit_log('SYSTEM_NOTICE', TO_CHAR(:NEW.NOTICE_ID), 'UPDATE', v_old_data, v_new_data, 'SYSTEM_NOTICE updated');
    ELSIF DELETING THEN
        write_business_audit_log('SYSTEM_NOTICE', TO_CHAR(:OLD.NOTICE_ID), 'DELETE', v_old_data, NULL, 'SYSTEM_NOTICE deleted');
    END IF;
END;
/

CREATE INDEX IDX_BUSINESS_AUDIT_ENTITY ON BUSINESS_AUDIT_LOG(ENTITY_TYPE, ENTITY_KEY, CHANGED_AT) TABLESPACE CAMPUS_TRADE_IDX;
CREATE INDEX IDX_BUSINESS_AUDIT_TIME ON BUSINESS_AUDIT_LOG(CHANGED_AT) TABLESPACE CAMPUS_TRADE_IDX;

CREATE MATERIALIZED VIEW MV_USER_TRADE_SNAPSHOT
BUILD IMMEDIATE
REFRESH COMPLETE ON DEMAND
AS
SELECT U.USER_ID,
       U.USERNAME,
       NVL(BUYER_STATS.TOTAL_TRADE_AMOUNT, 0) AS TOTAL_TRADE_AMOUNT,
       NVL(BUYER_STATS.BUYER_ORDER_COUNT, 0) AS BUYER_ORDER_COUNT,
       NVL(BUYER_STATS.COMPLETED_ORDER_COUNT, 0) AS COMPLETED_ORDER_COUNT,
       NVL(SELLER_STATS.SELLER_ORDER_COUNT, 0) AS SELLER_ORDER_COUNT,
       NVL(PRODUCT_STATS.PUBLISHED_PRODUCT_COUNT, 0) AS PUBLISHED_PRODUCT_COUNT
FROM USER_INFO U
LEFT JOIN (
    SELECT O.BUYER_ID AS USER_ID,
           NVL(SUM(CASE WHEN O.ORDER_STATUS <> UNISTR('\5DF2\53D6\6D88') THEN O.TOTAL_PRICE ELSE 0 END), 0) AS TOTAL_TRADE_AMOUNT,
           COUNT(*) AS BUYER_ORDER_COUNT,
           SUM(CASE WHEN O.ORDER_STATUS = UNISTR('\5DF2\5B8C\6210') THEN 1 ELSE 0 END) AS COMPLETED_ORDER_COUNT
      FROM ORDERS O
     GROUP BY O.BUYER_ID
) BUYER_STATS
ON BUYER_STATS.USER_ID = U.USER_ID
LEFT JOIN (
    SELECT P.SELLER_ID AS USER_ID,
           COUNT(DISTINCT O.ORDER_ID) AS SELLER_ORDER_COUNT
      FROM PRODUCT P
      LEFT JOIN ORDER_ITEM OI
        ON OI.PRODUCT_ID = P.PRODUCT_ID
      LEFT JOIN ORDERS O
        ON O.ORDER_ID = OI.ORDER_ID
     GROUP BY P.SELLER_ID
) SELLER_STATS
ON SELLER_STATS.USER_ID = U.USER_ID
LEFT JOIN (
    SELECT P.SELLER_ID AS USER_ID,
           COUNT(*) AS PUBLISHED_PRODUCT_COUNT
      FROM PRODUCT P
     GROUP BY P.SELLER_ID
) PRODUCT_STATS
ON PRODUCT_STATS.USER_ID = U.USER_ID;

CREATE INDEX IDX_MV_USER_TRADE_AMOUNT ON MV_USER_TRADE_SNAPSHOT(TOTAL_TRADE_AMOUNT, USER_ID) TABLESPACE CAMPUS_TRADE_IDX;

CREATE OR REPLACE PROCEDURE refresh_user_trade_snapshot
IS
BEGIN
    DBMS_MVIEW.REFRESH('MV_USER_TRADE_SNAPSHOT', 'C');
END;
/

BEGIN
    DBMS_SCHEDULER.CREATE_JOB(
        job_name        => 'JOB_REFRESH_TRADE_SNAPSHOT',
        job_type        => 'STORED_PROCEDURE',
        job_action      => 'REFRESH_USER_TRADE_SNAPSHOT',
        start_date      => SYSTIMESTAMP,
        repeat_interval => 'FREQ=MINUTELY;INTERVAL=10',
        enabled         => FALSE,
        comments        => 'Refresh campus trade materialized user trade snapshot'
    );
    DBMS_SCHEDULER.ENABLE('JOB_REFRESH_TRADE_SNAPSHOT');
END;
/

DECLARE
    TYPE statement_list IS TABLE OF VARCHAR2(4000);
    v_statements statement_list := statement_list(
        'GRANT SELECT, INSERT, UPDATE, DELETE ON USER_INFO TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON CATEGORY TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON PRODUCT TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON ORDERS TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON ORDER_ITEM TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON REVIEW TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON REPORT TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON USER_SESSION TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON PRODUCT_AUDIT_LOG TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON ORDER_STATUS_LOG TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON CHAT_CONVERSATION TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON CHAT_MESSAGE TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON SYSTEM_NOTICE TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT, INSERT, UPDATE, DELETE ON USER_NOTIFICATION TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT ON HOT_PRODUCTS TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT EXECUTE ON USER_TOTAL_TRADE TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT EXECUTE ON FN_PRODUCT_AVAILABLE_QTY TO CAMPUS_TRADE_RUNTIME_ROLE',
        'GRANT SELECT ON USER_INFO TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON CATEGORY TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON PRODUCT TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON ORDERS TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON ORDER_ITEM TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON REVIEW TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON REPORT TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON USER_SESSION TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON PRODUCT_AUDIT_LOG TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON ORDER_STATUS_LOG TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON CHAT_CONVERSATION TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON CHAT_MESSAGE TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON SYSTEM_NOTICE TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON USER_NOTIFICATION TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON BUSINESS_AUDIT_LOG TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON HOT_PRODUCTS TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON MV_USER_TRADE_SNAPSHOT TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT EXECUTE ON USER_TOTAL_TRADE TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT EXECUTE ON FN_PRODUCT_AVAILABLE_QTY TO CAMPUS_TRADE_READONLY_ROLE',
        'GRANT SELECT ON BUSINESS_AUDIT_LOG TO CAMPUS_TRADE_AUDIT_ROLE',
        'GRANT SELECT ON PRODUCT_AUDIT_LOG TO CAMPUS_TRADE_AUDIT_ROLE',
        'GRANT SELECT ON ORDER_STATUS_LOG TO CAMPUS_TRADE_AUDIT_ROLE',
        'GRANT SELECT ON USER_SESSION TO CAMPUS_TRADE_AUDIT_ROLE',
        'GRANT SELECT ON USER_NOTIFICATION TO CAMPUS_TRADE_AUDIT_ROLE',
        'GRANT SELECT ON SYSTEM_NOTICE TO CAMPUS_TRADE_AUDIT_ROLE',
        'GRANT SELECT ON MV_USER_TRADE_SNAPSHOT TO CAMPUS_TRADE_AUDIT_ROLE'
    );
BEGIN
    FOR i IN 1 .. v_statements.COUNT LOOP
        BEGIN
            EXECUTE IMMEDIATE v_statements(i);
        EXCEPTION
            WHEN OTHERS THEN
                IF SQLCODE NOT IN (-1919, -1927) THEN
                    RAISE;
                END IF;
        END;
    END LOOP;
END;
/

PROMPT Security layering, audit trail, and scheduler snapshot upgrade finished.
