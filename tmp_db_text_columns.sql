set pagesize 500
set linesize 260
set trimspool on
set feedback off
col TABLE_NAME for a28
col COLUMN_NAME for a28
select table_name, column_name
  from user_tab_columns
 where data_type in ('VARCHAR2', 'CLOB', 'CHAR', 'NVARCHAR2', 'NCHAR')
   and table_name in ('USER_INFO','CATEGORY','PRODUCT','ORDERS','REVIEW','REPORT','SYSTEM_NOTICE','PRODUCT_AUDIT_LOG','ORDER_STATUS_LOG','CHAT_CONVERSATION','CHAT_MESSAGE','SUPPORT_CONVERSATION','SUPPORT_MESSAGE','USER_NOTIFICATION')
 order by table_name, column_id;
exit
