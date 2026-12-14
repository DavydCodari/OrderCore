package com.davyd.ordercore.order;

import com.davyd.ordercore.order.dto.response.OrderResponse;
import com.davyd.ordercore.order.exception.OrderNotFoundException;
import com.davyd.ordercore.order.exception.OrderCancellationException;
import com.davyd.ordercore.order.exception.OrderDeliveryException;
import com.davyd.ordercore.order.exception.EmptyCartException;
import com.davyd.ordercore.order.exception.InsufficientStockException;
import com.davyd.ordercore.order.exception.ProductUnavailableException;
import com.davyd.ordercore.order.exception.ActiveOrderException;
import com.davyd.ordercore.cart.CartItemRepository;
import com.davyd.ordercore.cart.ShoppingCartRepository;
import com.davyd.ordercore.cart.exception.ShoppingCartNotFoundException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OrderService {
    private static final Duration RESERVATION_DURATION = Duration.ofMinutes(15);
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderMapper orderMapper;
    private final ShoppingCartRepository shoppingCartRepository;
    private final CartItemRepository cartItemRepository;
    private final EntityManager entityManager;

    private static final Set<String> SORT_FIELDS = Set.of("id", "createdAt", "status");

    public OrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                        OrderMapper orderMapper, ShoppingCartRepository shoppingCartRepository,
                        CartItemRepository cartItemRepository, EntityManager entityManager) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.orderMapper = orderMapper;
        this.shoppingCartRepository = shoppingCartRepository;
        this.cartItemRepository = cartItemRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public OrderResponse createOrder(long customerId) {
        var cart = shoppingCartRepository.findForUpdate(customerId)
                .orElseThrow(() -> new ShoppingCartNotFoundException(customerId));
        var cartItems = cartItemRepository.findByShoppingCart_ShoppingCartIdOrderByIdAsc(customerId);
        if (cartItems.isEmpty()) {
            throw new EmptyCartException();
        }
        if (orderRepository.existsByCustomer_IdAndStatus(customerId, OrderStatus.CREATED)) {
            throw new ActiveOrderException();
        }
        cartItems.stream().sorted(Comparator.comparing(item -> item.getProduct().getId())).forEach(item -> {
            var product = item.getProduct();
            entityManager.refresh(product, LockModeType.PESSIMISTIC_WRITE);
            if (!product.isVisible()) {
                throw new ProductUnavailableException(product.getId());
            }
            if (item.getQuantity() > product.getStockQuantity()) {
                throw new InsufficientStockException(product.getId());
            }
            product.reserveStock(item.getQuantity());
        });
        var order = orderRepository.save(Order.withReservation(cart.getCustomer(), Instant.now().plus(RESERVATION_DURATION)));
        List<OrderItem> items = cartItems.stream()
                .map(item -> new OrderItem(item.getProduct(), order, item.getQuantity(), item.getProduct().getPrice()))
                .toList();
        orderItemRepository.saveAll(items);
        orderItemRepository.flush();
        cartItemRepository.deleteItemsFromCart(customerId);
        return orderMapper.toResponse(order, items);
    }

    public OrderResponse getOrder(long currentUserId, long orderId) {
        Order order = orderRepository.findByIdAndCustomer_Id(orderId, currentUserId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        return orderMapper.toResponse(order, orderItemRepository.findByOrder_IdOrderByIdAsc(orderId));
    }

    public Page<OrderResponse> getOrders(Pageable pageable, long currentUserId, OrderStatus status){
        if (status == null){
            return orderRepository.findByCustomer_Id(currentUserId, orderPage(pageable))
                            .map(order -> orderMapper.toResponse(order,
                                 orderItemRepository.findByOrder_IdOrderByIdAsc(order.getId())
            ));
        }

        return orderRepository.findByCustomer_IdAndStatus(currentUserId, status,
                orderPage(pageable)).map(order ->orderMapper.toResponse(order,
                orderItemRepository.findByOrder_IdOrderByIdAsc(order.getId())));
    }

    private Pageable orderPage(Pageable pageable) {
        Sort sort = pageable.getSort();
        for (Sort.Order order : sort) {
            if (!SORT_FIELDS.contains(order.getProperty())) {
                throw new IllegalArgumentException("Unsupported order sort field");
            }
        }
        if (sort.isUnsorted()) {
            sort = Sort.by("id");
        } else if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by("id"));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    @Transactional
    public void cancelOrder(long currentUserId, long orderId) {
        Order order = orderRepository.findOwnedForUpdate(orderId, currentUserId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        if (order.getStatus() != OrderStatus.CREATED) {
            throw new OrderCancellationException();
        }
        closeReservation(order, Instant.now());
    }

    @Transactional
    public void expireReservation(long orderId) {
        Order order = orderRepository.findForUpdate(orderId).orElse(null);
        Instant now = Instant.now();
        if (order != null && order.getStatus() == OrderStatus.CREATED && !order.isPayableAt(now)) {
            closeReservation(order, now);
        }
    }

    private void closeReservation(Order order, Instant now) {
        order.closeReservation(now);
        orderItemRepository.findByOrder_IdOrderByIdAsc(order.getId()).stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .forEach(item -> {
                    var product = item.getProduct();
                    entityManager.refresh(product, LockModeType.PESSIMISTIC_WRITE);
                    product.releaseStock(item.getQuantity());
                });
    }

    @Transactional
    public void confirmDelivery(long currentUserId, long orderId) {
        int updated = orderRepository.confirmDelivery(orderId, currentUserId,
                OrderStatus.PROCESSING, OrderStatus.DELIVERED);
        if (updated == 0) {
            if (!orderRepository.existsByIdAndCustomer_Id(orderId, currentUserId)) {
                throw new OrderNotFoundException(orderId);
            }
            throw new OrderDeliveryException();
        }
    }
}
