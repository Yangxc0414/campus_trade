set pagesize 200
set linesize 280
set trimspool on
set feedback off
col USERNAME for a36
col EMAIL for a36
select user_id, username, email, role from user_info where user_id in (7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,28,30,31,32,33,34,35,36) order by user_id;
exit
