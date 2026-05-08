set pagesize 500
set linesize 360
set trimspool on
set feedback off
col TITLE for a40
col CONTENT for a130
select notification_id, user_id, title, content from user_notification order by notification_id;
exit
