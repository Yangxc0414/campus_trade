set pagesize 200
set linesize 360
set trimspool on
set feedback off
col PRODUCT_NAME for a40
col COMMENT_TEXT for a120
col MESSAGE_TEXT for a120
col SHARE_PRODUCT_NAME for a50
select log_id, product_id, action_type, comment_text from product_audit_log where regexp_like(comment_text, 'API|smoke|frontend|wanted|test|0323|5716', 'i') order by log_id;
select message_id, conversation_id, message_type, message_text, share_product_name from chat_message where regexp_like(nvl(message_text,' '), 'API|smoke|frontend|wanted|test|0323|5716', 'i') or regexp_like(nvl(share_product_name,' '), 'API|smoke|frontend|wanted|test|0323|5716', 'i') order by message_id;
exit
