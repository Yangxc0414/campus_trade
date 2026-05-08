set pagesize 300
set linesize 360
set trimspool on
set feedback off
col PRODUCT_NAME for a40
col ORDER_REMARK for a120
col REASON for a120
col PROCESSED_NOTE for a120
col COMMENT_TEXT for a120
select product_id, product_name from product where product_id in (15,16,18,19,20,21,22,24,25,26,30,31,32,33) order by product_id;
select order_id, buyer_id, order_status, order_remark from orders where order_id in (7,8,9,10,13,18,19) order by order_id;
select report_id, reporter_id, status, reason, processed_note from report where report_id in (3,4,5) order by report_id;
select review_id, user_id, product_id, comment_text from review where review_id in (4,5,7) order by review_id;
exit
