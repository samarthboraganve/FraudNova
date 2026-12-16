package com.fraudnova.notification.service;

import com.fraudnova.notification.dto.NotificationResponse;
import com.fraudnova.notification.dto.PageResponse;
import com.fraudnova.notification.entity.Notification;
import com.fraudnova.notification.entity.NotificationChannel;
import com.fraudnova.notification.entity.NotificationRead;
import com.fraudnova.notification.entity.NotificationReadId;
import com.fraudnova.notification.entity.NotificationType;
import com.fraudnova.notification.event.FraudAlertEvent;
import com.fraudnova.notification.exception.ResourceNotFoundException;
import com.fraudnova.notification.repository.NotificationReadRepository;
import com.fraudnova.notification.repository.NotificationRepository;
import com.fraudnova.notification.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final NotificationReadRepository readRepository;

    public NotificationService(NotificationRepository notificationRepository, NotificationReadRepository readRepository) {
        this.notificationRepository = notificationRepository;
        this.readRepository = readRepository;
    }

    /**
     * One alert becomes: an in-app notification for FRAUD_ANALYST, one for ADMIN, and a simulated email to the
     * analysts. Each row's source_event_id is unique, so redelivered Kafka messages create no duplicates.
     */
    @Transactional
    public void createForAlert(String eventId, FraudAlertEvent alert) {
        String title = alert.severity() + " risk transaction " + alert.transactionId();
        String message = "Transaction " + alert.transactionId() + " (account " + alert.accountId() + ") scored "
                + alert.finalScore() + " (" + alert.riskCategory() + ") and was set to " + alert.decision()
                + ". " + alert.summary();

        create(eventId + ":FRAUD_ANALYST:APP", "FRAUD_ANALYST", NotificationChannel.IN_APP, title, message);
        create(eventId + ":ADMIN:APP", "ADMIN", NotificationChannel.IN_APP, title, message);
        if (create(eventId + ":FRAUD_ANALYST:EMAIL", "FRAUD_ANALYST", NotificationChannel.EMAIL_SIMULATED, title, message)) {
            // Simulated email: a log line instead of an SMTP call. Swap this for a real mail sender later.
            log.info("SIMULATED EMAIL to role FRAUD_ANALYST | subject: {} | alertId={}", title, alert.alertId());
        }
    }

    private boolean create(String sourceEventId, String role, NotificationChannel channel, String title, String message) {
        if (notificationRepository.existsBySourceEventId(sourceEventId)) {
            return false;
        }
        Notification n = new Notification();
        n.setRecipientRole(role);
        n.setType(NotificationType.FRAUD_ALERT);
        n.setChannel(channel);
        n.setTitle(title.substring(0, Math.min(title.length(), 160)));
        n.setMessage(message);
        n.setSourceEventId(sourceEventId);
        notificationRepository.save(n);
        return true;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(AuthenticatedUser user, boolean unreadOnly, Pageable pageable) {
        Page<Notification> page = unreadOnly
                ? notificationRepository.findVisibleUnread(user.userId(), user.roles(), pageable)
                : notificationRepository.findVisible(user.userId(), user.roles(), pageable);
        List<Long> ids = page.getContent().stream().map(Notification::getId).toList();
        Set<Long> readIds = ids.isEmpty() ? Set.of() : new HashSet<>(readRepository.findReadIds(user.userId(), ids));
        return PageResponse.from(page, n -> NotificationResponse.from(n, readIds.contains(n.getId())));
    }

    @Transactional(readOnly = true)
    public long unreadCount(AuthenticatedUser user) {
        return notificationRepository.countUnread(user.userId(), user.roles());
    }

    @Transactional
    public NotificationResponse markRead(Long id, AuthenticatedUser user) {
        Notification n = notificationRepository.findById(id)
                .filter(found -> isVisibleTo(found, user))
                .orElseThrow(() -> new ResourceNotFoundException("Notification " + id + " not found"));
        if (!readRepository.existsById(new NotificationReadId(id, user.userId()))) {
            readRepository.save(new NotificationRead(id, user.userId()));
        }
        return NotificationResponse.from(n, true);
    }

    @Transactional
    public int markAllRead(AuthenticatedUser user) {
        List<Long> unreadIds = notificationRepository.findUnreadIds(user.userId(), user.roles());
        unreadIds.forEach(id -> readRepository.save(new NotificationRead(id, user.userId())));
        return unreadIds.size();
    }

    static boolean isVisibleTo(Notification n, AuthenticatedUser user) {
        return user.userId().equals(n.getRecipientUserId())
                || (n.getRecipientRole() != null && user.roles().contains(n.getRecipientRole()));
    }
}
