set pagesize 200
set linesize 280
set trimspool on
set feedback off
col TITLE for a40
col CONTENT for a100
select notice_id, title, content, pinned, notice_status from system_notice where notice_id in (1,3,5) order by notice_id;
exit
