
package com.armshop.arm.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "order_status_history")
public class OrderStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Enumerated(EnumType.STRING)
    private Order.Status previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Order.Status newStatus;

    @Column(nullable = false)
    private LocalDateTime changedAt;

    @PrePersist
    protected void onCreate() {
        changedAt = LocalDateTime.now();
    }

    public OrderStatusHistory() {
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public void setOrder(Order order) {
        this.order = order;
    }

    public Order.Status getPreviousStatus() {
        return previousStatus;
    }

    public void setPreviousStatus(Order.Status previousStatus) {
        this.previousStatus = previousStatus;
    }

    public Order.Status getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(Order.Status newStatus) {
        this.newStatus = newStatus;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }
}
