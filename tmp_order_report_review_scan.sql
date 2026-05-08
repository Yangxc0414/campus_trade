set pagesize 200
set linesize 360
set trimspool on
set feedback off
col ORDER_REMARK for a120
col REASON for a120
col COMMENT_TEXT for a120
select order_id, buyer_id, order_status, order_remark from orders where order_remark is not null and (instr(order_remark, '?') > 0 or regexp_like(order_remark, 'smoke|api|test|journey|edge|wanted|0323|5716|frontend', 'i')) order by order_id;
select report_id, reporter_id, status, reason, processed_note from report where instr(reason, '?') > 0 or (processed_note is not null and instr(processed_note, '?') > 0) or regexp_like(reason, 'smoke|api|test|journey|edge|wanted|0323|5716|frontend', 'i') or regexp_like(nvl(processed_note,' '), 'smoke|api|test|journey|edge|wanted|0323|5716|frontend', 'i') order by report_id;
select review_id, user_id, product_id, comment_text from review where comment_text is not null and (instr(comment_text, '?') > 0 or regexp_like(comment_text, 'smoke|api|test|journey|edge|wanted|0323|5716|frontend', 'i')) order by review_id;
exit
