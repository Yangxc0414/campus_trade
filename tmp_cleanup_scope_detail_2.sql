set pagesize 400
set linesize 360
set trimspool on
set feedback off
col MESSAGE_TEXT for a120
col SHARE_PRODUCT_NAME for a50
col LAST_MESSAGE_PREVIEW for a120
select conversation_id, product_id, buyer_id, seller_id, last_message_type, last_message_preview from chat_conversation order by conversation_id;
select message_id, conversation_id, sender_id, message_type, message_text, share_product_name from chat_message where conversation_id in (3,4,5,6,10,11,12) order by message_id;
select conversation_id, user_id, last_message_preview from support_conversation order by conversation_id;
select message_id, conversation_id, sender_id, message_text from support_message order by message_id;
exit
