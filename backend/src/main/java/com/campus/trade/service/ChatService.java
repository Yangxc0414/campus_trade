package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.ChatDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.ChatConversation;
import com.campus.trade.model.ChatMessage;
import com.campus.trade.model.Product;
import com.campus.trade.model.TradeOrder;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.ChatConversationRepository;
import com.campus.trade.repository.ChatMessageRepository;
import com.campus.trade.repository.ProductRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatService {

    private final ChatConversationRepository chatConversationRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;
    private final OrderService orderService;
    private final UserService userService;

    public List<ChatDtos.ConversationSummary> listConversations(UserInfo currentUser) {
        return chatConversationRepository.findForUser(currentUser.getUserId())
            .stream()
            .filter(this::isSupportedConversation)
            .map(conversation -> toSummary(conversation, currentUser))
            .toList();
    }

    @Transactional
    public Optional<ChatDtos.ConversationDetail> currentConversationByProduct(Long productId, UserInfo currentUser) {
        Product product = requireVisibleProduct(productId, currentUser);
        if (!canInitiateProductChat(product, currentUser)) {
            return Optional.empty();
        }
        if (product.getSeller().getUserId().equals(currentUser.getUserId())) {
            return Optional.empty();
        }
        ConversationParticipants participants = conversationParticipants(product, currentUser);
        Optional<ChatConversation> conversation = findConversation(
            productId,
            participants.buyer().getUserId(),
            participants.seller().getUserId()
        );
        if (conversation.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(loadConversationDetail(conversation.get(), currentUser));
    }

    @Transactional
    public ChatDtos.ConversationDetail conversationDetail(Long conversationId, UserInfo currentUser) {
        ChatConversation conversation = requireConversation(conversationId, currentUser);
        return loadConversationDetail(conversation, currentUser);
    }

    @Transactional
    public ChatDtos.ConversationDetail contactSeller(Long productId,
                                                     UserInfo currentUser,
                                                     ChatDtos.ContactSellerRequest request) {
        Product product = requireVisibleProduct(productId, currentUser);
        validateChatBuyer(currentUser);
        validateChatSeller(product);
        if (product.getSeller().getUserId().equals(currentUser.getUserId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前商品是你自己发布的，不能发起联系");
        }

        ConversationParticipants participants = conversationParticipants(product, currentUser);
        ChatConversation conversation = findConversation(
            productId,
            participants.buyer().getUserId(),
            participants.seller().getUserId()
        ).orElseGet(() -> createConversation(product, participants));

        List<ChatMessage> existingMessages = chatMessageRepository.findConversationMessages(conversation.getConversationId());
        if (existingMessages.isEmpty()) {
            appendProductCardMessage(conversation, currentUser, product);
            String openingMessage = normalizeOptionalText(request == null ? null : request.getMessage());
            if (openingMessage != null) {
                appendTextMessage(conversation, currentUser, openingMessage);
            }
        }

        return loadConversationDetail(conversation, currentUser);
    }

    @Transactional
    public ChatDtos.ConversationDetail sendMessage(Long conversationId,
                                                   UserInfo currentUser,
                                                   ChatDtos.ChatMessageCreateRequest request) {
        ChatConversation conversation = requireConversation(conversationId, currentUser);
        appendTextMessage(conversation, currentUser, request.getMessage().trim());
        return loadConversationDetail(conversation, currentUser);
    }

    @Transactional
    public ChatDtos.ConversationDetail createOffer(Long conversationId,
                                                   UserInfo currentUser,
                                                   ChatDtos.OfferCreateRequest request) {
        ChatConversation conversation = requireConversation(conversationId, currentUser);
        ChatMessage parent = null;
        if (request.getParentMessageId() != null) {
            parent = requireOfferMessage(request.getParentMessageId(), currentUser);
            if (!parent.getConversation().getConversationId().equals(conversation.getConversationId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "还价卡必须基于当前会话中的报价");
            }
            if (parent.getSender().getUserId().equals(currentUser.getUserId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "不能对自己发出的报价继续还价");
            }
            if (!isPendingOffer(parent)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "当前报价已处理，无法继续还价");
            }
        }

        Product product = resolveOfferProduct(conversation, request.getProductId(), parent);
        int quantity = normalizeOfferQuantity(product, request.getQuantity());
        supersedePendingOffers(conversation.getConversationId());
        appendOfferMessage(
            conversation,
            currentUser,
            product,
            normalizeOfferPrice(request.getPrice()),
            quantity,
            normalizeOptionalText(request.getNote()),
            request.getParentMessageId()
        );
        return loadConversationDetail(conversation, currentUser);
    }

    @Transactional
    public ChatDtos.ConversationDetail acceptOffer(Long messageId, UserInfo currentUser) {
        ChatMessage offerMessage = requireOfferMessage(messageId, currentUser);
        ChatConversation conversation = offerMessage.getConversation();
        Product product = requireNegotiationProduct(conversation, offerProductId(offerMessage, conversation));
        if (offerMessage.getSender().getUserId().equals(currentUser.getUserId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能确认自己发出的报价");
        }
        if (!isPendingOffer(offerMessage)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前报价已处理，无法再次确认");
        }

        supersedePendingOffers(conversation.getConversationId(), offerMessage.getMessageId());
        TradeOrder order = orderService.createNegotiatedOrder(
            currentUser,
            conversation.getBuyer(),
            product,
            offerMessage.getOfferPrice(),
            safeOfferQuantity(offerMessage),
            normalizeOptionalText(offerMessage.getMessageText())
        );
        offerMessage.setOfferStatus(StatusValues.CHAT_OFFER_ACCEPTED);
        offerMessage.setOfferOrderId(order.getOrderId());
        chatMessageRepository.save(offerMessage);
        appendSystemMessage(conversation, currentUser, buildOfferAcceptedMessage(order, currentUser));
        return loadConversationDetail(conversation, currentUser);
    }

    @Transactional
    public ChatDtos.ConversationDetail rejectOffer(Long messageId, UserInfo currentUser) {
        ChatMessage offerMessage = requireOfferMessage(messageId, currentUser);
        ChatConversation conversation = offerMessage.getConversation();
        requireNegotiationProduct(conversation, offerProductId(offerMessage, conversation));
        if (offerMessage.getSender().getUserId().equals(currentUser.getUserId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能拒绝自己发出的报价");
        }
        if (!isPendingOffer(offerMessage)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前报价已处理，无法再次拒绝");
        }

        offerMessage.setOfferStatus(StatusValues.CHAT_OFFER_REJECTED);
        chatMessageRepository.save(offerMessage);
        appendSystemMessage(conversation, currentUser, "已拒绝当前报价，可继续发送新的报价或还价。");
        return loadConversationDetail(conversation, currentUser);
    }

    private ChatDtos.ConversationDetail loadConversationDetail(ChatConversation conversation, UserInfo currentUser) {
        List<ChatMessage> messages = chatMessageRepository.findConversationMessages(conversation.getConversationId());
        markConversationRead(conversation, currentUser, messages);
        return new ChatDtos.ConversationDetail(
            toSummary(conversation, currentUser),
            listNegotiableProducts(conversation),
            messages.stream().map(message -> toMessageView(message, currentUser)).toList()
        );
    }

    private Product requireVisibleProduct(Long productId, UserInfo currentUser) {
        Product product = productService.requireProduct(productId);
        if (!canViewProduct(product, currentUser)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "商品不存在或当前不可联系");
        }
        return product;
    }

    private boolean canInitiateProductChat(Product product, UserInfo currentUser) {
        return currentUser != null
            && isMarketplaceUser(currentUser)
            && productService.hasMarketplaceSeller(product)
            && !product.getSeller().getUserId().equals(currentUser.getUserId());
    }

    private boolean canViewProduct(Product product, UserInfo currentUser) {
        if (StatusValues.PRODUCT_ON_SALE.equals(product.getStatus())
            || StatusValues.PRODUCT_SOLD.equals(product.getStatus())) {
            return true;
        }
        return currentUser != null
            && (isAdmin(currentUser) || product.getSeller().getUserId().equals(currentUser.getUserId()));
    }

    private ConversationParticipants conversationParticipants(Product product, UserInfo currentUser) {
        if (productService.isWantedListing(product)) {
            return new ConversationParticipants(product.getSeller(), currentUser);
        }
        return new ConversationParticipants(currentUser, product.getSeller());
    }

    private Optional<ChatConversation> findConversation(Long productId, Long buyerId, Long sellerId) {
        return chatConversationRepository.findByProductAndParticipants(productId, buyerId, sellerId)
            .stream()
            .findFirst();
    }

    @Transactional
    protected ChatConversation createConversation(Product product, ConversationParticipants participants) {
        try {
            LocalDateTime now = LocalDateTime.now();
            return chatConversationRepository.save(ChatConversation.builder()
                .product(product)
                .buyer(participants.buyer())
                .seller(participants.seller())
                .createTime(now)
                .lastMessageTime(now)
                .lastMessageType(StatusValues.CHAT_MESSAGE_SYSTEM)
                .lastMessagePreview("已创建商品咨询会话")
                .buyerUnreadCount(0)
                .sellerUnreadCount(0)
                .build());
        } catch (DataIntegrityViolationException exception) {
            return findConversation(
                product.getProductId(),
                participants.buyer().getUserId(),
                participants.seller().getUserId()
            )
                .orElseThrow(() -> exception);
        }
    }

    @Transactional
    protected void appendProductCardMessage(ChatConversation conversation, UserInfo sender, Product product) {
        LocalDateTime now = LocalDateTime.now();
        ChatMessage message = ChatMessage.builder()
            .conversation(conversation)
            .sender(sender)
            .messageType(StatusValues.CHAT_MESSAGE_PRODUCT_CARD)
            .shareProductId(product.getProductId())
            .shareProductName(product.getProductName())
            .shareProductPrice(product.getPrice())
            .shareProductStatus(product.getStatus())
            .shareCategoryName(product.getCategory().getCategoryName())
            .createTime(now)
            .readByCounterparty(Boolean.FALSE)
            .build();

        updateConversationOnNewMessage(
            conversation,
            sender,
            StatusValues.CHAT_MESSAGE_PRODUCT_CARD,
            "[商品] " + product.getProductName(),
            now
        );
        chatMessageRepository.save(message);
        chatConversationRepository.save(conversation);
    }

    @Transactional
    protected void appendTextMessage(ChatConversation conversation, UserInfo sender, String messageText) {
        LocalDateTime now = LocalDateTime.now();
        ChatMessage message = ChatMessage.builder()
            .conversation(conversation)
            .sender(sender)
            .messageType(StatusValues.CHAT_MESSAGE_TEXT)
            .messageText(messageText)
            .createTime(now)
            .readByCounterparty(Boolean.FALSE)
            .build();

        updateConversationOnNewMessage(
            conversation,
            sender,
            StatusValues.CHAT_MESSAGE_TEXT,
            buildTextPreview(messageText),
            now
        );
        chatMessageRepository.save(message);
        chatConversationRepository.save(conversation);
    }

    @Transactional
    protected void appendSystemMessage(ChatConversation conversation, UserInfo sender, String messageText) {
        LocalDateTime now = LocalDateTime.now();
        ChatMessage message = ChatMessage.builder()
            .conversation(conversation)
            .sender(sender)
            .messageType(StatusValues.CHAT_MESSAGE_SYSTEM)
            .messageText(messageText)
            .createTime(now)
            .readByCounterparty(Boolean.FALSE)
            .build();

        updateConversationOnNewMessage(
            conversation,
            sender,
            StatusValues.CHAT_MESSAGE_SYSTEM,
            buildTextPreview(messageText),
            now
        );
        chatMessageRepository.save(message);
        chatConversationRepository.save(conversation);
    }

    @Transactional
    protected void appendOfferMessage(ChatConversation conversation,
                                      UserInfo sender,
                                      Product product,
                                      BigDecimal offerPrice,
                                      int offerQuantity,
                                      String noteText,
                                      Long parentMessageId) {
        LocalDateTime now = LocalDateTime.now();
        ChatMessage message = ChatMessage.builder()
            .conversation(conversation)
            .sender(sender)
            .messageType(StatusValues.CHAT_MESSAGE_OFFER_CARD)
            .messageText(noteText)
            .offerPrice(offerPrice)
            .offerProductId(product.getProductId())
            .offerProductName(product.getProductName())
            .offerQuantity(offerQuantity)
            .offerStatus(StatusValues.CHAT_OFFER_PENDING)
            .offerParentMessageId(parentMessageId)
            .createTime(now)
            .readByCounterparty(Boolean.FALSE)
            .build();

        updateConversationOnNewMessage(
            conversation,
            sender,
            StatusValues.CHAT_MESSAGE_OFFER_CARD,
            buildOfferPreview(product.getProductName(), offerPrice, offerQuantity),
            now
        );
        chatMessageRepository.save(message);
        chatConversationRepository.save(conversation);
    }

    private void updateConversationOnNewMessage(ChatConversation conversation,
                                                UserInfo sender,
                                                String messageType,
                                                String preview,
                                                LocalDateTime now) {
        conversation.setLastMessageTime(now);
        conversation.setLastMessageType(messageType);
        conversation.setLastMessagePreview(preview);
        conversation.setLastSender(sender);

        boolean senderIsBuyer = conversation.getBuyer().getUserId().equals(sender.getUserId());
        if (senderIsBuyer) {
            conversation.setBuyerUnreadCount(0);
            conversation.setSellerUnreadCount(safeCount(conversation.getSellerUnreadCount()) + 1);
        } else {
            conversation.setSellerUnreadCount(0);
            conversation.setBuyerUnreadCount(safeCount(conversation.getBuyerUnreadCount()) + 1);
        }
    }

    private void markConversationRead(ChatConversation conversation,
                                      UserInfo currentUser,
                                      List<ChatMessage> messages) {
        boolean currentIsBuyer = conversation.getBuyer().getUserId().equals(currentUser.getUserId());
        boolean changed = false;
        LocalDateTime readTime = null;

        for (ChatMessage message : messages) {
            if (message.getSender().getUserId().equals(currentUser.getUserId())
                || Boolean.TRUE.equals(message.getReadByCounterparty())) {
                continue;
            }
            if (readTime == null) {
                readTime = LocalDateTime.now();
            }
            message.setReadByCounterparty(Boolean.TRUE);
            message.setReadTime(readTime);
            changed = true;
        }

        if (currentIsBuyer) {
            if (safeCount(conversation.getBuyerUnreadCount()) > 0) {
                conversation.setBuyerUnreadCount(0);
                changed = true;
            }
        } else if (safeCount(conversation.getSellerUnreadCount()) > 0) {
            conversation.setSellerUnreadCount(0);
            changed = true;
        }

        if (changed) {
            chatConversationRepository.save(conversation);
        }
    }

    private List<ChatDtos.ProductSummary> listNegotiableProducts(ChatConversation conversation) {
        Long sellerId = conversation.getSeller().getUserId();
        Long currentProductId = conversation.getProduct().getProductId();
        return productRepository.search(
                StatusValues.PRODUCT_ON_SALE,
                StatusValues.PRODUCT_LISTING_SALE,
                null,
                sellerId,
                null
            ).stream()
            .filter(productService::hasMarketplaceSeller)
            .filter(product -> productService.availableQuantity(product) > 0)
            .sorted(
                Comparator.comparing((Product product) -> !product.getProductId().equals(currentProductId))
                    .thenComparing(Product::getCreateTime, Comparator.reverseOrder())
            )
            .map(this::toProductSummary)
            .toList();
    }

    private Product resolveOfferProduct(ChatConversation conversation, Long requestedProductId, ChatMessage parentOffer) {
        Long productId = requestedProductId;
        if (parentOffer != null) {
            Long parentProductId = offerProductId(parentOffer, conversation);
            if (productId != null && !productId.equals(parentProductId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "还价时不能切换议价商品");
            }
            productId = parentProductId;
        }
        if (productId == null) {
            productId = conversation.getProduct().getProductId();
        }
        return requireNegotiationProduct(conversation, productId);
    }

    private Product requireNegotiationProduct(ChatConversation conversation, Long productId) {
        Product product = productService.requireProductForUpdate(productId);
        if (!conversation.getSeller().getUserId().equals(product.getSeller().getUserId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "议价商品必须来自当前卖家的发布列表");
        }
        if (!productService.hasMarketplaceSeller(product) || !productService.isSaleListing(product)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前选择的商品不支持聊天内议价");
        }
        if (!StatusValues.PRODUCT_ON_SALE.equals(product.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前选择的商品已无法继续议价");
        }
        if (productService.availableQuantity(product) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前选择的商品库存不足，无法继续议价");
        }
        return product;
    }

    private Long offerProductId(ChatMessage message, ChatConversation conversation) {
        if (message.getOfferProductId() != null) {
            return message.getOfferProductId();
        }
        return conversation.getProduct().getProductId();
    }

    private String offerProductName(ChatMessage message, ChatConversation conversation) {
        if (StringUtils.hasText(message.getOfferProductName())) {
            return message.getOfferProductName().trim();
        }
        return conversation.getProduct().getProductName();
    }

    private ChatMessage requireOfferMessage(Long messageId, UserInfo currentUser) {
        ChatMessage message = chatMessageRepository.findByMessageId(messageId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "议价卡不存在"));
        if (!isParticipant(message.getConversation(), currentUser) || !isSupportedConversation(message.getConversation())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "议价卡不存在或无权操作");
        }
        if (!StatusValues.CHAT_MESSAGE_OFFER_CARD.equals(message.getMessageType())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前消息不是议价卡");
        }
        return message;
    }

    private void supersedePendingOffers(Long conversationId) {
        supersedePendingOffers(conversationId, null);
    }

    private void supersedePendingOffers(Long conversationId, Long keepMessageId) {
        List<ChatMessage> activeOffers = chatMessageRepository.findConversationOfferMessages(
            conversationId,
            StatusValues.CHAT_MESSAGE_OFFER_CARD,
            StatusValues.CHAT_OFFER_PENDING
        );
        activeOffers.stream()
            .filter(message -> keepMessageId == null || !message.getMessageId().equals(keepMessageId))
            .forEach(message -> message.setOfferStatus(StatusValues.CHAT_OFFER_SUPERSEDED));
        if (!activeOffers.isEmpty()) {
            chatMessageRepository.saveAll(activeOffers);
        }
    }

    private ChatConversation requireConversation(Long conversationId, UserInfo currentUser) {
        ChatConversation conversation = chatConversationRepository.findByConversationId(conversationId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "聊天会话不存在"));
        if (!isParticipant(conversation, currentUser) || !isSupportedConversation(conversation)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "聊天会话不存在或无权查看");
        }
        return conversation;
    }

    private boolean isParticipant(ChatConversation conversation, UserInfo currentUser) {
        return conversation.getBuyer().getUserId().equals(currentUser.getUserId())
            || conversation.getSeller().getUserId().equals(currentUser.getUserId());
    }

    private boolean isAdmin(UserInfo currentUser) {
        return currentUser != null && StatusValues.ROLE_ADMIN.equals(currentUser.getRole());
    }

    private boolean isMarketplaceUser(UserInfo currentUser) {
        return currentUser != null && StatusValues.ROLE_USER.equals(currentUser.getRole());
    }

    private void validateChatBuyer(UserInfo currentUser) {
        if (!isMarketplaceUser(currentUser)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "管理员账号不能直接联系商家，请使用普通用户账号测试交易流程");
        }
    }

    private void validateChatSeller(Product product) {
        if (!productService.hasMarketplaceSeller(product)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前商品不是普通用户发布，暂不支持联系商家");
        }
    }

    private boolean isSupportedConversation(ChatConversation conversation) {
        return conversation != null
            && isMarketplaceUser(conversation.getBuyer())
            && isMarketplaceUser(conversation.getSeller())
            && conversation.getProduct() != null
            && conversation.getProduct().getSeller() != null
            && (
                productService.isWantedListing(conversation.getProduct())
                    ? conversation.getProduct().getSeller().getUserId().equals(conversation.getBuyer().getUserId())
                    : conversation.getProduct().getSeller().getUserId().equals(conversation.getSeller().getUserId())
            );
    }

    private ChatDtos.ConversationSummary toSummary(ChatConversation conversation, UserInfo currentUser) {
        boolean currentIsBuyer = conversation.getBuyer().getUserId().equals(currentUser.getUserId());
        UserInfo peer = currentIsBuyer ? conversation.getSeller() : conversation.getBuyer();
        UserDtos.UserProfile peerProfile = userService.toProfile(peer);

        return new ChatDtos.ConversationSummary(
            conversation.getConversationId(),
            toProductSummary(conversation.getProduct()),
            new ChatDtos.ParticipantView(
                peer.getUserId(),
                peer.getUsername(),
                peerProfile.rating(),
                peerProfile.ratingCount()
            ),
            currentIsBuyer ? StatusValues.CHAT_ROLE_BUYER : StatusValues.CHAT_ROLE_SELLER,
            currentIsBuyer ? StatusValues.CHAT_ROLE_SELLER : StatusValues.CHAT_ROLE_BUYER,
            conversation.getCreateTime(),
            conversation.getLastMessageTime(),
            conversation.getLastMessageType(),
            conversation.getLastMessagePreview(),
            currentIsBuyer ? safeCount(conversation.getBuyerUnreadCount()) : safeCount(conversation.getSellerUnreadCount())
        );
    }

    private ChatDtos.ChatMessageView toMessageView(ChatMessage message, UserInfo currentUser) {
        return new ChatDtos.ChatMessageView(
            message.getMessageId(),
            message.getMessageType(),
            message.getMessageText(),
            message.getCreateTime(),
            message.getSender().getUserId(),
            message.getSender().getUsername(),
            message.getSender().getUserId().equals(currentUser.getUserId()),
            Boolean.TRUE.equals(message.getReadByCounterparty()),
            message.getReadTime(),
            message.getShareProductId() == null
                ? null
                : new ChatDtos.ProductShareSnapshot(
                    message.getShareProductId(),
                    message.getShareProductName(),
                    message.getShareProductPrice(),
                    message.getShareProductStatus(),
                    message.getShareCategoryName()
                ),
            message.getOfferPrice() == null
                ? null
                : new ChatDtos.NegotiationCardView(
                    offerProductId(message, message.getConversation()),
                    offerProductName(message, message.getConversation()),
                    message.getOfferPrice(),
                    safeOfferQuantity(message),
                    message.getOfferStatus(),
                    message.getOfferParentMessageId(),
                    message.getOfferOrderId()
                )
        );
    }

    private ChatDtos.ProductSummary toProductSummary(Product product) {
        return new ChatDtos.ProductSummary(
            product.getProductId(),
            product.getProductName(),
            product.getPrice(),
            product.getStatus(),
            product.getListingType(),
            product.getCategory().getCategoryId(),
            product.getCategory().getCategoryName(),
            productService.isSingleItem(product),
            productService.availableQuantity(product)
        );
    }

    private record ConversationParticipants(UserInfo buyer, UserInfo seller) {
    }

    private int safeCount(Integer value) {
        return value == null ? 0 : value;
    }

    private int safeOfferQuantity(ChatMessage message) {
        return message.getOfferQuantity() == null ? 1 : message.getOfferQuantity();
    }

    private String normalizeOptionalText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private BigDecimal normalizeOfferPrice(BigDecimal value) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "议价价格必须大于 0");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private int normalizeOfferQuantity(Product product, Integer value) {
        int quantity = value == null ? 1 : value;
        if (quantity < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "议价数量至少为 1");
        }
        if (productService.isSingleItem(product) && quantity != 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "单件商品只能议价 1 件");
        }
        if (quantity > productService.availableQuantity(product)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "议价数量不能超过当前剩余可售数量");
        }
        return quantity;
    }

    private boolean isPendingOffer(ChatMessage message) {
        return StatusValues.CHAT_MESSAGE_OFFER_CARD.equals(message.getMessageType())
            && StatusValues.CHAT_OFFER_PENDING.equals(message.getOfferStatus());
    }

    private String buildOfferPreview(String productName, BigDecimal offerPrice, int offerQuantity) {
        String normalizedProductName = StringUtils.hasText(productName) ? productName.trim() + " " : "";
        return "[议价] " + normalizedProductName + "¥" + offerPrice.setScale(2, RoundingMode.HALF_UP).toPlainString() + " x" + offerQuantity;
    }

    private String buildOfferAcceptedMessage(TradeOrder order, UserInfo currentUser) {
        if (order.getBuyer().getUserId().equals(currentUser.getUserId())) {
            return "已接受本次议价，系统已生成订单 #" + order.getOrderId() + "，请尽快完成支付。";
        }
        return "已接受本次议价，系统已生成订单 #" + order.getOrderId() + "，待买家支付。";
    }

    private String buildTextPreview(String value) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.length() <= 36) {
            return normalized;
        }
        return normalized.substring(0, 36) + "...";
    }
}
