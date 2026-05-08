set pagesize 200
set linesize 320
set trimspool on
set feedback off
col PRODUCT_NAME for a38
select product_id, product_name, price, total_quantity, sold_quantity, reserved_quantity, listing_type, status, category_id
  from product
 where product_id in (1,2,15,16,18,19,20,21,22,24,25,26,30,31,32,33)
 order by product_id;
exit
