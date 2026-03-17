package com.campus.trade.config;

import com.campus.trade.common.StatusValues;
import com.campus.trade.model.Category;
import com.campus.trade.model.Product;
import com.campus.trade.model.SystemNotice;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.CategoryRepository;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.SystemNoticeRepository;
import com.campus.trade.repository.UserRepository;
import com.campus.trade.service.ProductAuditLogService;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(1)
@RequiredArgsConstructor
public class DatabaseSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final SystemNoticeRepository systemNoticeRepository;
    private final ProductAuditLogService productAuditLogService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        seedCategories();
        UserInfo admin = seedUser("admin", "123456", "admin@campus.com", "13800000000", StatusValues.ROLE_ADMIN);
        UserInfo student = seedUser("student", "123456", "student@campus.com", "13900000000", StatusValues.ROLE_USER);
        seedProducts(admin, student);
        seedNotices(admin);
    }

    private void seedCategories() {
        if (categoryRepository.count() > 0) {
            return;
        }
        List.of("书籍", "电子产品", "生活用品", "服装")
            .forEach(name -> categoryRepository.save(Category.builder().categoryName(name).build()));
    }

    private UserInfo seedUser(String username, String password, String email, String phone, String role) {
        return userRepository.findByUsername(username).orElseGet(() -> userRepository.save(
            UserInfo.builder()
                .username(username)
                .password(passwordEncoder.encode(password))
                .email(email)
                .phone(phone)
                .role(role)
                .build()
        ));
    }

    private void seedProducts(UserInfo admin, UserInfo student) {
        if (productRepository.count() > 0) {
            return;
        }
        List<Category> categories = categoryRepository.findAll();
        if (categories.size() < 2) {
            return;
        }
        Product textbook = productRepository.save(Product.builder()
            .productName("高等数学教材")
            .description("九成新，附带笔记，适合大一新生。")
            .price(new BigDecimal("28.00"))
            .seller(student)
            .category(categories.get(0))
            .status(StatusValues.PRODUCT_ON_SALE)
            .auditComment("初始化上架")
            .build());
        productAuditLogService.record(textbook, admin, "SEED", null, textbook.getStatus(), textbook.getAuditComment());

        Product keyboard = productRepository.save(Product.builder()
            .productName("二手机械键盘")
            .description("宿舍自用，功能正常，适合办公和编程。")
            .price(new BigDecimal("120.00"))
            .seller(admin)
            .category(categories.get(1))
            .status(StatusValues.PRODUCT_PENDING)
            .auditComment("等待管理员审核")
            .build());
        productAuditLogService.record(keyboard, admin, "SEED", null, keyboard.getStatus(), keyboard.getAuditComment());
    }

    private void seedNotices(UserInfo admin) {
        if (systemNoticeRepository.count() > 0) {
            return;
        }
        systemNoticeRepository.save(SystemNotice.builder()
            .title("平台试运行公告")
            .content("当前系统已切换为 Oracle 11g 持久化模式，商品、订单、举报、审核日志、登录会话和系统公告均写入数据库。")
            .noticeType(StatusValues.NOTICE_GENERAL)
            .noticeStatus(StatusValues.NOTICE_ACTIVE)
            .pinned(1)
            .createdBy(admin)
            .build());
    }
}
