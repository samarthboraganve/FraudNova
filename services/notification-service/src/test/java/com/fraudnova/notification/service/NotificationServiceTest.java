package com.fraudnova.notification.service;

import com.fraudnova.notification.dto.NotificationResponse;
import com.fraudnova.notification.entity.Notification;
import com.fraudnova.notification.entity.NotificationChannel;
import com.fraudnova.notification.entity.NotificationRead;
import com.fraudnova.notification.event.FraudAlertEvent;
import com.fraudnova.notification.exception.ResourceNotFoundException;
import com.fraudnova.notification.repository.NotificationReadRepository;
import com.fraudnova.notification.repository.NotificationRepository;
import com.fraudnova.notification.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock NotificationRepository notificationRepository;
    @Mock NotificationReadRepository readRepository;
    @InjectMocks NotificationService service;

    private final AuthenticatedUser analyst = new AuthenticatedUser(3L, "an@example.com", "ACC-3", Set.of("FRAUD_ANALYST"));
    private final AuthenticatedUser plainUser = new AuthenticatedUser(1L, "u@example.com", "ACC-1", Set.of("USER"));

    private final FraudAlertEvent alert = new FraudAlertEvent(5L, "TXN-1", "ACC-1", "HIGH", 72, "HIGH", "REVIEW", "Rule score 72");

    private Notification roleNotification(long id, String role) {
        Notification n = new Notification();
        n.setId(id);
        n.setRecipientRole(role);
        return n;
    }

    @Test
    void anAlertCreatesTwoInAppNotificationsAndOneSimulatedEmail() {
        when(notificationRepository.existsBySourceEventId(any())).thenReturn(false);

        service.createForAlert("evt-1", alert);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(3)).save(captor.capture());
        List<Notification> saved = captor.getAllValues();
        assertEquals(List.of("evt-1:FRAUD_ANALYST:APP", "evt-1:ADMIN:APP", "evt-1:FRAUD_ANALYST:EMAIL"),
                saved.stream().map(Notification::getSourceEventId).toList());
        assertEquals(NotificationChannel.EMAIL_SIMULATED, saved.get(2).getChannel());
        assertTrue(saved.get(0).getTitle().contains("TXN-1"));
        assertTrue(saved.get(0).getMessage().contains("scored 72"));
    }

    @Test
    void redeliveredEventsCreateNothing() {
        when(notificationRepository.existsBySourceEventId(any())).thenReturn(true);
        service.createForAlert("evt-1", alert);
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void usersCannotMarkSomeoneElsesNotificationRead() {
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(roleNotification(10L, "FRAUD_ANALYST")));
        assertThrows(ResourceNotFoundException.class, () -> service.markRead(10L, plainUser));
        verify(readRepository, never()).save(any());
    }

    @Test
    void roleMembersCanMarkRoleNotificationsReadAndItIsIdempotent() {
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(roleNotification(10L, "FRAUD_ANALYST")));
        when(readRepository.existsById(any())).thenReturn(false, true);

        NotificationResponse first = service.markRead(10L, analyst);
        service.markRead(10L, analyst);

        assertTrue(first.read());
        verify(readRepository, times(1)).save(any(NotificationRead.class));
    }

    @Test
    void markAllReadMarksEveryUnreadNotification() {
        when(notificationRepository.findUnreadIds(3L, Set.of("FRAUD_ANALYST"))).thenReturn(List.of(1L, 2L, 3L));
        assertEquals(3, service.markAllRead(analyst));
        verify(readRepository, times(3)).save(any(NotificationRead.class));
    }

    @Test
    void visibilityRulesCoverDirectAndRoleRecipients() {
        Notification direct = new Notification();
        direct.setRecipientUserId(1L);
        assertTrue(NotificationService.isVisibleTo(direct, plainUser));
        assertFalse(NotificationService.isVisibleTo(direct, analyst));
        assertTrue(NotificationService.isVisibleTo(roleNotification(1, "FRAUD_ANALYST"), analyst));
        assertFalse(NotificationService.isVisibleTo(roleNotification(1, "ADMIN"), analyst));
    }
}
