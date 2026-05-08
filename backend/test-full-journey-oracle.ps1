$ErrorActionPreference = "Stop"

function Invoke-SqlPlus {
    param(
        [string]$ConnectString,
        [string]$SqlText
    )

    $payload = @"
set pagesize 200
set linesize 260
set long 20000
set longchunksize 20000
$SqlText
exit
"@

    return ($payload | sqlplus -L $ConnectString)
}

Write-Host "== Verify role hierarchy and least privilege =="
$sysChecks = Invoke-SqlPlus "sys/123456@localhost:1521/ORCL as sysdba" @"
col username format a24
col role format a30
col grantee format a30
col granted_role format a30
col owner format a20
col table_name format a30
col privilege format a20

prompt [USERS]
select username, default_tablespace
from dba_users
where username in ('CAMPUS_TRADE_APP','CAMPUS_TRADE_RUNTIME','CAMPUS_TRADE_READONLY','CAMPUS_TRADE_AUDITOR')
order by username;

prompt [ROLES]
select role
from dba_roles
where role in ('CAMPUS_TRADE_RUNTIME_ROLE','CAMPUS_TRADE_READONLY_ROLE','CAMPUS_TRADE_AUDIT_ROLE')
order by role;

prompt [ROLE_GRANTS]
select grantee, granted_role
from dba_role_privs
where grantee in ('CAMPUS_TRADE_RUNTIME','CAMPUS_TRADE_READONLY','CAMPUS_TRADE_AUDITOR')
order by grantee, granted_role;

prompt [OBJECT_PRIVS]
select grantee, owner, table_name, privilege
from dba_tab_privs
where owner='CAMPUS_TRADE_APP'
  and grantee in ('CAMPUS_TRADE_RUNTIME_ROLE','CAMPUS_TRADE_READONLY_ROLE','CAMPUS_TRADE_AUDIT_ROLE')
  and table_name in ('PRODUCT','BUSINESS_AUDIT_LOG','MV_USER_TRADE_SNAPSHOT')
order by grantee, table_name, privilege;
"@
$sysChecks | Write-Host

Write-Host "== Verify audit trigger + CLOB + scheduler/mview =="
$appChecks = Invoke-SqlPlus "campus_trade_app/campus_trade_app_2026@localhost:1521/ORCL" @"
col table_name format a30
col column_name format a30
col tablespace_name format a30
col object_name format a35
col object_type format a20
col status format a12
col trigger_name format a35
col mview_name format a35
col staleness format a15
col compile_state format a15
col job_name format a35
col state format a12

prompt [AUDIT_TABLE]
select table_name from user_tables where table_name='BUSINESS_AUDIT_LOG';
select table_name, column_name, tablespace_name
from user_lobs
where table_name='BUSINESS_AUDIT_LOG'
order by column_name;

prompt [PROC_FUNC_TRIGGER]
select object_name, object_type, status
from user_objects
where object_name in ('WRITE_BUSINESS_AUDIT_LOG','FN_AUDIT_ESCAPE')
order by object_name;
select trigger_name, status
from user_triggers
where trigger_name in ('TRG_AUDIT_USER_INFO','TRG_AUDIT_PRODUCT','TRG_AUDIT_ORDERS','TRG_AUDIT_SYSTEM_NOTICE','TRG_BUSINESS_AUDIT_LOG_ID')
order by trigger_name;

prompt [MVIEW_JOB]
select mview_name, staleness, compile_state
from user_mviews
where mview_name='MV_USER_TRADE_SNAPSHOT';
select job_name, state, enabled
from user_scheduler_jobs
where job_name='JOB_REFRESH_TRADE_SNAPSHOT';

prompt [AUDIT_DML_TEST]
insert into system_notice(notice_id,title,content,notice_type,notice_status,pinned,created_time,updated_time,created_by)
values (
  notice_seq.nextval,
  'STAGE_TEST_NOTICE_' || to_char(systimestamp, 'yyyymmddhh24missff3'),
  'FIRST_CONTENT_FOR_AUDIT_CLOB',
  'NOTICE',
  'INACTIVE',
  0,
  systimestamp,
  systimestamp,
  (select user_id from user_info where username='admin')
);
commit;

update system_notice
set content='SECOND_CONTENT_FOR_AUDIT_CLOB_'||to_char(systimestamp,'yyyymmddhh24missff3')
where notice_id = (
  select max(notice_id)
  from system_notice
  where title like 'STAGE_TEST_NOTICE_%'
);
commit;

select entity_type, action_type, dbms_lob.getlength(old_data) as old_len, dbms_lob.getlength(new_data) as new_len
from (
  select entity_type, action_type, old_data, new_data, audit_id
  from business_audit_log
  where entity_type='SYSTEM_NOTICE'
  order by audit_id desc
)
where rownum <= 3;

delete from system_notice
where title like 'STAGE_TEST_NOTICE_%';
commit;

prompt [REFRESH_TEST]
begin refresh_user_trade_snapshot; end;
/
select count(1) as snapshot_rows from mv_user_trade_snapshot;

begin dbms_scheduler.run_job('JOB_REFRESH_TRADE_SNAPSHOT', true); end;
/
select status, job_name
from (
  select status, job_name, log_date
  from user_scheduler_job_run_details
  where job_name='JOB_REFRESH_TRADE_SNAPSHOT'
  order by log_date desc
)
where rownum=1;
"@
$appChecks | Write-Host

Write-Host "== Verify least privilege behavior (runtime/readonly/auditor) =="
$leastPrivilegeChecks = Invoke-SqlPlus "/nolog" @"
prompt [RUNTIME_ALLOWED]
conn campus_trade_runtime/campus_trade_runtime_2026@localhost:1521/ORCL
select count(1) as product_rows from campus_trade_app.product;
update campus_trade_app.product
set audit_comment = audit_comment
where product_id = (select min(product_id) from campus_trade_app.product);
rollback;

prompt [READONLY_FORBIDDEN_UPDATE]
conn campus_trade_readonly/campus_trade_readonly_2026@localhost:1521/ORCL
select count(1) as product_rows from campus_trade_app.product;
select count(1) as mv_rows from campus_trade_app.mv_user_trade_snapshot;
update campus_trade_app.product
set audit_comment = audit_comment
where product_id = (select min(product_id) from campus_trade_app.product);
rollback;

prompt [AUDITOR_SCOPE]
conn campus_trade_auditor/campus_trade_auditor_2026@localhost:1521/ORCL
select count(1) as audit_rows from campus_trade_app.business_audit_log;
select count(1) as product_rows from campus_trade_app.product;
"@
$leastPrivilegeChecks | Write-Host

Write-Host "All checks finished."
