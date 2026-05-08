set pagesize 200
set linesize 240
set trimspool on
set feedback off
col PRODUCT_NAME for a38
col AUDIT_COMMENT for a70
select product_id, product_name, audit_comment from product where product_id in (1,2,15,16,18,19,20,21,22,24,25,26,30,31,32,33) order by product_id;
exit
