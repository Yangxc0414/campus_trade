SET DEFINE OFF;

DECLARE
    PROCEDURE rewrite_user(
        p_user_id    NUMBER,
        p_username   VARCHAR2,
        p_email      VARCHAR2,
        p_phone      VARCHAR2
    ) IS
    BEGIN
        UPDATE USER_INFO
           SET USERNAME = p_username,
               EMAIL = p_email,
               PHONE = p_phone
         WHERE USER_ID = p_user_id;
    END;
BEGIN
    rewrite_user(3,  '许书宁',                 'xu.shuning@campus.local',             '13600000001');
    rewrite_user(4,  '周竞川',                 'zhou.jingchuan@campus.local',         '13600000002');
    rewrite_user(5,  '林沐晴',                 'lin.muqing@campus.local',             '13600000003');
    rewrite_user(6,  '何子墨',                 'he.zimo@campus.local',                '13600000004');
    rewrite_user(7,  '陈书禾',                 'chen.shuhe@campus.local',             '13903231420');
    rewrite_user(8,  '夏知书',                 'xia.zhishu@campus.local',             '13803231420');
    rewrite_user(9,  '顾泽川',                 'gu.zechuan@campus.local',             '13700009141');
    rewrite_user(10, '于晓雨',                 'yu.xiaoyu@campus.local',              '13700009142');
    rewrite_user(11, '乔小桥',                 'qiao.xiaoqiao@campus.local',          '13700009144');
    rewrite_user(12, '林川',                   'lin.chuan@campus.local',              '13800006566');
    rewrite_user(13, '陆安宁',                 'lu.anning@campus.local',              '13900006566');
    rewrite_user(14, '徐远舟',                 'xu.yuanzhou@campus.local',            '13800003089');
    rewrite_user(15, '宋知远',                 'song.zhiyuan@campus.local',           '13900003089');
    rewrite_user(16, '陈屹',                   'chen.yi@campus.local',                '13800006299');
    rewrite_user(17, '安以宁',                 'an.yining@campus.local',              '13900006299');
    rewrite_user(18, '沈舟',                   'shen.zhou@campus.local',              '13800005716');
    rewrite_user(19, '周书航',                 'zhou.shuhang@campus.local',           '13900005716');
    rewrite_user(20, '顾言',                   'gu.yan@campus.local',                 '13600007632');
    rewrite_user(21, '梁语安',                 'liang.yuanan@campus.local',           '13700007632');
    rewrite_user(22, '宋清禾',                 'song.qinghe@campus.local',            '13600002272');
    rewrite_user(23, '乔清妍',                 'qiao.qingyan@campus.local',           '13700002272');
    rewrite_user(24, '程野',                   'cheng.ye@campus.local',               '13600003599');
    rewrite_user(25, '叶知秋',                 'ye.zhiqiu@campus.local',              '13700003599');
    rewrite_user(26, '顾辰',                   'gu.chen@campus.local',                '13800138001');
    rewrite_user(27, '陈果',                   'chen.guo@campus.local',               '13800138002');
    rewrite_user(28, '张文博',                 'zhang.wenbo@campus.local',            '13812345678');
    rewrite_user(29, '李沐然',                 'li.muran@campus.local',               '13800138029');
    rewrite_user(30, '赵辰',                   'zhao.chen@campus.local',              '13900003231');
    rewrite_user(31, '林月',                   'lin.yue@campus.local',                '13911010031');
    rewrite_user(32, '周禾',                   'zhou.he@campus.local',                '13911010032');
    rewrite_user(33, '归档-客服联调用户甲',    'archive.support.a@campus.local',      '13921010033');
    rewrite_user(34, '归档-预留测试用户甲',    'archive.reserve.a@campus.local',      '13921010034');
    rewrite_user(35, '归档-客服联调用户乙',    'archive.support.b@campus.local',      '13921010035');
    rewrite_user(37, '归档-人工客服联调用户',  'archive.manual.support@campus.local', '13921010037');
    rewrite_user(38, '归档-AI客服联调用户',    'archive.ai.support@campus.local',     '13921010038');
    rewrite_user(39, '归档-重复下单联调用户甲','archive.double.order.a@campus.local','13921010039');
    rewrite_user(40, '归档-订单调试联调用户',  'archive.order.debug@campus.local',    '13921010040');
    rewrite_user(41, '归档-重复下单联调用户乙','archive.double.order.b@campus.local','13921010041');
    rewrite_user(42, '归档-重复下单联调用户丙','archive.double.order.c@campus.local','13921010042');

    COMMIT;
END;
/

