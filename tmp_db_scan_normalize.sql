set pagesize 200
set linesize 320
set trimspool on
set feedback off
col USERNAME for a36
select user_id, username, role from user_info where instr(username, '?') > 0 or regexp_like(username, '^(api|edge|journey|smoke|qa|support_).*', 'i') order by user_id;

col PRODUCT_NAME for a70
select product_id, product_name, status from product where instr(product_name, '?') > 0 or regexp_like(product_name, '^(API|ADMIN|REPORT|WANTED|ORDER|Smoke|Journey|QA|wanted-regression|support-|edge|smoke).*', 'i') order by product_id;

col CATEGORY_NAME for a40
select category_id, category_name from category where instr(category_name, '?') > 0 or regexp_like(category_name, '0323|5716|edge|api|smoke|journey', 'i') order by category_id;

col TITLE for a50
select notice_id, title, notice_status from system_notice where instr(title, '?') > 0 or regexp_like(title, 'STAGE|TEST|0323|api|edge|smoke|journey', 'i') order by notice_id;
exit
