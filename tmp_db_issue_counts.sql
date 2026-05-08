set pagesize 100
set linesize 240
set trimspool on
set feedback off
col ITEM for a32
select 'support_message_garbled' as item, count(*) as cnt from support_message where instr(message_text, '?') > 0
union all
select 'support_preview_test', count(*) from support_conversation where regexp_like(nvl(last_message_preview,' '), 'support smoke|test', 'i')
union all
select 'user_notification_testdata', count(*) from user_notification where regexp_like(title, 'Smoke|API|Journey|Wanted|ORDER EXPIRE|UI Frontend|wanted-regression|0323|5716', 'i') or regexp_like(content, 'Smoke|API|Journey|Wanted|ORDER EXPIRE|UI Frontend|wanted-regression|0323|5716', 'i')
union all
select 'chat_message_testdata', count(*) from chat_message where regexp_like(nvl(message_text,' '), 'API|smoke|frontend|wanted|test|0323|5716', 'i') or regexp_like(nvl(share_product_name,' '), 'API|smoke|frontend|wanted|test|0323|5716', 'i')
union all
select 'product_audit_log_testdata', count(*) from product_audit_log where regexp_like(nvl(comment_text,' '), 'API|smoke|frontend|wanted|test|0323|5716', 'i')
union all
select 'orders_remark_testdata', count(*) from orders where regexp_like(nvl(order_remark,' '), 'smoke|api|test|journey|edge|wanted|0323|5716|frontend', 'i')
union all
select 'report_testdata', count(*) from report where regexp_like(reason, 'smoke|api|test|journey|edge|wanted|0323|5716|frontend', 'i') or regexp_like(nvl(processed_note,' '), 'smoke|api|test|journey|edge|wanted|0323|5716|frontend', 'i')
union all
select 'review_testdata', count(*) from review where regexp_like(nvl(comment_text,' '), 'smoke|api|test|journey|edge|wanted|0323|5716|frontend', 'i')
union all
select 'active_notice_teststyle', count(*) from system_notice where notice_status = 'ACTIVE' and regexp_like(title, 'demo|????', 'i');
exit
