set pagesize 50
set linesize 220
set trimspool on
set feedback off
select notice_id, title from system_notice where notice_status='ACTIVE' order by notice_id;
exit
