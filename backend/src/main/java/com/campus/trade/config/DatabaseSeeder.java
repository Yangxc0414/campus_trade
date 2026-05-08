package com.campus.trade.config;

import com.campus.trade.common.StatusValues;
import com.campus.trade.model.Category;
import com.campus.trade.model.ChatConversation;
import com.campus.trade.model.ChatMessage;
import com.campus.trade.model.OrderItem;
import com.campus.trade.model.OrderStatusLog;
import com.campus.trade.model.Product;
import com.campus.trade.model.ProductAuditLog;
import com.campus.trade.model.Report;
import com.campus.trade.model.Review;
import com.campus.trade.model.SupportConversation;
import com.campus.trade.model.SupportMessage;
import com.campus.trade.model.SystemNotice;
import com.campus.trade.model.TradeOrder;
import com.campus.trade.model.UserInfo;
import com.campus.trade.model.UserNotification;
import com.campus.trade.repository.CategoryRepository;
import com.campus.trade.repository.ChatConversationRepository;
import com.campus.trade.repository.ChatMessageRepository;
import com.campus.trade.repository.OrderItemRepository;
import com.campus.trade.repository.OrderStatusLogRepository;
import com.campus.trade.repository.ProductAuditLogRepository;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.ReportRepository;
import com.campus.trade.repository.ReviewRepository;
import com.campus.trade.repository.SupportConversationRepository;
import com.campus.trade.repository.SupportMessageRepository;
import com.campus.trade.repository.SystemNoticeRepository;
import com.campus.trade.repository.TradeOrderRepository;
import com.campus.trade.repository.UserNotificationRepository;
import com.campus.trade.repository.UserRepository;
import com.campus.trade.repository.UserSessionRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@Order(1)
@ConditionalOnProperty(name = "app.database.seed-enabled", havingValue = "true")
@RequiredArgsConstructor
public class DatabaseSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductAuditLogRepository productAuditLogRepository;
    private final TradeOrderRepository tradeOrderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusLogRepository orderStatusLogRepository;
    private final ReviewRepository reviewRepository;
    private final ReportRepository reportRepository;
    private final SupportConversationRepository supportConversationRepository;
    private final SupportMessageRepository supportMessageRepository;
    private final ChatConversationRepository chatConversationRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final SystemNoticeRepository systemNoticeRepository;
    private final UserNotificationRepository userNotificationRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        log.info("Resetting demo data in Oracle database");

        resetDemoData();

        Map<String, UserInfo> users = seedUsers(now);
        Map<String, Category> categories = seedCategories();
        Map<String, Product> products = seedProducts(now, users, categories);

        seedOrders(now, users, products);
        seedReviews(now, users, products);
        seedReports(now, users, products);
        seedChatConversations(now, users, products);
        seedSupportConversations(now, users);
        seedNotices(now, users.get("admin"));
        seedNotifications(now, users, products);

        log.info(
            "Demo data ready: users={}, categories={}, products={}, orders={}, reviews={}, reports={}, supportConversations={}, chatConversations={}",
            userRepository.count(),
            categoryRepository.count(),
            productRepository.count(),
            tradeOrderRepository.count(),
            reviewRepository.count(),
            reportRepository.count(),
            supportConversationRepository.count(),
            chatConversationRepository.count()
        );
    }

    private void resetDemoData() {
        userSessionRepository.deleteAllInBatch();
        userNotificationRepository.deleteAllInBatch();
        supportMessageRepository.deleteAllInBatch();
        chatMessageRepository.deleteAllInBatch();
        productAuditLogRepository.deleteAllInBatch();
        orderStatusLogRepository.deleteAllInBatch();
        reviewRepository.deleteAllInBatch();
        reportRepository.deleteAllInBatch();
        orderItemRepository.deleteAllInBatch();
        supportConversationRepository.deleteAllInBatch();
        chatConversationRepository.deleteAllInBatch();
        tradeOrderRepository.deleteAllInBatch();
        systemNoticeRepository.deleteAllInBatch();
        productRepository.deleteAllInBatch();
        categoryRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
    }

    private Map<String, UserInfo> seedUsers(LocalDateTime now) {
        Map<String, UserInfo> users = new LinkedHashMap<>();
        users.put("admin", createUser("admin", "123456", "admin@campus.local", "13800000000", StatusValues.ROLE_ADMIN, now.minusDays(60)));
        users.put("ai", createUser("ai_support_bot", "ai-bot-disabled-login", "ai-support@campus.local", "13800009999", StatusValues.ROLE_ADMIN, now.minusDays(59)));
        users.put("zhang", createUser("张同学", "123456", "zhang@campus.local", "13900010001", StatusValues.ROLE_USER, now.minusDays(42)));
        users.put("li", createUser("李同学", "123456", "li@campus.local", "13900010002", StatusValues.ROLE_USER, now.minusDays(40)));
        users.put("wang", createUser("王同学", "123456", "wang@campus.local", "13900010003", StatusValues.ROLE_USER, now.minusDays(38)));
        users.put("chen", createUser("陈同学", "123456", "chen@campus.local", "13900010004", StatusValues.ROLE_USER, now.minusDays(36)));
        users.put("zhao", createUser("赵同学", "123456", "zhao@campus.local", "13900010005", StatusValues.ROLE_USER, now.minusDays(34)));
        users.put("zhou", createUser("周同学", "123456", "zhou@campus.local", "13900010006", StatusValues.ROLE_USER, now.minusDays(32)));
        users.put("wu", createUser("吴同学", "123456", "wu@campus.local", "13900010007", StatusValues.ROLE_USER, now.minusDays(30)));
        users.put("zheng", createUser("郑同学", "123456", "zheng@campus.local", "13900010008", StatusValues.ROLE_USER, now.minusDays(28)));
        users.put("sun", createUser("孙同学", "123456", "sun@campus.local", "13900010009", StatusValues.ROLE_USER, now.minusDays(26)));
        users.put("liu", createUser("刘同学", "123456", "liu@campus.local", "13900010010", StatusValues.ROLE_USER, now.minusDays(24)));
        users.put("huang", createUser("黄同学", "123456", "huang@campus.local", "13900010011", StatusValues.ROLE_USER, now.minusDays(22)));
        users.put("ma", createUser("马同学", "123456", "ma@campus.local", "13900010012", StatusValues.ROLE_USER, now.minusDays(20)));
        users.put("he", createUser("何同学", "123456", "he@campus.local", "13900010013", StatusValues.ROLE_USER, now.minusDays(18)));
        users.put("lin", createUser("林同学", "123456", "lin@campus.local", "13900010014", StatusValues.ROLE_USER, now.minusDays(16)));
        users.put("xu", createUser("许同学", "123456", "xu@campus.local", "13900010015", StatusValues.ROLE_USER, now.minusDays(14)));
        users.put("deng", createUser("邓同学", "123456", "deng@campus.local", "13900010016", StatusValues.ROLE_USER, now.minusDays(12)));
        users.put("feng", createUser("冯同学", "123456", "feng@campus.local", "13900010017", StatusValues.ROLE_USER, now.minusDays(10)));
        users.put("xie", createUser("谢同学", "123456", "xie@campus.local", "13900010018", StatusValues.ROLE_USER, now.minusDays(8)));
        return users;
    }

    private UserInfo createUser(String username,
                                String password,
                                String email,
                                String phone,
                                String role,
                                LocalDateTime registerTime) {
        return userRepository.save(UserInfo.builder()
            .username(username)
            .password(passwordEncoder.encode(password))
            .email(email)
            .phone(phone)
            .role(role)
            .registerTime(registerTime)
            .build());
    }

    private Map<String, Category> seedCategories() {
        Map<String, Category> categories = new LinkedHashMap<>();
        categories.put("books", categoryRepository.save(Category.builder().categoryName("教材资料").build()));
        categories.put("digital", categoryRepository.save(Category.builder().categoryName("数码设备").build()));
        categories.put("dorm", categoryRepository.save(Category.builder().categoryName("宿舍生活").build()));
        categories.put("clothes", categoryRepository.save(Category.builder().categoryName("服饰箱包").build()));
        categories.put("sports", categoryRepository.save(Category.builder().categoryName("运动户外").build()));
        categories.put("service", categoryRepository.save(Category.builder().categoryName("票券服务").build()));
        return categories;
    }

    private Map<String, Product> seedProducts(LocalDateTime now,
                                              Map<String, UserInfo> users,
                                              Map<String, Category> categories) {
        Map<String, Product> products = new LinkedHashMap<>();
        UserInfo admin = users.get("admin");

        products.put("ipad9", createProduct(
            users.get("wang"),
            categories.get("digital"),
            "iPad 9 代 64G WLAN 版",
            "自用平板，主要拿来看网课和做课堂笔记。外壳左下角有一点轻微磕碰，屏幕无裂痕，触控和扬声器正常，附原装充电头、数据线和包装盒，适合上课记笔记或追剧。",
            "1688.00",
            1,
            0,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(11),
            "成色、配件和面交方式说明完整，可直接上架。",
            admin
        ));
        products.put("mouse", createProduct(
            users.get("zhang"),
            categories.get("digital"),
            "罗技静音无线鼠标 M331",
            "宿舍和图书馆都用过，按键安静，滚轮顺滑，带原装接收器和一节新电池。整体九成新，适合办公、写论文和日常上课带电脑使用。",
            "58.00",
            3,
            1,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(14),
            "图片清晰，功能描述充分，允许继续在售。",
            admin
        ));
        products.put("math", createProduct(
            users.get("li"),
            categories.get("books"),
            "高等数学同济第七版教材",
            "大一用过一学期，书脊完整，前几章有荧光笔划线和课后题批注，适合本校理工类同学复习。随书附课堂整理笔记夹页。",
            "28.00",
            1,
            1,
            0,
            StatusValues.PRODUCT_SOLD,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(18),
            "版本信息明确，已作为演示成交商品保留。",
            admin
        ));
        products.put("english", createProduct(
            users.get("chen"),
            categories.get("books"),
            "考研英语二真题解析",
            "包含近十年真题册和答案解析，小部分页角有折痕，正文无缺页。适合准备考研英语二的同学，重点题型旁边做了简单标记。",
            "39.00",
            2,
            1,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(9),
            "商品描述基本完整，允许继续展示。",
            admin
        ));
        products.put("drying_rack", createProduct(
            users.get("zhao"),
            categories.get("dorm"),
            "宿舍折叠晾衣架",
            "铝合金材质，展开后可放毛巾和短袖，收起来不占地方。宿舍换布局后闲置，结构稳定，没有断裂，适合小阳台或寝室窗边使用。",
            "32.00",
            2,
            0,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(8),
            "宿舍用品描述自然，允许在售。",
            admin
        ));
        products.put("electric_pot", createProduct(
            users.get("zhou"),
            categories.get("dorm"),
            "小熊电煮锅 1.5L",
            "锅体功能正常，加热速度快，适合煮面、煮粥和简单火锅。当前缺少锅盖边缘近景图和内胆细节图，已提示补充后再完成审核。",
            "75.00",
            1,
            0,
            0,
            StatusValues.PRODUCT_PENDING,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(5),
            "请补充锅盖和内胆细节图后再提交。",
            admin
        ));
        products.put("badminton", createProduct(
            users.get("wu"),
            categories.get("sports"),
            "羽毛球拍双拍套装",
            "两支球拍一起出，拍框无裂纹，线床张力还可以，带一个收纳套和三只训练球。适合宿舍搭子周末在操场或者体育馆练手。",
            "96.00",
            2,
            0,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(12),
            "运动用品信息完整，允许继续在售。",
            admin
        ));
        products.put("hoodie", createProduct(
            users.get("zheng"),
            categories.get("clothes"),
            "学院卫衣 M 码 深灰",
            "去年社团活动统一定制，穿过两三次，版型偏宽松，内里无明显起球，洗标齐全。适合 165 到 175 左右身高的同学日常穿。",
            "68.00",
            1,
            1,
            0,
            StatusValues.PRODUCT_SOLD,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(21),
            "尺码与成色说明充分，已完成演示成交。",
            admin
        ));
        products.put("storage_cart", createProduct(
            users.get("wang"),
            categories.get("dorm"),
            "宿舍收纳推车三层款",
            "三层塑料推车，轮子顺滑，适合放零食、洗护用品和打印纸。当前还剩一台可出，另一台已经被同学预留，页面价格为单台价格。",
            "45.00",
            2,
            0,
            1,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(4),
            "库存说明清晰，允许继续在售。",
            admin
        ));
        products.put("mi_band", createProduct(
            users.get("zhang"),
            categories.get("digital"),
            "小米手环 8 标准版",
            "一直带保护壳使用，屏幕显示正常，附原装充电线和替换表带。更换新设备后闲置，适合日常记录步数、睡眠和操场跑步。",
            "129.00",
            1,
            1,
            0,
            StatusValues.PRODUCT_SOLD,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(16),
            "已成交的数码演示商品，信息保留用于订单和评价展示。",
            admin
        ));
        products.put("wanted_monitor", createProduct(
            users.get("li"),
            categories.get("digital"),
            "求购：27 英寸显示器",
            "想收一台 27 英寸左右的显示器，预算 500 到 650 元，最好支持 HDMI 接口，办公和写代码用即可。可接受轻微使用痕迹，但希望屏幕无坏点。",
            "550.00",
            1,
            0,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_WANTED,
            now.minusDays(6),
            "求购预算、需求和面交范围描述明确，可展示。",
            admin
        ));
        products.put("road_bike", createProduct(
            users.get("sun"),
            categories.get("sports"),
            "二手公路自行车 700C",
            "大二通勤骑了半年，车架无变形，变速和刹车正常，车座有正常使用痕迹。适合校内代步和周末短途骑行，支持现场试骑。",
            "680.00",
            1,
            0,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(7),
            "大件商品已补充面交说明，可继续在售。",
            admin
        ));
        products.put("keyboard", createProduct(
            users.get("liu"),
            categories.get("digital"),
            "机械键盘 红轴 87 键",
            "键盘主体功能基本正常，但当前页面没有说明空格键回弹偏软、键帽磨损和配件缺失情况，审核已驳回，补充完整后可再次发布。",
            "138.00",
            1,
            0,
            0,
            StatusValues.PRODUCT_REJECTED,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(3),
            "请补充键帽磨损、异常按键和配件情况，避免描述不完整。",
            admin
        ));
        products.put("switch_lite", createProduct(
            users.get("chen"),
            categories.get("digital"),
            "任天堂 Switch Lite 珊瑚色",
            "主机和充电器都在，机器可正常开机联网。当前页面缺少电池续航、摇杆漂移情况和配件完整度说明，管理员正在等待补充材料。",
            "899.00",
            1,
            0,
            0,
            StatusValues.PRODUCT_PENDING,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(2),
            "请补充续航测试和摇杆状态说明后继续审核。",
            admin
        ));
        products.put("wanted_printer", createProduct(
            users.get("zhao"),
            categories.get("digital"),
            "求购：宿舍可用喷墨打印机",
            "想收一台宿舍里能放下的小型打印机，预算 200 到 260 元，最好还能正常连手机或电脑打印课程资料，优先考虑校内面交。",
            "220.00",
            1,
            0,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_WANTED,
            now.minusDays(1),
            "求购需求自然清楚，允许展示。",
            admin
        ));
        products.put("lecture_notes", createProduct(
            users.get("zhou"),
            categories.get("books"),
            "考研政治冲刺讲义一套",
            "包含最后两轮背诵讲义和选择题速记表，按章节夹好，适合 9 月以后冲刺阶段使用。资料有翻阅痕迹，但重点标记清楚。",
            "25.00",
            3,
            1,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(10),
            "资料类商品信息明确，允许继续在售。",
            admin
        ));
        products.put("airpods2", createProduct(
            users.get("huang"),
            categories.get("digital"),
            "AirPods 2 代有线充电盒版",
            "耳机和充电盒都能正常使用，双耳续航正常，盒盖有轻微使用痕迹，附原盒和备用耳机保护套。适合通勤听课件、听歌和宿舍日常使用。",
            "420.00",
            1,
            1,
            0,
            StatusValues.PRODUCT_SOLD,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(15),
            "耳机成色、配件和电池情况说明充分，已作为历史成交样例保留。",
            admin
        ));
        products.put("calc991", createProduct(
            users.get("ma"),
            categories.get("books"),
            "卡西欧 FX-991CN X 计算器",
            "考研和高数课都能用，按键灵敏，屏幕清晰，附透明保护壳。现在宿舍里还剩两台可出，适合理工科同学平时做题和考试备用。",
            "66.00",
            4,
            2,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(13),
            "学习用品信息完整，库存说明清晰，可继续在售。",
            admin
        ));
        products.put("desk_fan", createProduct(
            users.get("he"),
            categories.get("dorm"),
            "宿舍桌面循环小风扇",
            "支持三档风力和 USB 供电，晚上学习时声音不大，风扇网罩完整。整体八五成新，适合宿舍书桌或床边使用。",
            "36.00",
            4,
            2,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(12),
            "风扇功能、噪音和供电方式说明清楚，允许展示。",
            admin
        ));
        products.put("laundry_basket", createProduct(
            users.get("lin"),
            categories.get("dorm"),
            "宿舍可折叠脏衣篮",
            "牛津布材质，容量够装一周换洗衣物，提手结实，展开后可立住，收纳时可以折平塞进柜子旁边。适合四人寝日常使用。",
            "24.00",
            2,
            0,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(9),
            "日用品描述自然，允许继续在售。",
            admin
        ));
        products.put("concert_ticket", createProduct(
            users.get("xu"),
            categories.get("service"),
            "校园音乐节门票转让 2 张",
            "社团活动临时有事去不了，现转让下周六晚上的校园音乐节电子票两张。可现场一起完成转赠或验票截图确认，单张价格展示在页面里。",
            "88.00",
            2,
            1,
            1,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(5),
            "票券信息和转让方式已补充，允许继续展示。",
            admin
        ));
        products.put("wanted_camera", createProduct(
            users.get("deng"),
            categories.get("digital"),
            "求购：入门级微单相机",
            "想收一台适合拍社团活动和毕业照的入门级微单，预算 1800 到 2600 元，优先索尼或佳能，最好带套机镜头和原装电池。",
            "2300.00",
            1,
            0,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_WANTED,
            now.minusDays(4),
            "求购预算、品牌范围和配件偏好写得比较完整，可以正常展示。",
            admin
        ));
        products.put("basketball", createProduct(
            users.get("feng"),
            categories.get("sports"),
            "李宁 7 号室外篮球",
            "球面磨损不严重，气嘴正常不漏气，适合操场和篮球馆日常打全场。之前买来当训练球，现在换了新球所以转出。",
            "52.00",
            1,
            1,
            0,
            StatusValues.PRODUCT_SOLD,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(17),
            "历史成交商品，保留用于评价和销量演示。",
            admin
        ));
        products.put("suitcase", createProduct(
            users.get("xie"),
            categories.get("clothes"),
            "24 寸万向轮行李箱",
            "箱体无裂口，拉杆顺滑，四个轮子都能正常转。适合短途返校和寒暑假回家装衣物，内部分层拉链完整。",
            "118.00",
            1,
            0,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(7),
            "箱包类商品说明清楚，可继续在售。",
            admin
        ));
        products.put("cet6_notes", createProduct(
            users.get("huang"),
            categories.get("books"),
            "四六级高频词汇速记笔记",
            "自己整理的词汇本和语法易错点汇总，共两册，适合冲刺阶段查漏补缺。内容按题型分好标签，翻看很方便。",
            "18.00",
            2,
            2,
            0,
            StatusValues.PRODUCT_SOLD,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(20),
            "资料内容和份数说明明确，已作为热卖资料样例保留。",
            admin
        ));
        products.put("tablet_stand", createProduct(
            users.get("ma"),
            categories.get("dorm"),
            "铝合金平板电脑支架",
            "支架角度可以调节，放平板看网课比较稳，也能放手机直播或视频通话。宿舍闲置一个，外观只有轻微使用痕迹。",
            "22.00",
            5,
            1,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(6),
            "小件宿舍用品信息完整，允许继续在售。",
            admin
        ));
        products.put("wanted_bike_lock", createProduct(
            users.get("he"),
            categories.get("sports"),
            "求购：自行车 U 型锁",
            "想收一个宿舍楼下停车能用的 U 型锁，预算 20 到 40 元，最好带两把钥匙，外观旧一点没关系，只要锁芯正常就行。",
            "35.00",
            1,
            0,
            0,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_LISTING_WANTED,
            now.minusDays(3),
            "求购说明明确，场景合理，允许展示。",
            admin
        ));
        products.put("camera_tripod", createProduct(
            users.get("lin"),
            categories.get("digital"),
            "手机相机通用三脚架",
            "支架高度能升到一米五左右，云台可以调角度，适合拍短视频和寝室合照。当前缺少展开高度实拍图和承重说明，暂时等待补充。",
            "64.00",
            1,
            0,
            0,
            StatusValues.PRODUCT_PENDING,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(2),
            "请补充展开高度、云台角度和承重说明后继续审核。",
            admin
        ));
        products.put("lab_coat", createProduct(
            users.get("xu"),
            categories.get("clothes"),
            "实验课白大褂 L 码",
            "上实验课只穿过几次，扣子齐全，没有明显污渍，口袋和袖口都完好。适合化学、生物类实验课备用。",
            "26.00",
            1,
            1,
            0,
            StatusValues.PRODUCT_SOLD,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusDays(14),
            "衣物和尺码信息清晰，已作为成交样例保留。",
            admin
        ));

        return products;
    }

    private Product createProduct(UserInfo seller,
                                  Category category,
                                  String productName,
                                  String description,
                                  String price,
                                  int totalQuantity,
                                  int soldQuantity,
                                  int reservedQuantity,
                                  String status,
                                  String listingType,
                                  LocalDateTime createTime,
                                  String auditComment,
                                  UserInfo admin) {
        Product product = productRepository.save(Product.builder()
            .seller(seller)
            .category(category)
            .productName(productName)
            .description(description)
            .price(new BigDecimal(price))
            .totalQuantity(totalQuantity)
            .soldQuantity(soldQuantity)
            .reservedQuantity(reservedQuantity)
            .status(status)
            .listingType(listingType)
            .createTime(createTime)
            .auditComment(auditComment)
            .build());

        seedProductAuditTrail(product, admin, createTime.minusHours(3));
        return product;
    }

    private void seedProductAuditTrail(Product product, UserInfo admin, LocalDateTime baseTime) {
        saveProductAuditLog(product, admin, "SEED_SUBMIT", null, StatusValues.PRODUCT_PENDING, "演示数据：卖家提交商品，等待审核。", baseTime);

        if (StatusValues.PRODUCT_PENDING.equals(product.getStatus())) {
            return;
        }

        if (StatusValues.PRODUCT_REJECTED.equals(product.getStatus())) {
            saveProductAuditLog(product, admin, "SEED_REJECT", StatusValues.PRODUCT_PENDING, StatusValues.PRODUCT_REJECTED, product.getAuditComment(), baseTime.plusMinutes(40));
            return;
        }

        saveProductAuditLog(product, admin, "SEED_APPROVE", StatusValues.PRODUCT_PENDING, StatusValues.PRODUCT_ON_SALE, product.getAuditComment(), baseTime.plusMinutes(40));
        if (StatusValues.PRODUCT_SOLD.equals(product.getStatus())) {
            saveProductAuditLog(product, admin, "SEED_SOLD", StatusValues.PRODUCT_ON_SALE, StatusValues.PRODUCT_SOLD, "演示数据：历史订单完成后自动转为已售。", baseTime.plusHours(12));
        }
    }

    private void saveProductAuditLog(Product product,
                                     UserInfo operator,
                                     String actionType,
                                     String previousStatus,
                                     String newStatus,
                                     String comment,
                                     LocalDateTime createTime) {
        productAuditLogRepository.save(ProductAuditLog.builder()
            .product(product)
            .operator(operator)
            .actionType(actionType)
            .previousStatus(previousStatus)
            .newStatus(newStatus)
            .commentText(comment)
            .createTime(createTime)
            .build());
    }

    private void seedOrders(LocalDateTime now,
                            Map<String, UserInfo> users,
                            Map<String, Product> products) {
        createOrder(
            users.get("li"),
            List.of(new OrderItemSeed(products.get("mouse"), 1, "58.00")),
            StatusValues.ORDER_FINISHED,
            "晚自习后在图书馆门口当面验货并完成交易。",
            now.minusDays(10).withHour(19).withMinute(20),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：买家提交订单。", now.minusDays(10).withHour(19).withMinute(20)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：买家完成支付。", now.minusDays(10).withHour(19).withMinute(25)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：线下面交完成。", now.minusDays(9).withHour(21).withMinute(10))
            )
        );
        createOrder(
            users.get("wang"),
            List.of(new OrderItemSeed(products.get("math"), 1, "28.00")),
            StatusValues.ORDER_FINISHED,
            "宿舍楼下当面确认页码和批注后完成交易。",
            now.minusDays(17).withHour(14).withMinute(5),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：买家提交订单。", now.minusDays(17).withHour(14).withMinute(5)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：订单支付成功。", now.minusDays(17).withHour(14).withMinute(12)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：教材已交付。", now.minusDays(16).withHour(18).withMinute(30))
            )
        );
        createOrder(
            users.get("chen"),
            List.of(new OrderItemSeed(products.get("hoodie"), 1, "68.00")),
            StatusValues.ORDER_FINISHED,
            "试穿合适后现场确认收货。",
            now.minusDays(19).withHour(12).withMinute(45),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：买家提交订单。", now.minusDays(19).withHour(12).withMinute(45)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：订单支付成功。", now.minusDays(19).withHour(12).withMinute(48)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：衣物面交完成。", now.minusDays(18).withHour(9).withMinute(20))
            )
        );
        createOrder(
            users.get("zhao"),
            List.of(new OrderItemSeed(products.get("mi_band"), 1, "129.00")),
            StatusValues.ORDER_FINISHED,
            "已恢复出厂设置并现场配对演示。",
            now.minusDays(13).withHour(15).withMinute(35),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：买家提交订单。", now.minusDays(13).withHour(15).withMinute(35)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：订单支付成功。", now.minusDays(13).withHour(15).withMinute(40)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：手环交易完成。", now.minusDays(12).withHour(11).withMinute(5))
            )
        );
        createOrder(
            users.get("zhou"),
            List.of(new OrderItemSeed(products.get("storage_cart"), 1, "45.00")),
            StatusValues.ORDER_PENDING,
            "想约今晚 8 点在西门取货，等卖家确认。",
            now.minusDays(2).withHour(18).withMinute(50),
            now.plusDays(1).withHour(23).withMinute(0),
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：订单已创建，等待支付或确认。", now.minusDays(2).withHour(18).withMinute(50))
            )
        );
        createOrder(
            users.get("zheng"),
            List.of(new OrderItemSeed(products.get("badminton"), 1, "96.00")),
            StatusValues.ORDER_CANCELLED,
            "买家临时改约，双方协商后取消。",
            now.minusDays(6).withHour(20).withMinute(15),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：买家提交订单。", now.minusDays(6).withHour(20).withMinute(15)),
                new OrderLogSeed("SEED_CANCEL", StatusValues.ORDER_PENDING, StatusValues.ORDER_CANCELLED, "演示数据：双方协商取消。", now.minusDays(6).withHour(21).withMinute(40))
            )
        );
        createOrder(
            users.get("sun"),
            List.of(new OrderItemSeed(products.get("english"), 1, "39.00")),
            StatusValues.ORDER_FINISHED,
            "真题册和答案册一起交付。",
            now.minusDays(7).withHour(10).withMinute(0),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：买家提交订单。", now.minusDays(7).withHour(10).withMinute(0)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：订单支付成功。", now.minusDays(7).withHour(10).withMinute(6)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：资料面交完成。", now.minusDays(6).withHour(19).withMinute(45))
            )
        );
        createOrder(
            users.get("liu"),
            List.of(new OrderItemSeed(products.get("lecture_notes"), 1, "25.00")),
            StatusValues.ORDER_FINISHED,
            "讲义和速记表齐全，已确认签收。",
            now.minusDays(3).withHour(13).withMinute(25),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：买家提交订单。", now.minusDays(3).withHour(13).withMinute(25)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：订单支付成功。", now.minusDays(3).withHour(13).withMinute(28)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：讲义交易完成。", now.minusDays(2).withHour(8).withMinute(55))
            )
        );
        createOrder(
            users.get("ma"),
            List.of(new OrderItemSeed(products.get("airpods2"), 1, "420.00")),
            StatusValues.ORDER_FINISHED,
            "现场试听后确认耳机无杂音，交易完成。",
            now.minusDays(14).withHour(16).withMinute(10),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：买家提交耳机订单。", now.minusDays(14).withHour(16).withMinute(10)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：耳机订单支付成功。", now.minusDays(14).withHour(16).withMinute(14)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：耳机已验货签收。", now.minusDays(13).withHour(18).withMinute(5))
            )
        );
        createOrder(
            users.get("xie"),
            List.of(new OrderItemSeed(products.get("cet6_notes"), 2, "18.00")),
            StatusValues.ORDER_FINISHED,
            "两册资料内容齐全，适合四六级冲刺复习。",
            now.minusDays(19).withHour(9).withMinute(40),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：买家下单两册词汇笔记。", now.minusDays(19).withHour(9).withMinute(40)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：资料订单支付成功。", now.minusDays(19).withHour(9).withMinute(45)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：资料已完成交付。", now.minusDays(18).withHour(20).withMinute(20))
            )
        );
        createOrder(
            users.get("zhang"),
            List.of(new OrderItemSeed(products.get("desk_fan"), 2, "36.00")),
            StatusValues.ORDER_FINISHED,
            "宿舍里两位同学一起拼单，风扇试用正常后确认收货。",
            now.minusDays(11).withHour(21).withMinute(5),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：买家下单两台小风扇。", now.minusDays(11).withHour(21).withMinute(5)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：风扇订单支付成功。", now.minusDays(11).withHour(21).withMinute(12)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：风扇已完成面交。", now.minusDays(10).withHour(19).withMinute(0))
            )
        );
        createOrder(
            users.get("wu"),
            List.of(new OrderItemSeed(products.get("basketball"), 1, "52.00")),
            StatusValues.ORDER_FINISHED,
            "篮球充气正常，买家到操场试拍后确认收货。",
            now.minusDays(16).withHour(17).withMinute(30),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：篮球订单已创建。", now.minusDays(16).withHour(17).withMinute(30)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：篮球订单支付成功。", now.minusDays(16).withHour(17).withMinute(34)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：篮球交易完成。", now.minusDays(15).withHour(18).withMinute(10))
            )
        );
        createOrder(
            users.get("zheng"),
            List.of(new OrderItemSeed(products.get("concert_ticket"), 1, "88.00")),
            StatusValues.ORDER_FINISHED,
            "演出入场前已完成电子票转赠和核验。",
            now.minusDays(4).withHour(15).withMinute(15),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：门票转让订单已创建。", now.minusDays(4).withHour(15).withMinute(15)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：门票订单支付成功。", now.minusDays(4).withHour(15).withMinute(18)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：门票转赠已完成。", now.minusDays(3).withHour(19).withMinute(50))
            )
        );
        createOrder(
            users.get("ma"),
            List.of(new OrderItemSeed(products.get("concert_ticket"), 1, "88.00")),
            StatusValues.ORDER_PAID,
            "已付款，等待今晚演出前完成第二张电子票转赠。",
            now.minusHours(30),
            now.plusHours(10),
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：第二张门票订单已创建。", now.minusHours(30)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：第二张门票已支付，等待转赠。", now.minusHours(29).plusMinutes(10))
            )
        );
        createOrder(
            users.get("sun"),
            List.of(new OrderItemSeed(products.get("lab_coat"), 1, "26.00")),
            StatusValues.ORDER_FINISHED,
            "实验课前确认尺码合适，已当面取走。",
            now.minusDays(13).withHour(11).withMinute(30),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：白大褂订单已创建。", now.minusDays(13).withHour(11).withMinute(30)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：白大褂订单支付成功。", now.minusDays(13).withHour(11).withMinute(35)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：白大褂已完成交付。", now.minusDays(12).withHour(8).withMinute(40))
            )
        );
        createOrder(
            users.get("chen"),
            List.of(new OrderItemSeed(products.get("calc991"), 2, "66.00")),
            StatusValues.ORDER_FINISHED,
            "两台计算器按键测试正常，已经带走给室友一起用。",
            now.minusDays(8).withHour(20).withMinute(0),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：买家下单两台计算器。", now.minusDays(8).withHour(20).withMinute(0)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：计算器订单支付成功。", now.minusDays(8).withHour(20).withMinute(3)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：计算器交易完成。", now.minusDays(7).withHour(13).withMinute(20))
            )
        );
        createOrder(
            users.get("huang"),
            List.of(new OrderItemSeed(products.get("tablet_stand"), 1, "22.00")),
            StatusValues.ORDER_FINISHED,
            "支架角度正常，现场试放平板后确认收货。",
            now.minusDays(5).withHour(18).withMinute(25),
            null,
            List.of(
                new OrderLogSeed("SEED_CREATE", null, StatusValues.ORDER_PENDING, "演示数据：平板支架订单已创建。", now.minusDays(5).withHour(18).withMinute(25)),
                new OrderLogSeed("SEED_PAY", StatusValues.ORDER_PENDING, StatusValues.ORDER_PAID, "演示数据：平板支架订单支付成功。", now.minusDays(5).withHour(18).withMinute(28)),
                new OrderLogSeed("SEED_FINISH", StatusValues.ORDER_PAID, StatusValues.ORDER_FINISHED, "演示数据：平板支架已完成交易。", now.minusDays(4).withHour(12).withMinute(5))
            )
        );
    }

    private TradeOrder createOrder(UserInfo buyer,
                                   List<OrderItemSeed> itemSeeds,
                                   String status,
                                   String remark,
                                   LocalDateTime orderTime,
                                   LocalDateTime expireTime,
                                   List<OrderLogSeed> logs) {
        BigDecimal totalPrice = itemSeeds.stream()
            .map(OrderItemSeed::lineTotal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        TradeOrder order = tradeOrderRepository.save(TradeOrder.builder()
            .buyer(buyer)
            .orderTime(orderTime)
            .totalPrice(totalPrice)
            .orderStatus(status)
            .orderRemark(remark)
            .expireTime(expireTime)
            .build());

        for (OrderItemSeed itemSeed : itemSeeds) {
            orderItemRepository.save(OrderItem.builder()
                .order(order)
                .product(itemSeed.product())
                .quantity(itemSeed.quantity())
                .price(itemSeed.price())
                .build());
        }

        for (OrderLogSeed logSeed : logs) {
            orderStatusLogRepository.save(OrderStatusLog.builder()
                .order(order)
                .operator(null)
                .actionType(logSeed.actionType())
                .previousStatus(logSeed.previousStatus())
                .newStatus(logSeed.newStatus())
                .noteText(logSeed.noteText())
                .createTime(logSeed.createTime())
                .build());
        }

        return order;
    }

    private void seedReviews(LocalDateTime now,
                             Map<String, UserInfo> users,
                             Map<String, Product> products) {
        reviewRepository.saveAll(List.of(
            createReview(users.get("li"), products.get("mouse"), 5, 5, 5, 5, "鼠标按键安静，接收器和电池都带齐了，卖家沟通也很爽快。", now.minusDays(9).withHour(22).withMinute(10)),
            createReview(users.get("wang"), products.get("math"), 4, 5, 4, 4, "页码完整，笔记比较清楚，适合补课复习。", now.minusDays(16).withHour(19).withMinute(5)),
            createReview(users.get("chen"), products.get("hoodie"), 5, 5, 5, 5, "尺码标准，成色和页面描述一致，线下交接很顺。", now.minusDays(18).withHour(10).withMinute(30)),
            createReview(users.get("zhao"), products.get("mi_band"), 5, 5, 5, 5, "表带和充电线齐全，现场还帮忙演示了绑定流程。", now.minusDays(12).withHour(12).withMinute(15)),
            createReview(users.get("sun"), products.get("english"), 2, 2, 3, 3, "书页内容没问题，但划线和折角比描述里写得更多一些。", now.minusDays(6).withHour(20).withMinute(10)),
            createReview(users.get("liu"), products.get("lecture_notes"), 4, 4, 4, 5, "讲义内容齐，重点页分得很清楚，复习的时候很好找。", now.minusDays(2).withHour(9).withMinute(30)),
            createReview(users.get("ma"), products.get("airpods2"), 5, 5, 5, 5, "试听正常，续航和页面描述一致，卖家也把保护套一起给了。", now.minusDays(13).withHour(20).withMinute(0)),
            createReview(users.get("xie"), products.get("cet6_notes"), 5, 5, 4, 5, "资料按题型分得很细，背单词和作文模板都挺实用。", now.minusDays(18).withHour(21).withMinute(15)),
            createReview(users.get("zhang"), products.get("desk_fan"), 4, 4, 5, 5, "风力够用，晚上放书桌边学习比较舒服，声音也能接受。", now.minusDays(10).withHour(21).withMinute(25)),
            createReview(users.get("wu"), products.get("basketball"), 5, 5, 5, 5, "球感不错，表皮磨损不严重，拿去打全场没问题。", now.minusDays(15).withHour(19).withMinute(20)),
            createReview(users.get("zheng"), products.get("concert_ticket"), 5, 5, 5, 5, "票转得很顺利，入场前就核验好了，沟通也很及时。", now.minusDays(3).withHour(20).withMinute(40)),
            createReview(users.get("sun"), products.get("lab_coat"), 5, 5, 4, 5, "白大褂很干净，尺码合适，实验课拿来直接能穿。", now.minusDays(12).withHour(9).withMinute(10)),
            createReview(users.get("chen"), products.get("calc991"), 4, 4, 4, 5, "功能都正常，适合考试和刷题，外壳有点使用痕迹但不影响。", now.minusDays(7).withHour(14).withMinute(5)),
            createReview(users.get("huang"), products.get("tablet_stand"), 4, 4, 4, 5, "支架很稳，看网课的时候挺方便，就是边角有一点轻微磨痕。", now.minusDays(4).withHour(13).withMinute(20))
        ));
    }

    private Review createReview(UserInfo user,
                                Product product,
                                int rating,
                                int descriptionMatchScore,
                                int communicationScore,
                                int punctualityScore,
                                String comment,
                                LocalDateTime reviewTime) {
        return Review.builder()
            .user(user)
            .product(product)
            .rating(rating)
            .descriptionMatchScore(descriptionMatchScore)
            .communicationScore(communicationScore)
            .punctualityScore(punctualityScore)
            .comment(comment)
            .reviewTime(reviewTime)
            .build();
    }

    private void seedReports(LocalDateTime now,
                             Map<String, UserInfo> users,
                             Map<String, Product> products) {
        reportRepository.saveAll(List.of(
            createReport(
                users.get("wu"),
                products.get("keyboard"),
                "商品标题只写了红轴，没有说明空格键回弹偏软和键帽磨损情况，描述不完整。",
                now.minusDays(4).withHour(16).withMinute(20),
                StatusValues.REPORT_RESOLVED,
                "已要求卖家补充故障细节并重新提交。",
                now.minusDays(3).withHour(11).withMinute(0)
            ),
            createReport(
                users.get("zhang"),
                products.get("road_bike"),
                "车架有明显磕碰痕迹，页面里没有近景图，想请管理员再核实一下成色说明。",
                now.minusDays(1).withHour(17).withMinute(45),
                StatusValues.REPORT_PENDING,
                null,
                null
            ),
            createReport(
                users.get("li"),
                products.get("ipad9"),
                "觉得价格偏高，想确认这种情况是否属于违规。",
                now.minusDays(2).withHour(13).withMinute(35),
                StatusValues.REPORT_REJECTED,
                "价格高低不属于违规，已引导用户先沟通议价。",
                now.minusDays(1).withHour(9).withMinute(15)
            ),
            createReport(
                users.get("zhao"),
                products.get("switch_lite"),
                "描述里没有写电池续航和配件清单，担心信息不够完整。",
                now.minusDays(3).withHour(10).withMinute(5),
                StatusValues.REPORT_RESOLVED,
                "已要求卖家补充续航和配件说明，审核暂缓。",
                now.minusDays(2).withHour(14).withMinute(20)
            ),
            createReport(
                users.get("he"),
                products.get("concert_ticket"),
                "票券页面里最开始没有写清楚转让方式和验票确认流程，担心线下交接时容易扯皮。",
                now.minusDays(4).withHour(18).withMinute(10),
                StatusValues.REPORT_RESOLVED,
                "已要求卖家补充转赠方式、验票说明和联系时段，现已补齐。",
                now.minusDays(3).withHour(9).withMinute(40)
            ),
            createReport(
                users.get("ma"),
                products.get("laundry_basket"),
                "只是觉得价格比拼多多贵一点，想知道这种能不能投诉。",
                now.minusDays(2).withHour(16).withMinute(5),
                StatusValues.REPORT_REJECTED,
                "价格偏高不属于违规，已引导用户先沟通议价。",
                now.minusDays(2).withHour(19).withMinute(0)
            ),
            createReport(
                users.get("xie"),
                products.get("camera_tripod"),
                "三脚架没有写承重和展开高度，担心买回去不适合拍相机。",
                now.minusDays(1).withHour(10).withMinute(35),
                StatusValues.REPORT_PENDING,
                null,
                null
            ),
            createReport(
                users.get("huang"),
                products.get("wanted_bike_lock"),
                "求购信息里没有写锁芯偏好，我不确定算不算描述太简单。",
                now.minusHours(20),
                StatusValues.REPORT_REJECTED,
                "当前求购说明已能覆盖预算和用途，不构成违规。",
                now.minusHours(10)
            )
        ));
    }

    private Report createReport(UserInfo reporter,
                                Product product,
                                String reason,
                                LocalDateTime reportTime,
                                String status,
                                String processedNote,
                                LocalDateTime processedTime) {
        return Report.builder()
            .reporter(reporter)
            .product(product)
            .reason(reason)
            .reportTime(reportTime)
            .status(status)
            .processedNote(processedNote)
            .processedTime(processedTime)
            .build();
    }

    private void seedChatConversations(LocalDateTime now,
                                       Map<String, UserInfo> users,
                                       Map<String, Product> products) {
        createChatConversation(
            products.get("ipad9"),
            users.get("zhang"),
            users.get("wang"),
            List.of(
                new ChatMessageSeed(users.get("zhang"), StatusValues.CHAT_MESSAGE_TEXT, "学长你好，iPad 电池健康大概怎么样？", now.minusHours(26), true),
                new ChatMessageSeed(users.get("wang"), StatusValues.CHAT_MESSAGE_TEXT, "没有专业检测软件，但我平时看网课能用一整天。", now.minusHours(25).plusMinutes(8), true),
                new ChatMessageSeed(users.get("zhang"), StatusValues.CHAT_MESSAGE_TEXT, "包装和原装充电头都还在吗？", now.minusHours(25).plusMinutes(15), true),
                new ChatMessageSeed(users.get("wang"), StatusValues.CHAT_MESSAGE_TEXT, "都在，可以下午在食堂见面看机。", now.minusHours(25).plusMinutes(26), false)
            )
        );

        createChatConversation(
            products.get("road_bike"),
            users.get("zhou"),
            users.get("sun"),
            List.of(
                new ChatMessageSeed(users.get("zhou"), StatusValues.CHAT_MESSAGE_TEXT, "自行车还在吗？700C 车架大概适合多高的人？", now.minusHours(52), true),
                new ChatMessageSeed(users.get("sun"), StatusValues.CHAT_MESSAGE_TEXT, "还在，170 到 180 左右都比较合适。", now.minusHours(51).plusMinutes(12), true),
                new ChatMessageSeed(users.get("zhou"), StatusValues.CHAT_MESSAGE_TEXT, "如果现场看车没问题，600 可以吗？", now.minusHours(51).plusMinutes(25), true),
                new ChatMessageSeed(users.get("sun"), StatusValues.CHAT_MESSAGE_TEXT, "可以先来看车，价格能再聊。", now.minusHours(51).plusMinutes(35), false)
            )
        );

        createChatConversation(
            products.get("drying_rack"),
            users.get("wu"),
            users.get("zhao"),
            List.of(
                new ChatMessageSeed(users.get("wu"), StatusValues.CHAT_MESSAGE_TEXT, "晾衣架展开以后宽度大概多少？", now.minusDays(5).withHour(20).withMinute(0), true),
                new ChatMessageSeed(users.get("zhao"), StatusValues.CHAT_MESSAGE_TEXT, "大概 68 厘米，放在宿舍窗边没问题。", now.minusDays(5).withHour(20).withMinute(7), true),
                new ChatMessageSeed(users.get("wu"), StatusValues.CHAT_MESSAGE_TEXT, "好，我再跟室友确认一下尺寸。", now.minusDays(5).withHour(20).withMinute(15), true)
            )
        );
        createChatConversation(
            products.get("concert_ticket"),
            users.get("ma"),
            users.get("xu"),
            List.of(
                new ChatMessageSeed(users.get("ma"), StatusValues.CHAT_MESSAGE_TEXT, "第二张音乐节门票还在吗？我已经付款了，想确认什么时候转赠。", now.minusHours(28), true),
                new ChatMessageSeed(users.get("xu"), StatusValues.CHAT_MESSAGE_TEXT, "还在，今晚 8 点前我会把电子票转给你，到时再发你截图。", now.minusHours(27).plusMinutes(12), true),
                new ChatMessageSeed(users.get("ma"), StatusValues.CHAT_MESSAGE_TEXT, "好，那我等你消息。", now.minusHours(27).plusMinutes(20), false)
            )
        );
        createChatConversation(
            products.get("tablet_stand"),
            users.get("huang"),
            users.get("ma"),
            List.of(
                new ChatMessageSeed(users.get("huang"), StatusValues.CHAT_MESSAGE_TEXT, "这个支架放 11 英寸平板稳吗？", now.minusDays(6).withHour(19).withMinute(10), true),
                new ChatMessageSeed(users.get("ma"), StatusValues.CHAT_MESSAGE_TEXT, "没问题，我之前一直拿它放 iPad 看网课。", now.minusDays(6).withHour(19).withMinute(18), true),
                new ChatMessageSeed(users.get("huang"), StatusValues.CHAT_MESSAGE_TEXT, "那我直接拍了。", now.minusDays(6).withHour(19).withMinute(26), true)
            )
        );
        createChatConversation(
            products.get("lab_coat"),
            users.get("sun"),
            users.get("xu"),
            List.of(
                new ChatMessageSeed(users.get("sun"), StatusValues.CHAT_MESSAGE_TEXT, "白大褂是偏宽松还是偏修身？", now.minusDays(14).withHour(9).withMinute(0), true),
                new ChatMessageSeed(users.get("xu"), StatusValues.CHAT_MESSAGE_TEXT, "L 码正常偏宽松一点，实验课里面穿卫衣也能套进去。", now.minusDays(14).withHour(9).withMinute(6), true),
                new ChatMessageSeed(users.get("sun"), StatusValues.CHAT_MESSAGE_TEXT, "可以，那我中午过去拿。", now.minusDays(14).withHour(9).withMinute(12), true)
            )
        );
        createChatConversation(
            products.get("suitcase"),
            users.get("zhou"),
            users.get("xie"),
            List.of(
                new ChatMessageSeed(users.get("zhou"), StatusValues.CHAT_MESSAGE_TEXT, "行李箱轮子拖起来声音大吗？", now.minusDays(2).withHour(21).withMinute(30), true),
                new ChatMessageSeed(users.get("xie"), StatusValues.CHAT_MESSAGE_TEXT, "声音正常，不会特别卡，我明天可以拍个拖行视频给你。", now.minusDays(2).withHour(21).withMinute(38), true),
                new ChatMessageSeed(users.get("zhou"), StatusValues.CHAT_MESSAGE_TEXT, "行，那我先收藏着。", now.minusDays(2).withHour(21).withMinute(45), false)
            )
        );
    }

    private void createChatConversation(Product product,
                                        UserInfo buyer,
                                        UserInfo seller,
                                        List<ChatMessageSeed> messageSeeds) {
        ChatMessageSeed firstMessage = messageSeeds.get(0);
        ChatMessageSeed lastMessage = messageSeeds.get(messageSeeds.size() - 1);

        int buyerUnreadCount = 0;
        int sellerUnreadCount = 0;
        for (ChatMessageSeed seed : messageSeeds) {
            if (seed.sender().getUserId().equals(buyer.getUserId())) {
                if (!seed.readByCounterparty()) {
                    sellerUnreadCount += 1;
                }
            } else if (!seed.readByCounterparty()) {
                buyerUnreadCount += 1;
            }
        }

        ChatConversation conversation = chatConversationRepository.save(ChatConversation.builder()
            .product(product)
            .buyer(buyer)
            .seller(seller)
            .createTime(firstMessage.createTime())
            .lastMessageTime(lastMessage.createTime())
            .lastMessageType(lastMessage.messageType())
            .lastMessagePreview(buildPreview(lastMessage.messageText()))
            .lastSender(lastMessage.sender())
            .buyerUnreadCount(buyerUnreadCount)
            .sellerUnreadCount(sellerUnreadCount)
            .build());

        for (ChatMessageSeed seed : messageSeeds) {
            chatMessageRepository.save(ChatMessage.builder()
                .conversation(conversation)
                .sender(seed.sender())
                .messageType(seed.messageType())
                .messageText(seed.messageText())
                .readByCounterparty(seed.readByCounterparty())
                .readTime(seed.readByCounterparty() ? seed.createTime().plusMinutes(3) : null)
                .createTime(seed.createTime())
                .build());
        }
    }

    private void seedSupportConversations(LocalDateTime now, Map<String, UserInfo> users) {
        UserInfo admin = users.get("admin");
        UserInfo ai = users.get("ai");

        createSupportConversation(
            users.get("wang"),
            true,
            List.of(
                new SupportMessageSeed(users.get("wang"), "订单中心里那笔收纳推车订单已经线下取货了，但页面还是显示待支付，想确认怎么处理。", now.minusHours(9), true),
                new SupportMessageSeed(ai, "我先帮你记录一下问题。像线下面交后状态未更新的情况，管理员通常会先核对订单和库存，再帮你同步状态。", now.minusHours(8).plusMinutes(6), true),
                new SupportMessageSeed(admin, "已经帮你核对到这笔订单，目前是买家还没点支付确认。若今晚前仍未更新，我会再帮你跟进并手动核查。", now.minusHours(7).plusMinutes(20), true)
            )
        );

        createSupportConversation(
            users.get("liu"),
            false,
            List.of(
                new SupportMessageSeed(users.get("liu"), "我发布的机械键盘被驳回了，想知道补哪些图和说明才能重新提交。", now.minusHours(4).plusMinutes(20), false)
            )
        );

        createSupportConversation(
            users.get("chen"),
            true,
            List.of(
                new SupportMessageSeed(users.get("chen"), "上周有人举报我那台 Switch Lite，我这边想看处理进度，页面里找不到入口。", now.minusHours(6).plusMinutes(30), true),
                new SupportMessageSeed(ai, "我先帮你同步当前处理方式。涉及举报或审核时，系统会先记录会话，管理员再结合商品和举报内容给出人工结论。", now.minusHours(6).plusMinutes(18), true),
                new SupportMessageSeed(admin, "当前这条举报已经转成“待补充说明”，你只需要在商品描述里补充续航、配件和摇杆状态，管理员看到后会继续审核。", now.minusHours(5).plusMinutes(5), false)
            )
        );

        createSupportConversation(
            users.get("li"),
            true,
            List.of(
                new SupportMessageSeed(users.get("li"), "支付成功后订单页面一直转圈，重新登录以后还是一样，麻烦帮我看看。", now.minusHours(2).plusMinutes(40), false)
            )
        );
        createSupportConversation(
            users.get("huang"),
            true,
            List.of(
                new SupportMessageSeed(users.get("huang"), "商品详情里的卖家画像分数是怎么来的？我想答辩时顺便讲一下这个逻辑。", now.minusHours(11), true),
                new SupportMessageSeed(ai, "卖家画像会综合评价、订单完成率、取消率、举报情况和在售商品表现做规则计算，样本充足时还会补充 AI 总结说明。", now.minusHours(10).plusMinutes(8), true),
                new SupportMessageSeed(admin, "你可以理解成“规则打底，AI 负责解释”。高风险结论不会只靠模型直接判定，这样更适合答辩说明可控性。", now.minusHours(9).plusMinutes(5), true)
            )
        );
        createSupportConversation(
            users.get("ma"),
            false,
            List.of(
                new SupportMessageSeed(users.get("ma"), "我这边音乐节门票已经付款了，但还没收到转赠截图，想确认管理员能不能帮我催一下。", now.minusHours(1).plusMinutes(20), false)
            )
        );
        createSupportConversation(
            users.get("xu"),
            false,
            List.of(
                new SupportMessageSeed(users.get("xu"), "票券转让这种商品需要补充实名或验票说明吗？我担心后面再被举报。", now.minusHours(15), true),
                new SupportMessageSeed(admin, "建议写清楚转赠方式、联系时段和是否支持现场核验。涉及高风险动作时，平台仍然只给建议，不会替你自动确认交易。", now.minusHours(14).plusMinutes(15), true)
            )
        );
        createSupportConversation(
            users.get("xie"),
            true,
            List.of(
                new SupportMessageSeed(users.get("xie"), "消息页之前老是刷新，我想确认现在是不是已经修好了。", now.minusHours(13), true),
                new SupportMessageSeed(ai, "当前客服页已经改成实时同步加定时轻量刷新，不会再频繁整页抖动。若你仍看到异常，可以把浏览器和操作路径发来。", now.minusHours(12).plusMinutes(6), false)
            )
        );
        createSupportConversation(
            users.get("deng"),
            true,
            List.of(
                new SupportMessageSeed(users.get("deng"), "求购单能不能也让 AI 帮我润色一下需求描述，让别人更容易联系我？", now.minusHours(7), true),
                new SupportMessageSeed(ai, "可以，求购单也适合用 AI 补充预算范围、品牌偏好、配件要求和面交方式，这样匹配成功率通常会更高。", now.minusHours(6).plusMinutes(10), true)
            )
        );
    }

    private void createSupportConversation(UserInfo user,
                                           boolean aiAssistantEnabled,
                                           List<SupportMessageSeed> messageSeeds) {
        SupportMessageSeed firstMessage = messageSeeds.get(0);
        SupportMessageSeed lastMessage = messageSeeds.get(messageSeeds.size() - 1);

        int userUnreadCount = 0;
        int adminUnreadCount = 0;
        for (SupportMessageSeed seed : messageSeeds) {
            boolean fromAdminSide = StatusValues.ROLE_ADMIN.equals(seed.sender().getRole());
            if (fromAdminSide) {
                if (!seed.readByCounterparty()) {
                    userUnreadCount += 1;
                }
            } else if (!seed.readByCounterparty()) {
                adminUnreadCount += 1;
            }
        }

        SupportConversation conversation = supportConversationRepository.save(SupportConversation.builder()
            .user(user)
            .createTime(firstMessage.createTime())
            .lastMessageTime(lastMessage.createTime())
            .lastMessagePreview(buildPreview(lastMessage.messageText()))
            .lastSender(lastMessage.sender())
            .userUnreadCount(userUnreadCount)
            .adminUnreadCount(adminUnreadCount)
            .aiAssistantEnabled(aiAssistantEnabled)
            .build());

        for (SupportMessageSeed seed : messageSeeds) {
            supportMessageRepository.save(SupportMessage.builder()
                .conversation(conversation)
                .sender(seed.sender())
                .messageText(seed.messageText())
                .readByCounterparty(seed.readByCounterparty())
                .readTime(seed.readByCounterparty() ? seed.createTime().plusMinutes(5) : null)
                .createTime(seed.createTime())
                .build());
        }
    }

    private void seedNotices(LocalDateTime now, UserInfo admin) {
        systemNoticeRepository.saveAll(List.of(
            SystemNotice.builder()
                .title("演示环境已切换为数据库真实数据")
                .content("当前前端演示看到的用户、商品、订单、评价、举报、客服会话和通知，均由 Oracle 数据库中的真实演示数据提供，不再依赖页面本地写死样例。")
                .noticeType(StatusValues.NOTICE_GENERAL)
                .noticeStatus(StatusValues.NOTICE_ACTIVE)
                .pinned(1)
                .createdBy(admin)
                .createdTime(now.minusDays(2))
                .updatedTime(now.minusDays(2))
                .build(),
            SystemNotice.builder()
                .title("管理员工作台接入 AI 助手")
                .content("发布助手、客服助手、审核建议和卖家画像总结已统一走受控接口。高风险动作仍保持人工确认，AI 只生成建议和摘要。")
                .noticeType(StatusValues.NOTICE_GENERAL)
                .noticeStatus(StatusValues.NOTICE_ACTIVE)
                .pinned(0)
                .createdBy(admin)
                .createdTime(now.minusDays(1).withHour(9).withMinute(30))
                .updatedTime(now.minusDays(1).withHour(9).withMinute(30))
                .build(),
            SystemNotice.builder()
                .title("夜间维护窗口提醒")
                .content("每晚 23:30 至 23:50 会执行统计快照与演示数据巡检。若遇到页面短暂无响应，可稍后刷新。")
                .noticeType(StatusValues.NOTICE_MAINTENANCE)
                .noticeStatus(StatusValues.NOTICE_ACTIVE)
                .pinned(0)
                .createdBy(admin)
                .createdTime(now.minusHours(20))
                .updatedTime(now.minusHours(20))
                .build()
        ));
    }

    private void seedNotifications(LocalDateTime now,
                                   Map<String, UserInfo> users,
                                   Map<String, Product> products) {
        userNotificationRepository.saveAll(List.of(
            UserNotification.builder()
                .user(users.get("zhang"))
                .title("订单已完成")
                .content("你购买的 iPad 相关咨询已记录，若继续协商可到商品详情或聊天页查看。")
                .notificationType(StatusValues.USER_NOTIFICATION_ORDER)
                .relatedId(products.get("ipad9").getProductId())
                .targetPath("/messages")
                .readStatus(0)
                .createTime(now.minusHours(18))
                .build(),
            UserNotification.builder()
                .user(users.get("liu"))
                .title("商品审核需补充材料")
                .content("机械键盘因描述不完整被驳回，请补充键帽磨损、异常按键和配件信息后重新提交。")
                .notificationType(StatusValues.USER_NOTIFICATION_PRODUCT_AUDIT)
                .relatedId(products.get("keyboard").getProductId())
                .targetPath("/publish")
                .readStatus(0)
                .createTime(now.minusHours(6))
                .build(),
            UserNotification.builder()
                .user(users.get("chen"))
                .title("举报处理结果已更新")
                .content("关于 Switch Lite 的举报已转为“待补充说明”，请前往商品页完善续航和配件描述。")
                .notificationType(StatusValues.USER_NOTIFICATION_REPORT)
                .relatedId(products.get("switch_lite").getProductId())
                .targetPath("/support")
                .readStatus(0)
                .createTime(now.minusHours(5))
                .build(),
            UserNotification.builder()
                .user(users.get("zhou"))
                .title("商品正在等待审核")
                .content("你发布的小熊电煮锅还在审核中，建议补充锅盖和内胆近景图，能更快通过。")
                .notificationType(StatusValues.USER_NOTIFICATION_PRODUCT_AUDIT)
                .relatedId(products.get("electric_pot").getProductId())
                .targetPath("/publish")
                .readStatus(1)
                .createTime(now.minusDays(1).withHour(11).withMinute(10))
                .readTime(now.minusDays(1).withHour(11).withMinute(35))
                .build(),
            UserNotification.builder()
                .user(users.get("ma"))
                .title("门票订单已支付，等待转赠")
                .content("你购买的校园音乐节门票已支付成功，当前正在等待卖家完成电子票转赠。")
                .notificationType(StatusValues.USER_NOTIFICATION_ORDER)
                .relatedId(products.get("concert_ticket").getProductId())
                .targetPath("/orders")
                .readStatus(0)
                .createTime(now.minusHours(2))
                .build(),
            UserNotification.builder()
                .user(users.get("huang"))
                .title("卖家画像总结已更新")
                .content("系统已根据最新评价、订单和举报记录刷新你的卖家画像，适合在商品详情页展示。")
                .notificationType(StatusValues.USER_NOTIFICATION_ORDER)
                .relatedId(products.get("airpods2").getProductId())
                .targetPath("/profile")
                .readStatus(0)
                .createTime(now.minusHours(9))
                .build(),
            UserNotification.builder()
                .user(users.get("lin"))
                .title("商品被要求补充参数")
                .content("三脚架因缺少展开高度和承重说明，当前仍在审核中，请补充后重新提交。")
                .notificationType(StatusValues.USER_NOTIFICATION_PRODUCT_AUDIT)
                .relatedId(products.get("camera_tripod").getProductId())
                .targetPath("/publish")
                .readStatus(0)
                .createTime(now.minusHours(20))
                .build(),
            UserNotification.builder()
                .user(users.get("xu"))
                .title("举报处理已完成")
                .content("关于音乐节门票的举报已处理，商品目前可以继续展示，请保持转赠说明完整。")
                .notificationType(StatusValues.USER_NOTIFICATION_REPORT)
                .relatedId(products.get("concert_ticket").getProductId())
                .targetPath("/support")
                .readStatus(1)
                .createTime(now.minusDays(1).withHour(18).withMinute(15))
                .readTime(now.minusDays(1).withHour(19).withMinute(5))
                .build()
        ));
    }

    private String buildPreview(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String normalized = value.trim();
        return normalized.length() <= 80 ? normalized : normalized.substring(0, 80) + "...";
    }

    private record OrderItemSeed(
        Product product,
        int quantity,
        BigDecimal price
    ) {
        private OrderItemSeed(Product product, int quantity, String price) {
            this(product, quantity, new BigDecimal(price));
        }

        private BigDecimal lineTotal() {
            return price.multiply(BigDecimal.valueOf(quantity));
        }
    }

    private record OrderLogSeed(
        String actionType,
        String previousStatus,
        String newStatus,
        String noteText,
        LocalDateTime createTime
    ) {
    }

    private record ChatMessageSeed(
        UserInfo sender,
        String messageType,
        String messageText,
        LocalDateTime createTime,
        boolean readByCounterparty
    ) {
    }

    private record SupportMessageSeed(
        UserInfo sender,
        String messageText,
        LocalDateTime createTime,
        boolean readByCounterparty
    ) {
    }
}
