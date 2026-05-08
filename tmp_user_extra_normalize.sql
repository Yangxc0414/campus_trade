set pagesize 50
set linesize 220
set trimspool on
set feedback off
col USERNAME for a30
col EMAIL for a36
select user_id, username, email from user_info where user_id in (27,29) order by user_id;
exit
