SET DEFINE OFF;

DECLARE
    c_app_username        CONSTANT VARCHAR2(30) := 'CAMPUS_TRADE_APP';
    c_app_password        CONSTANT VARCHAR2(128) := 'campus_trade_app_2026';
    c_runtime_username    CONSTANT VARCHAR2(30) := 'CAMPUS_TRADE_RUNTIME';
    c_runtime_password    CONSTANT VARCHAR2(128) := 'campus_trade_runtime_2026';
    c_readonly_username   CONSTANT VARCHAR2(30) := 'CAMPUS_TRADE_READONLY';
    c_readonly_password   CONSTANT VARCHAR2(128) := 'campus_trade_readonly_2026';
    c_auditor_username    CONSTANT VARCHAR2(30) := 'CAMPUS_TRADE_AUDITOR';
    c_auditor_password    CONSTANT VARCHAR2(128) := 'campus_trade_auditor_2026';
    c_runtime_role        CONSTANT VARCHAR2(30) := 'CAMPUS_TRADE_RUNTIME_ROLE';
    c_readonly_role       CONSTANT VARCHAR2(30) := 'CAMPUS_TRADE_READONLY_ROLE';
    c_audit_role          CONSTANT VARCHAR2(30) := 'CAMPUS_TRADE_AUDIT_ROLE';
    c_data_tablespace     CONSTANT VARCHAR2(30) := 'CAMPUS_TRADE_DATA';
    c_index_tablespace    CONSTANT VARCHAR2(30) := 'CAMPUS_TRADE_IDX';
    c_lob_tablespace      CONSTANT VARCHAR2(30) := 'CAMPUS_TRADE_LOB';
    v_datafile_dir        VARCHAR2(4000);

    PROCEDURE ensure_tablespace(
        p_tablespace_name IN VARCHAR2,
        p_file_name       IN VARCHAR2,
        p_size            IN VARCHAR2
    ) IS
        v_count NUMBER;
    BEGIN
        SELECT COUNT(*)
          INTO v_count
          FROM DBA_TABLESPACES
         WHERE TABLESPACE_NAME = UPPER(p_tablespace_name);

        IF v_count = 0 THEN
            EXECUTE IMMEDIATE
                'CREATE TABLESPACE ' || p_tablespace_name
                || ' DATAFILE ''' || p_file_name || ''''
                || ' SIZE ' || p_size
                || ' AUTOEXTEND ON NEXT 32M MAXSIZE 2G';
        END IF;
    END;

    PROCEDURE ensure_role(
        p_role_name IN VARCHAR2
    ) IS
        v_count NUMBER;
    BEGIN
        SELECT COUNT(*)
          INTO v_count
          FROM DBA_ROLES
         WHERE ROLE = UPPER(p_role_name);

        IF v_count = 0 THEN
            EXECUTE IMMEDIATE 'CREATE ROLE ' || p_role_name;
        END IF;
    END;

    PROCEDURE ensure_login_user(
        p_username           IN VARCHAR2,
        p_password           IN VARCHAR2,
        p_default_tablespace IN VARCHAR2,
        p_grant_resource     IN BOOLEAN
    ) IS
        v_count NUMBER;
    BEGIN
        SELECT COUNT(*)
          INTO v_count
          FROM DBA_USERS
         WHERE USERNAME = UPPER(p_username);

        IF v_count = 0 THEN
            EXECUTE IMMEDIATE
                'CREATE USER ' || p_username
                || ' IDENTIFIED BY "' || p_password || '"'
                || ' DEFAULT TABLESPACE ' || p_default_tablespace
                || ' TEMPORARY TABLESPACE TEMP';
        ELSE
            EXECUTE IMMEDIATE
                'ALTER USER ' || p_username
                || ' IDENTIFIED BY "' || p_password || '"';
            EXECUTE IMMEDIATE
                'ALTER USER ' || p_username
                || ' DEFAULT TABLESPACE ' || p_default_tablespace
                || ' TEMPORARY TABLESPACE TEMP';
        END IF;

        BEGIN
            EXECUTE IMMEDIATE 'REVOKE CONNECT FROM ' || p_username;
        EXCEPTION
            WHEN OTHERS THEN NULL;
        END;

        BEGIN
            EXECUTE IMMEDIATE 'REVOKE RESOURCE FROM ' || p_username;
        EXCEPTION
            WHEN OTHERS THEN NULL;
        END;

        EXECUTE IMMEDIATE 'GRANT CREATE SESSION TO ' || p_username;

        IF p_grant_resource THEN
            EXECUTE IMMEDIATE 'ALTER USER ' || p_username || ' QUOTA UNLIMITED ON ' || c_data_tablespace;
            EXECUTE IMMEDIATE 'ALTER USER ' || p_username || ' QUOTA UNLIMITED ON ' || c_index_tablespace;
            EXECUTE IMMEDIATE 'ALTER USER ' || p_username || ' QUOTA UNLIMITED ON ' || c_lob_tablespace;

            EXECUTE IMMEDIATE 'GRANT CONNECT TO ' || p_username;
            EXECUTE IMMEDIATE 'GRANT RESOURCE TO ' || p_username;
            EXECUTE IMMEDIATE 'GRANT CREATE TABLE TO ' || p_username;
            EXECUTE IMMEDIATE 'GRANT CREATE SEQUENCE TO ' || p_username;
            EXECUTE IMMEDIATE 'GRANT CREATE TRIGGER TO ' || p_username;
            EXECUTE IMMEDIATE 'GRANT CREATE PROCEDURE TO ' || p_username;
            EXECUTE IMMEDIATE 'GRANT CREATE VIEW TO ' || p_username;
            BEGIN
                EXECUTE IMMEDIATE 'GRANT CREATE MATERIALIZED VIEW TO ' || p_username;
                EXECUTE IMMEDIATE 'GRANT CREATE JOB TO ' || p_username;
                EXECUTE IMMEDIATE 'GRANT EXECUTE ON SYS.DBMS_SCHEDULER TO ' || p_username;
                EXECUTE IMMEDIATE 'GRANT EXECUTE ON SYS.DBMS_SNAPSHOT TO ' || p_username;
            EXCEPTION
                WHEN OTHERS THEN
                    DBMS_OUTPUT.PUT_LINE('Advanced Oracle grants skipped for ' || p_username
                        || '. Re-run as SYS if CREATE MATERIALIZED VIEW / CREATE JOB is required. Error=' || SQLERRM);
            END;
        END IF;
    END;

    PROCEDURE grant_role_to_user(
        p_role_name IN VARCHAR2,
        p_username  IN VARCHAR2
    ) IS
    BEGIN
        EXECUTE IMMEDIATE 'GRANT ' || p_role_name || ' TO ' || p_username;
    END;
BEGIN
    SELECT REGEXP_REPLACE(FILE_NAME, '[^\\/]+$', '')
      INTO v_datafile_dir
      FROM (
          SELECT FILE_NAME
            FROM DBA_DATA_FILES
           ORDER BY CASE WHEN TABLESPACE_NAME = 'USERS' THEN 0 ELSE 1 END, FILE_NAME
      )
     WHERE ROWNUM = 1;

    ensure_tablespace(c_data_tablespace, v_datafile_dir || 'CAMPUS_TRADE_DATA01.DBF', '256M');
    ensure_tablespace(c_index_tablespace, v_datafile_dir || 'CAMPUS_TRADE_IDX01.DBF', '128M');
    ensure_tablespace(c_lob_tablespace, v_datafile_dir || 'CAMPUS_TRADE_LOB01.DBF', '256M');
    ensure_role(c_runtime_role);
    ensure_role(c_readonly_role);
    ensure_role(c_audit_role);
    ensure_login_user(c_app_username, c_app_password, c_data_tablespace, TRUE);
    ensure_login_user(c_runtime_username, c_runtime_password, c_data_tablespace, FALSE);
    ensure_login_user(c_readonly_username, c_readonly_password, c_data_tablespace, FALSE);
    ensure_login_user(c_auditor_username, c_auditor_password, c_data_tablespace, FALSE);
    grant_role_to_user(c_runtime_role, c_runtime_username);
    grant_role_to_user(c_readonly_role, c_readonly_username);
    grant_role_to_user(c_audit_role, c_auditor_username);

    DBMS_OUTPUT.PUT_LINE('Created or updated Oracle app user: ' || c_app_username);
    DBMS_OUTPUT.PUT_LINE('Created runtime user: ' || c_runtime_username || ' with role ' || c_runtime_role);
    DBMS_OUTPUT.PUT_LINE('Created readonly user: ' || c_readonly_username || ' with role ' || c_readonly_role);
    DBMS_OUTPUT.PUT_LINE('Created auditor user: ' || c_auditor_username || ' with role ' || c_audit_role);
    DBMS_OUTPUT.PUT_LINE('Data tablespace: ' || c_data_tablespace);
    DBMS_OUTPUT.PUT_LINE('Index tablespace: ' || c_index_tablespace);
    DBMS_OUTPUT.PUT_LINE('LOB tablespace: ' || c_lob_tablespace);
END;
/
