set pagesize 500
set linesize 320
set trimspool on
set feedback off
col SRC for a32
col SAMPLE for a110
select 'USER_INFO.USERNAME' as src, count(*) as CNT, min(username) as sample from user_info where instr(username, '?') > 0
union all
select 'CATEGORY.CATEGORY_NAME', count(*), min(category_name) from category where instr(category_name, '?') > 0
union all
select 'PRODUCT.PRODUCT_NAME', count(*), min(product_name) from product where instr(product_name, '?') > 0
union all
select 'PRODUCT.DESCRIPTION', count(*), min(substr(description,1,100)) from product where instr(description, '?') > 0
union all
select 'PRODUCT.AUDIT_COMMENT', count(*), min(audit_comment) from product where instr(audit_comment, '?') > 0
union all
select 'REPORT.REASON', count(*), min(substr(reason,1,100)) from report where instr(reason, '?') > 0
union all
select 'REPORT.PROCESSED_NOTE', count(*), min(substr(processed_note,1,100)) from report where processed_note is not null and instr(processed_note, '?') > 0
union all
select 'SYSTEM_NOTICE.TITLE', count(*), min(title) from system_notice where instr(title, '?') > 0
union all
select 'SYSTEM_NOTICE.CONTENT', count(*), min(dbms_lob.substr(content,100,1)) from system_notice where dbms_lob.instr(content, '?') > 0
union all
select 'CHAT_CONV.PREVIEW', count(*), min(last_message_preview) from chat_conversation where last_message_preview is not null and instr(last_message_preview, '?') > 0
union all
select 'CHAT_MSG.TEXT', count(*), min(substr(message_text,1,100)) from chat_message where message_text is not null and instr(message_text, '?') > 0
union all
select 'CHAT_MSG.SHARE_NAME', count(*), min(share_product_name) from chat_message where share_product_name is not null and instr(share_product_name, '?') > 0
union all
select 'CHAT_MSG.SHARE_CATEGORY', count(*), min(share_category_name) from chat_message where share_category_name is not null and instr(share_category_name, '?') > 0
union all
select 'SUPPORT_CONV.PREVIEW', count(*), min(last_message_preview) from support_conversation where last_message_preview is not null and instr(last_message_preview, '?') > 0
union all
select 'SUPPORT_MSG.TEXT', count(*), min(substr(message_text,1,100)) from support_message where instr(message_text, '?') > 0
union all
select 'USER_NOTIFICATION.TITLE', count(*), min(title) from user_notification where instr(title, '?') > 0
union all
select 'USER_NOTIFICATION.CONTENT', count(*), min(substr(content,1,100)) from user_notification where instr(content, '?') > 0
union all
select 'PRODUCT_AUDIT_LOG.COMMENT', count(*), min(substr(comment_text,1,100)) from product_audit_log where comment_text is not null and instr(comment_text, '?') > 0
union all
select 'ORDER_STATUS_LOG.NOTE', count(*), min(substr(note_text,1,100)) from order_status_log where note_text is not null and instr(note_text, '?') > 0;
exit
