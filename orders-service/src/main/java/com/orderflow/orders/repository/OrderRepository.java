package com.orderflow.orders.repository;

import com.orderflow.orders.domain.entity.Order;
import com.orderflow.orders.domain.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = {"user", "items", "items.product"})
    Optional<Order> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"user", "items", "items.product"})
    Optional<Order> findWithDetailsByOrderCode(String orderCode);

    @EntityGraph(attributePaths = {"user"})
    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"user"})
    Page<Order> findByUserId(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = {"user"})
    Page<Order> findByStatusAndUserId(OrderStatus status, Long userId, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"user"})
    Page<Order> findAll(Pageable pageable);
}
