package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.TradeOrderRepository;
import com.campus.trade.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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
    private final TradeOrderRepository tradeOrderRepository;
    private final ProductRepository productRepository;
    private final OracleAnalyticsService oracleAnalyticsService;
    private final SellerRatingService sellerRatingService;
    private final SellerReputationInsightService sellerReputationInsightService;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;

    public UserDtos.UserProfile currentProfile(UserInfo currentUser) {
        UserInfo user = userRepository.findById(currentUser.getUserId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "用户不存在"));
        return toProfileWithAiInsight(user);
    }

    @Transactional
    public UserDtos.UserProfile updateProfile(UserInfo currentUser, UserDtos.UpdateProfileRequest request) {
        UserInfo user = userRepository.findById(currentUser.getUserId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "用户不存在"));
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone().trim());
        return toProfileWithAiInsight(userRepository.save(user));
    }

    public List<UserDtos.UserProfile> listUsers() {
        return listUsers(null, null, null, null);
    }

    public List<UserDtos.UserProfile> listUsers(String keyword, String role, String sortBy, String sortDir) {
        return listUsers(keyword, role, sortBy, sortDir, null, null);
    }

    public List<UserDtos.UserProfile> listUsers(String keyword,
                                                String role,
                                                String sortBy,
                                                String sortDir,
                                                LocalDateTime startTime,
                                                LocalDateTime endTime) {
        TimeRangeFilterSupport.validate(startTime, endTime);
        String normalizedKeyword = keyword == null ? null : keyword.trim().toLowerCase();
        String normalizedRole = role == null ? null : role.trim().toUpperCase();
        List<UserInfo> users = userRepository.findAllByOrderByRegisterTimeDesc();
        Map<Long, SellerRatingService.SellerRatingSummary> ratingSummaries = sellerRatingService.summariesForSellers(
            users.stream().map(UserInfo::getUserId).toList()
        );
        boolean ascending = "asc".equalsIgnoreCase(sortDir);

        return users
            .stream()
            .map(user -> toProfile(user, ratingSummaries.get(user.getUserId())))
            .filter(profile -> normalizedRole == null || normalizedRole.isBlank() || normalizedRole.equals(profile.role()))
            .filter(profile -> matchesUserKeyword(profile, normalizedKeyword))
            .filter(profile -> matchesRegisterTime(profile, startTime, endTime))
            .sorted(userComparator(sortBy, ascending))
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
        return toProfile(user, sellerRatingService.summaryForSeller(user.getUserId()), false);
    }

    public UserDtos.UserProfile toProfileWithAiInsight(UserInfo user) {
        return toProfile(user, sellerRatingService.summaryForSeller(user.getUserId()), true);
    }

    private UserDtos.UserProfile toProfile(UserInfo user, SellerRatingService.SellerRatingSummary ratingSummary) {
        return toProfile(user, ratingSummary, false);
    }

    private UserDtos.UserProfile toProfile(UserInfo user,
                                           SellerRatingService.SellerRatingSummary ratingSummary,
                                           boolean includeAiInsight) {
        SellerRatingService.SellerRatingSummary effectiveSummary = ratingSummary == null
            ? SellerRatingService.SellerRatingSummary.empty()
            : ratingSummary;
        SellerReputationInsightService.SellerReputationInsight insight = includeAiInsight
            ? sellerReputationInsightService.enrich(user, effectiveSummary)
            : SellerReputationInsightService.SellerReputationInsight.fromSummary(effectiveSummary);
        UserDtos.ReputationSummary reputation = new UserDtos.ReputationSummary(
            effectiveSummary.rating(),
            effectiveSummary.ratingCount(),
            effectiveSummary.descriptionMatchRating(),
            effectiveSummary.communicationRating(),
            effectiveSummary.punctualityRating(),
            effectiveSummary.positiveReviewCount(),
            effectiveSummary.positiveReviewRate(),
            effectiveSummary.lowRatingReviewCount(),
            effectiveSummary.lowRatingReviewRate(),
            effectiveSummary.sellerOrderCount(),
            effectiveSummary.completedTradeCount(),
            effectiveSummary.cancelledOrderCount(),
            effectiveSummary.completionRate(),
            effectiveSummary.cancellationRate(),
            effectiveSummary.publishedProductCount(),
            effectiveSummary.saleListingCount(),
            effectiveSummary.wantedListingCount(),
            effectiveSummary.onSaleProductCount(),
            effectiveSummary.soldOutProductCount(),
            effectiveSummary.totalSaleQuantity(),
            effectiveSummary.totalSoldQuantity(),
            effectiveSummary.inventorySellThroughRate(),
            effectiveSummary.approvedReportedProductCount(),
            effectiveSummary.reportRate(),
            effectiveSummary.disputeFreeRate(),
            effectiveSummary.trustScore(),
            effectiveSummary.profileLevel(),
            effectiveSummary.evidenceLevel(),
            insight.summaryText(),
            insight.strengths(),
            insight.watchouts(),
            insight.aiEnhanced(),
            insight.aiModel()
        );
        return new UserDtos.UserProfile(
            user.getUserId(),
            user.getUsername(),
            user.getEmail(),
            user.getPhone(),
            user.getRole(),
            user.getRegisterTime(),
            effectiveSummary.rating(),
            effectiveSummary.ratingCount(),
            reputation
        );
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

    private boolean matchesRegisterTime(UserDtos.UserProfile profile, LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime == null && endTime == null) {
            return true;
        }
        return TimeRangeFilterSupport.contains(profile.registerTime(), startTime, endTime);
    }

    private Comparator<UserDtos.UserProfile> userComparator(String sortBy, boolean ascending) {
        String normalizedSortKey = sortBy == null ? "" : sortBy.trim();
        Comparator<UserDtos.UserProfile> comparator = switch (sortBy == null ? "" : sortBy.trim()) {
            case "username" -> Comparator.comparing(UserDtos.UserProfile::username, String.CASE_INSENSITIVE_ORDER);
            case "role" -> Comparator.comparing(UserDtos.UserProfile::role, String.CASE_INSENSITIVE_ORDER);
            case "rating" -> ratingComparator(ascending);
            default -> Comparator.comparing(UserDtos.UserProfile::registerTime);
        };
        if ("rating".equalsIgnoreCase(normalizedSortKey)) {
            return comparator;
        }
        return ascending ? comparator : comparator.reversed();
    }

    private Comparator<UserDtos.UserProfile> ratingComparator(boolean ascending) {
        Comparator<Double> ratingValueComparator = ascending
            ? Comparator.nullsLast(Comparator.naturalOrder())
            : Comparator.nullsLast(Comparator.reverseOrder());
        return Comparator
            .comparing((UserDtos.UserProfile profile) -> profile.rating() == null)
            .thenComparing(UserDtos.UserProfile::rating, ratingValueComparator)
            .thenComparing(UserDtos.UserProfile::ratingCount, Comparator.reverseOrder())
            .thenComparing(UserDtos.UserProfile::registerTime, Comparator.reverseOrder());
    }

    private boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase().contains(keyword);
    }
}
