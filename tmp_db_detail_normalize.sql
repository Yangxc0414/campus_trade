set pagesize 200
set linesize 360
set trimspool on
set feedback off
col PRODUCT_NAME for a40
col DESCRIPTION for a90
col CATEGORY_NAME for a22
col USERNAME for a26
select p.product_id, p.product_name, p.description, p.listing_type, p.status, c.category_name, u.username
  from product p
  join category c on c.category_id = p.category_id
  join user_info u on u.user_id = p.seller_id
 where p.product_id in (1,2,15,16,18,19,20,21,22,24,25,26,30,31,32,33)
 order by p.product_id;

col CONTENT for a100
select notice_id, title, content, notice_status from system_notice where notice_id in (2,9,10,11) order by notice_id;
exit
