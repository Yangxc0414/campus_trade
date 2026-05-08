set pagesize 200
set linesize 260
set trimspool on
set feedback off
col TITLE for a40
col CONTENT for a80
select notice_id, title, pinned, notice_status from system_notice order by notice_id;
exit
