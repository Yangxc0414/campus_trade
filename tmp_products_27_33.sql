set pagesize 200
set linesize 320
set trimspool on
set feedback off
col PRODUCT_NAME for a40
select product_id, seller_id, category_id, listing_type, status, product_name, audit_comment from product where product_id between 27 and 33 order by product_id;
exit
