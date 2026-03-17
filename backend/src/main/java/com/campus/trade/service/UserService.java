package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.ReviewRepository;
import com.campus.trade.repository.TradeOrderRepository;
import com.campus.trade.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final ReviewRepository reviewRepository;
    private final TradeOrderRepository tradeOrderRepository;
    private final ProductRepository productRepository;
    private final OracleAnalyticsService oracleAnalyticsService;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;

    public UserDtos.UserProfile currentProfile(UserInfo currentUser) {
        UserInfo user = userRepository.findById(currentUser.getUserId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "用户不存在"));
        return toProfile(user);
    }

    @Transactional
    public UserDtos.UserProfile updateProfile(UserInfo currentUser, UserDtos.UpdateProfileRequest request) {
        UserInfo user = userRepository.findById(currentUser.getUserId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "用户不存在"));
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone().trim());
        return toProfile(userRepository.save(user));
    }

    public List<UserDtos.UserProfile> listUsers() {
        return listUsers(null, null, null, null);
    }

    public List<UserDtos.UserProfile> listUsers(String keyword, String role, String sortBy, String sortDir) {
        String normalizedKeyword = keyword == null ? null : keyword.trim().toLowerCase();
        String normalizedRole = role == null ? null : role.trim().toUpperCase();

        return userRepository.findAllByOrderByRegisterTimeDesc()
            .stream()
            .map(this::toProfile)
            .filter(profile -> normalizedRole == null || normalizedRole.isBlank() || normalizedRole.equals(profile.role()))
            .filter(profile -> matchesUserKeyword(profile, normalizedKeyword))
            .sorted(userComparator(sortBy, sortDir))
            .toList();
    }

    @Transactional
    public void changePassword(UserInfo currentUser, UserDtos.ChangePasswordRequest request) {
        UserInfo user = userRepository.findById(currentUser.getUserId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "用户不存在"));
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "旧密码不正确");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "新密码不能与旧密码相同");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        sessionService.revokeAllSessions(user.getUserId(), "密码已修改，旧会话全部失效");
    }

    @Transactional
    public UserDtos.UserProfile updateRole(Long userId, AdminDtos.RoleUpdateRequest request, UserInfo currentUser) {
        String role = request.getRole() == null ? "" : request.getRole().trim().toUpperCase();
        if (!StatusValues.ROLE_USER.equals(role) && !StatusValues.ROLE_ADMIN.equals(role)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "角色只能是 USER 或 ADMIN");
        }
        UserInfo user = userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "用户不存在"));
        if (user.getRole().equals(role)) {
            return toProfile(user);
        }
        if (StatusValues.ROLE_ADMIN.equals(user.getRole())
            && StatusValues.ROLE_USER.equals(role)
            && userRepository.countByRole(StatusValues.ROLE_ADMIN) <= 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "系统至少需要保留一个管理员账号");
        }
        user.setRole(role);
        UserInfo saved = userRepository.save(user);
        sessionService.revokeAllSessions(userId, currentUser.getUserId().equals(userId) ? "角色已变更，请重新登录" : "管理员已调整角色，请重新登录");
        return toProfile(saved);
    }

    public UserDtos.TradeSummary tradeSummary(Long userId) {
        requireUser(userId);
        return new UserDtos.TradeSummary(
            userId,
            oracleAnalyticsService.userTotalTradeAmount(userId),
            tradeOrderRepository.countByBuyerUserId(userId),
            tradeOrderRepository.countByBuyerUserIdAndOrderStatus(userId, StatusValues.ORDER_FINISHED),
            tradeOrderRepository.countSellerOrders(userId),
            productRepository.countBySellerUserId(userId)
        );
    }

    public UserDtos.UserProfile toProfile(UserInfo user) {
        Double rating = reviewRepository.averageSellerRating(user.getUserId());
        return new UserDtos.UserProfile(
            user.getUserId(),
            user.getUsername(),
            user.getEmail(),
            user.getPhone(),
            user.getRole(),
            user.getRegisterTime(),
            roundScore(rating)
        );
    }

    private Double roundScore(Double rating) {
        if (rating == null) {
            return 0D;
        }
        return BigDecimal.valueOf(rating).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private UserInfo requireUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "用户不存在"));
    }

    private boolean matchesUserKeyword(UserDtos.UserProfile profile, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        return contains(profile.username(), keyword)
            || contains(profile.email(), keyword)
            || contains(profile.phone(), keyword);
    }

    private Comparator<UserDtos.UserProfile> userComparator(String sortBy, String sortDir) {
        Comparator<UserDtos.UserProfile> comparator = switch (sortBy == null ? "" : sortBy.trim()) {
            case "username" -> Comparator.comparing(UserDtos.UserProfile::username, String.CASE_INSENSITIVE_ORDER);
            case "role" -> Comparator.comparing(UserDtos.UserProfile::role, String.CASE_INSENSITIVE_ORDER);
            case "rating" -> Comparator.comparing(UserDtos.UserProfile::rating);
            default -> Comparator.comparing(UserDtos.UserProfile::registerTime);
        };
        return "asc".equalsIgnoreCase(sortDir) ? comparator : comparator.reversed();
    }

    private boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase().contains(keyword);
    }
}
