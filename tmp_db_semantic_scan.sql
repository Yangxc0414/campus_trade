set pagesize 500
set linesize 360
set trimspool on
set feedback off
col SRC for a32
col SAMPLE for a120
select 'USER_INFO.USERNAME' as src, count(*) as cnt, min(username) as sample from user_info where regexp_like(username, '(^|_)(api|edge|journey|smoke|qa)(_|$)|apitest|support_smoke', 'i')
union all
select 'PRODUCT.PRODUCT_NAME', count(*), min(product_name) from product where regexp_like(product_name, '(^| )(API|ADMIN|REPORT|WANTED|ORDER|Smoke|Journey|QA|wanted-regression|Frontend Flow|UI Frontend)', 'i')
union all
select 'PRODUCT.DESCRIPTION', count(*), min(substr(description,1,120)) from product where description is not null and regexp_like(description, 'smoke test|frontend publish flow|wanted flow regression|order expire branch|report approve branch|manual offline for test|manual reject for test|api smoke test', 'i')
union all
select 'SYSTEM_NOTICE.TITLE', count(*), min(title) from system_notice where regexp_like(title, 'test|stage|demo|front.*联调', 'i')
union all
select 'SYSTEM_NOTICE.CONTENT', count(*), min(dbms_lob.substr(content,120,1)) from system_notice where regexp_like(dbms_lob.substr(content,4000,1), 'test|demo|inserted into Oracle|联调测试', 'i')
union all
select 'PRODUCT_AUDIT_LOG.COMMENT', count(*), min(substr(comment_text,1,120)) from product_audit_log where comment_text is not null and regexp_like(comment_text, 'test|smoke|api|frontend|wanted', 'i')
union all
select 'ORDER_STATUS_LOG.NOTE', count(*), min(substr(note_text,1,120)) from order_status_log where note_text is not null and regexp_like(note_text, 'test|smoke|api|frontend|wanted', 'i')
union all
select 'CHAT_MSG.TEXT', count(*), min(substr(message_text,1,120)) from chat_message where message_text is not null and regexp_like(message_text, 'test|smoke|api|edge|journey', 'i')
union all
select 'SUPPORT_MSG.TEXT', count(*), min(substr(message_text,1,120)) from support_message where regexp_like(message_text, 'test|smoke|api|edge|journey', 'i');
exit
