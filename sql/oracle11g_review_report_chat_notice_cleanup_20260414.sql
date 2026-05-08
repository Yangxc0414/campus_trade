PROMPT Normalizing remaining review, report, chat, and notice text to Chinese...

BEGIN
    UPDATE REVIEW
       SET COMMENT_TEXT = '台灯亮度稳定，和描述基本一致。'
     WHERE COMMENT_TEXT = 'Lamp is stable and exactly as described.';

    UPDATE REVIEW
       SET COMMENT_TEXT = '鼠标手感不错，点击基本没有噪音。'
     WHERE COMMENT_TEXT = 'Mouse feels great and works quietly.';

    UPDATE REVIEW
       SET COMMENT_TEXT = '音质清晰，续航表现也比较稳定。'
     WHERE COMMENT_TEXT = 'Sound is clear and battery life is solid.';

    UPDATE REPORT
       SET REASON = '商品描述和实际成色可能不完全一致，建议进一步核实。'
     WHERE REASON = 'Item description may not fully match the actual condition. Please verify.';

    UPDATE REPORT
       SET REASON = '商品图片与描述中的成色说明存在不一致。'
     WHERE REASON = 'Listing photos were inconsistent with the stated condition.';

    UPDATE REPORT
       SET PROCESSED_NOTE = '问题属实，商品已下架并通知卖家整改。'
     WHERE PROCESSED_NOTE = 'Issue confirmed and item taken offline for correction.';

    UPDATE CHAT_MESSAGE
       SET MESSAGE_TEXT = '你好，这个烧水壶现在还在吗？'
     WHERE MESSAGE_TEXT = 'Hi, is this kettle still available?';

    UPDATE CHAT_MESSAGE
       SET MESSAGE_TEXT = '在的，功能正常，今晚可以在宿舍楼下当面看。'
     WHERE MESSAGE_TEXT = 'Yes, it works well. We can meet under the dorm building tonight.';

    UPDATE CHAT_MESSAGE
       SET MESSAGE_TEXT = '你好，这本教材还在吗？价格还能再便宜一点吗？'
     WHERE MESSAGE_TEXT = 'Hi, is this book still available? Could you lower the price a bit?';

    UPDATE CHAT_MESSAGE
       SET MESSAGE_TEXT = '你好，这个烧水壶现在还在吗？今晚方便当面看看吗？'
     WHERE MESSAGE_TEXT = 'Hi, is this kettle still available? Can I inspect it tonight?';

    UPDATE CHAT_MESSAGE
       SET MESSAGE_TEXT = '在的，功能正常，今晚七点后可以在宿舍楼下看。'
     WHERE MESSAGE_TEXT = 'Yes. It works well. We can meet near the dorm lobby after 7 pm.';

    UPDATE CHAT_MESSAGE
       SET MESSAGE_TEXT = '这套笔记可以帮我留到明天下午吗？'
     WHERE MESSAGE_TEXT = 'Can you keep this set of notes until tomorrow afternoon?';

    UPDATE CHAT_MESSAGE
       SET MESSAGE_TEXT = '这盏台灯会不会闪烁？三档亮度现在都正常吗？'
     WHERE MESSAGE_TEXT = 'Has the lamp ever flickered, or is the light still stable?';

    UPDATE CHAT_MESSAGE
       SET MESSAGE_TEXT = '灯光很稳定，三档亮度目前都可以正常使用。'
     WHERE MESSAGE_TEXT = 'The light is stable and all three brightness modes still work.';

    UPDATE CHAT_MESSAGE
       SET SHARE_PRODUCT_NAME = '不锈钢烧水壶'
     WHERE SHARE_PRODUCT_NAME = 'Stainless Kettle';

    UPDATE CHAT_MESSAGE
       SET SHARE_PRODUCT_NAME = '二手 Python 入门教材'
     WHERE SHARE_PRODUCT_NAME = 'Python Crash Course Used';

    UPDATE CHAT_MESSAGE
       SET SHARE_PRODUCT_NAME = '数据结构复习笔记'
     WHERE SHARE_PRODUCT_NAME = 'Data Structures Notes';

    UPDATE CHAT_MESSAGE
       SET SHARE_PRODUCT_NAME = '宿舍三档护眼台灯'
     WHERE SHARE_PRODUCT_NAME = 'Desk Lamp for Dorm';

    UPDATE CHAT_CONVERSATION
       SET LAST_MESSAGE_PREVIEW = '你好，这个烧水壶现在还在吗？'
     WHERE LAST_MESSAGE_PREVIEW = 'Hi, is this kettle still available?';

    UPDATE CHAT_CONVERSATION
       SET LAST_MESSAGE_PREVIEW = '在的，功能正常，今晚可以在宿舍楼下当面看。'
     WHERE LAST_MESSAGE_PREVIEW = 'Yes, it works well. We can meet under the dorm building tonight.';

    UPDATE CHAT_CONVERSATION
       SET LAST_MESSAGE_PREVIEW = '你好，这本教材还在吗？价格还能再便宜一点吗？'
     WHERE LAST_MESSAGE_PREVIEW = 'Hi, is this book still available? Could you lower the price a bit?';

    UPDATE CHAT_CONVERSATION
       SET LAST_MESSAGE_PREVIEW = '你好，这个烧水壶现在还在吗？今晚方便当面看看吗？'
     WHERE LAST_MESSAGE_PREVIEW = 'Hi, is this kettle still available? Can I inspect it tonight?';

    UPDATE CHAT_CONVERSATION
       SET LAST_MESSAGE_PREVIEW = '在的，功能正常，今晚七点后可以在宿舍楼下看。'
     WHERE LAST_MESSAGE_PREVIEW = 'Yes. It works well. We can meet near the dorm lobby after 7 pm.';

    UPDATE CHAT_CONVERSATION
       SET LAST_MESSAGE_PREVIEW = '这套笔记可以帮我留到明天下午吗？'
     WHERE LAST_MESSAGE_PREVIEW = 'Can you keep this set of notes until tomorrow afternoon?';

    UPDATE CHAT_CONVERSATION
       SET LAST_MESSAGE_PREVIEW = '这盏台灯会不会闪烁？三档亮度现在都正常吗？'
     WHERE LAST_MESSAGE_PREVIEW = 'Has the lamp ever flickered, or is the light still stable?';

    UPDATE CHAT_CONVERSATION
       SET LAST_MESSAGE_PREVIEW = '灯光很稳定，三档亮度目前都可以正常使用。'
     WHERE LAST_MESSAGE_PREVIEW = 'The light is stable and all three brightness modes still work.';

    UPDATE SYSTEM_NOTICE
       SET TITLE = '校园集市测试账号'
     WHERE TITLE = 'Campus trade test accounts';

    UPDATE SYSTEM_NOTICE
       SET CONTENT = '管理员端可使用 admin/123456 登录；普通流程可使用 student/123456、seller_books/123456、buyer_alice/123456 和 buyer_bob/123456 进行体验。'
     WHERE DBMS_LOB.SUBSTR(CONTENT, 4000, 1) = 'Use admin/123456 for the admin console. Use student/123456, seller_books/123456, buyer_alice/123456 and buyer_bob/123456 to test different user flows.';

    UPDATE SYSTEM_NOTICE
       SET TITLE = '演示数据已加载'
     WHERE TITLE = 'Fresh demo data loaded';

    UPDATE SYSTEM_NOTICE
       SET CONTENT = '商品、订单、评价、举报和订单日志演示数据已写入 Oracle 11g，现在可以直接体验筛选、商品详情、订单状态流转和管理员统计功能。'
     WHERE DBMS_LOB.SUBSTR(CONTENT, 4000, 1) = 'Products, orders, reviews, reports and order logs were inserted into Oracle 11g. You can now test filters, product details, order state changes and admin statistics directly.';

    COMMIT;
END;
/

PROMPT Review/report/chat/notice cleanup finished.
