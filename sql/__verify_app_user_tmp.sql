set heading off
set feedback off
set pagesize 0
select user from dual;
select count(*) from user_objects where object_name = 'FN_PRODUCT_AVAILABLE_QTY' and object_type = 'FUNCTION';
select count(*) from user_tables where table_name = 'PRODUCT';
exit
