package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.order.Order;
import com.primeshop.order.OrderRepo;
import com.primeshop.order.OrderService;
import com.primeshop.order.OrderStatus;
import com.primeshop.user.User;
import com.primeshop.user.UserRepo;
import com.primeshop.wallet.PaymentRequest;
import com.primeshop.wallet.WalletServiceImpl;
import com.primeshop.wallet.WalletTransaction;
import com.primeshop.wallet.WalletTransactionRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WalletServiceImplTest {
    @Mock
    private UserRepo userRepository;

    @Mock
    private WalletTransactionRepository walletTransactionRepository;

    @Mock
    private OrderRepo orderRepository;

    @Mock
    private OrderService orderService;

    @InjectMocks
    private WalletServiceImpl walletService;

    @Test
    void payOrderDeductsBalanceAwardsPointsAndUpdatesOrder() {
        User user = new User();
        user.setWalletBalance(1000.0);
        user.setPoint(5.0);
        Order order = new Order();
        order.setId(18L);
        when(orderRepository.findById(18L)).thenReturn(Optional.of(order));
        when(userRepository.findById(3L)).thenReturn(Optional.of(user));

        PaymentRequest request = new PaymentRequest();
        request.setOrderId(18L);
        request.setAmount(200.0);

        walletService.payOrder(3L, request);

        assertEquals(800.0, user.getWalletBalance());
        assertEquals(25.0, user.getPoint());
        verify(userRepository).save(user);
        verify(orderService).updateOrderStatus(eq(18L), eq(OrderStatus.PAID));
        ArgumentCaptor<WalletTransaction> transactionCaptor =
            ArgumentCaptor.forClass(WalletTransaction.class);
        verify(walletTransactionRepository).save(transactionCaptor.capture());
        assertEquals(3L, transactionCaptor.getValue().getUserId());
        assertEquals(-200.0, transactionCaptor.getValue().getAmount());
        assertEquals("PAY_ORDER", transactionCaptor.getValue().getType());
    }

    @Test
    void payOrderRejectsInsufficientBalanceWithoutPersistingChanges() {
        User user = new User();
        user.setWalletBalance(100.0);
        Order order = new Order();
        when(orderRepository.findById(18L)).thenReturn(Optional.of(order));
        when(userRepository.findById(3L)).thenReturn(Optional.of(user));
        PaymentRequest request = new PaymentRequest();
        request.setOrderId(18L);
        request.setAmount(200.0);

        assertThrows(RuntimeException.class, () -> walletService.payOrder(3L, request));

        verify(userRepository, never()).save(any(User.class));
        verify(walletTransactionRepository, never()).save(any(WalletTransaction.class));
        verify(orderService, never()).updateOrderStatus(any(), eq(OrderStatus.PAID));
    }

    @Test
    void confirmsOnlyMatchingPendingDepositAndCreditsUserOnce() {
        WalletTransaction pending = new WalletTransaction();
        pending.setUserId(3L);
        pending.setAmount(250.0);
        pending.setType("DEPOSIT_PENDING");
        pending.setDescription("Nạp tiền chờ xác nhận|signature:valid-signature");
        User user = new User();
        user.setWalletBalance(100.0);
        when(walletTransactionRepository.findByUserIdOrderByCreatedAtDesc(3L))
            .thenReturn(List.of(pending));
        when(userRepository.findById(3L)).thenReturn(Optional.of(user));

        walletService.confirmDeposit(3L, 250.0, "valid-signature");

        assertEquals(350.0, user.getWalletBalance());
        assertEquals("DEPOSIT", pending.getType());
        assertEquals("Nạp tiền thành công|signature:valid-signature", pending.getDescription());
        verify(userRepository).save(user);
        verify(walletTransactionRepository).save(pending);
    }
}
