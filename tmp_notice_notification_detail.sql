set pagesize 200
set linesize 360
set trimspool on
set feedback off
col TITLE for a50
col CONTENT for a120
select notice_id, title, notice_status, pinned from system_notice order by notice_id;
select notification_id, user_id, title, content from user_notification where regexp_like(content, 'Smoke|API|Journey|Wanted|support smoke|0323|5716', 'i') or regexp_like(title, 'Smoke|API|Journey|Wanted|support smoke|0323|5716', 'i') order by notification_id;
exit
