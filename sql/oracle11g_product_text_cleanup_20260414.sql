PROMPT Normalizing demo product names, descriptions, and audit remarks to Chinese...

DECLARE
    PROCEDURE sync_product_text(
        p_old_name          IN VARCHAR2,
        p_new_name          IN VARCHAR2,
        p_new_description   IN VARCHAR2,
        p_new_audit_comment IN VARCHAR2
    ) IS
    BEGIN
        UPDATE PRODUCT
           SET PRODUCT_NAME   = p_new_name,
               DESCRIPTION    = p_new_description,
               AUDIT_COMMENT  = p_new_audit_comment
         WHERE PRODUCT_NAME IN (p_old_name, p_new_name);
    END;

    PROCEDURE sync_product_log_comments(
        p_product_name   IN VARCHAR2,
        p_create_comment IN VARCHAR2,
        p_audit_comment  IN VARCHAR2,
        p_order_comment  IN VARCHAR2,
        p_cancel_comment IN VARCHAR2,
        p_finish_comment IN VARCHAR2,
        p_report_comment IN VARCHAR2
    ) IS
    BEGIN
        UPDATE PRODUCT_AUDIT_LOG
           SET COMMENT_TEXT = p_create_comment
         WHERE ACTION_TYPE = 'CREATE'
           AND PRODUCT_ID IN (SELECT PRODUCT_ID FROM PRODUCT WHERE PRODUCT_NAME = p_product_name);

        UPDATE PRODUCT_AUDIT_LOG
           SET COMMENT_TEXT = p_audit_comment
         WHERE ACTION_TYPE = 'AUDIT'
           AND PRODUCT_ID IN (SELECT PRODUCT_ID FROM PRODUCT WHERE PRODUCT_NAME = p_product_name);

        IF p_order_comment IS NOT NULL THEN
            UPDATE PRODUCT_AUDIT_LOG
               SET COMMENT_TEXT = p_order_comment
             WHERE ACTION_TYPE = 'ORDER_CREATED'
               AND PRODUCT_ID IN (SELECT PRODUCT_ID FROM PRODUCT WHERE PRODUCT_NAME = p_product_name);
        END IF;

        IF p_cancel_comment IS NOT NULL THEN
            UPDATE PRODUCT_AUDIT_LOG
               SET COMMENT_TEXT = p_cancel_comment
             WHERE ACTION_TYPE = 'ORDER_CANCELLED'
               AND PRODUCT_ID IN (SELECT PRODUCT_ID FROM PRODUCT WHERE PRODUCT_NAME = p_product_name);
        END IF;

        IF p_finish_comment IS NOT NULL THEN
            UPDATE PRODUCT_AUDIT_LOG
               SET COMMENT_TEXT = p_finish_comment
             WHERE ACTION_TYPE = 'ORDER_COMPLETED'
               AND PRODUCT_ID IN (SELECT PRODUCT_ID FROM PRODUCT WHERE PRODUCT_NAME = p_product_name);
        END IF;

        IF p_report_comment IS NOT NULL THEN
            UPDATE PRODUCT_AUDIT_LOG
               SET COMMENT_TEXT = p_report_comment
             WHERE ACTION_TYPE = 'REPORT_APPROVED'
               AND PRODUCT_ID IN (SELECT PRODUCT_ID FROM PRODUCT WHERE PRODUCT_NAME = p_product_name);
        END IF;
    END;
