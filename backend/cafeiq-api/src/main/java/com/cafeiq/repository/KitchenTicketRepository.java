package com.cafeiq.repository;

import com.cafeiq.model.KitchenTicket;
import com.cafeiq.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface KitchenTicketRepository extends JpaRepository<KitchenTicket, Long> {
    List<KitchenTicket> findAllByOrderByCreatedAtAsc();
    List<KitchenTicket> findByStatusInOrderByCreatedAtAsc(List<OrderStatus> statuses);
    Optional<KitchenTicket> findByOrderId(Long orderId);
    List<KitchenTicket> findByAssignedWaiterIdOrderByCreatedAtDesc(Long waiterId);
}