BEGIN
    sync_product_text('Python Crash Course Used', '二手 Python 入门教材', '书页整体整洁，重点章节有少量划线，适合期末复习和入门自学。', '审核通过，已上架。');
    sync_product_log_comments('二手 Python 入门教材', '卖家已提交商品，等待审核。', '审核通过，已上架。', '订单创建后已锁定库存。', '订单取消，已释放锁定库存。', NULL, NULL);

    sync_product_text('Desk Lamp for Dorm', '宿舍三档护眼台灯', '三档亮度可调，底座稳固，适合晚自习和宿舍床头使用。', '订单已完成。');
    sync_product_log_comments('宿舍三档护眼台灯', '卖家已提交商品，等待审核。', '审核通过，已上架。', '订单创建后已锁定库存。', NULL, '交易完成，单件商品已售出。', NULL);

    sync_product_text('Logitech Silent Mouse', '罗技静音无线鼠标', '按键声音轻，连接稳定，日常上课和图书馆使用都很方便。', '订单已完成。');
    sync_product_log_comments('罗技静音无线鼠标', '卖家已提交商品，等待审核。', '审核通过，已上架。', '订单创建后已锁定库存。', NULL, '交易完成，单件商品已售出。', NULL);

    sync_product_text('Dorm Warm Jacket', '加厚保暖棉服外套', 'L 码，冬天穿着保暖性不错，整体成色正常，没有明显破损。', '订单已支付，等待买家确认。');
    sync_product_log_comments('加厚保暖棉服外套', '卖家已提交商品，等待审核。', '审核通过，已上架。', '订单创建后已锁定库存。', NULL, NULL, NULL);

    sync_product_text('Xiaomi Power Bank 10000', '小米 10000mAh 充电宝', '电池健康度正常，双口输出可用，日常给手机和平板补电没有问题。', '订单已创建，等待买家付款。');
    sync_product_log_comments('小米 10000mAh 充电宝', '卖家已提交商品，等待审核。', '审核通过，已上架。', '订单创建后已锁定库存。', NULL, NULL, NULL);

    sync_product_text('Foldable Storage Box', '可折叠宿舍收纳箱', '适合搬宿舍和日常收纳衣物杂物，不用时可以折叠收起。', '举报核实通过，商品已下架。');
    sync_product_log_comments('可折叠宿舍收纳箱', '卖家已提交商品，等待审核。', '审核通过，已上架。', NULL, NULL, NULL, '举报通过，商品已下架处理。');

    sync_product_text('Camera Tripod Kit', '相机三脚架套装', '支撑稳定，适合社团活动拍摄和日常户外取景，目前等待管理员审核。', '等待管理员审核。');
    sync_product_log_comments('相机三脚架套装', '等待管理员审核。', NULL, NULL, NULL, NULL, NULL);

    sync_product_text('Mini Rice Cooker', '迷你宿舍电饭煲', '体积小巧，适合宿舍简单做饭，煮粥和热饭都比较方便。', '审核通过，已上架。');
    sync_product_log_comments('迷你宿舍电饭煲', '卖家已提交商品，等待审核。', '审核通过，已上架。', NULL, NULL, NULL, NULL);

    sync_product_text('Data Structures Notes', '数据结构复习笔记', '按章节整理了重点和常考题，适合平时复习和考前快速回顾。', '审核通过，已上架。');
    sync_product_log_comments('数据结构复习笔记', '卖家已提交商品，等待审核。', '审核通过，已上架。', NULL, NULL, NULL, NULL);

    sync_product_text('Stainless Kettle', '不锈钢烧水壶', '加热速度快，放在公共茶水间或宿舍使用都比较顺手。', '审核通过，已上架。');
    sync_product_log_comments('不锈钢烧水壶', '卖家已提交商品，等待审核。', '审核通过，已上架。', NULL, NULL, NULL, NULL);

    sync_product_text('Old Lab Coat', '旧实验服', '尺码和细节照片说明还不够完整，补充后更适合再次提交审核。', '信息不完整，审核未通过。');
    sync_product_log_comments('旧实验服', '卖家已提交商品，等待审核。', '信息不完整，审核未通过。', NULL, NULL, NULL, NULL);

    sync_product_text('Bluetooth Speaker Mini', '迷你蓝牙音箱', '体积小巧，声音清晰，日常听歌和宿舍使用的续航表现都不错。', '订单已完成。');
    sync_product_log_comments('迷你蓝牙音箱', '卖家已提交商品，等待审核。', '审核通过，已上架。', '订单创建后已锁定库存。', NULL, '交易完成，单件商品已售出。', NULL);

    COMMIT;
END;
/

PROMPT Product text cleanup finished.
