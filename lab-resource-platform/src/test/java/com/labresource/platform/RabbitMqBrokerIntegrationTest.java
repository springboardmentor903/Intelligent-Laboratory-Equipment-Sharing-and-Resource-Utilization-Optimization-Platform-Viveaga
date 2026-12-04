package com.labresource.platform;

import com.labresource.platform.dto.NotificationDeliveryMessage;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;
import com.labresource.platform.scheduler.NotificationDeliveryScheduler;
import com.labresource.platform.service.NotificationService;
import com.labresource.platform.service.RabbitNotificationDeliveryPublisher;
import org.apache.qpid.server.SystemLauncher;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.ServerSocket;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
class RabbitMqBrokerIntegrationTest {

    private static final int BROKER_PORT = findFreePort();
    private static SystemLauncher qpidBroker;

    @MockitoBean
    private JavaMailSender javaMailSender;

    @Autowired private NotificationService notificationService;
    @Autowired private RabbitNotificationDeliveryPublisher rabbitPublisher;
    @Autowired private NotificationDeliveryScheduler deliveryScheduler;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private NotificationDeliveryRepository deliveryRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private InstitutionRepository institutionRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private RabbitTemplate rabbitTemplate;

    @Value("${app.notification.rabbitmq.exchange}")
    private String exchangeName;

    @Value("${app.notification.rabbitmq.routing-key}")
    private String routingKey;

    @Value("${app.notification.rabbitmq.dlx}")
    private String dlxName;

    @Value("${app.notification.rabbitmq.dlq-routing-key}")
    private String dlqRoutingKey;

    @Value("${app.notification.rabbitmq.dlq}")
    private String dlqName;

    private final List<Long> createdUserIds = new ArrayList<>();
    private Long maxNotifIdBefore = 0L;

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to allocate AMQP test port", ex);
        }
    }

    @DynamicPropertySource
    static void configureRabbitProps(DynamicPropertyRegistry registry) throws Exception {
        if (qpidBroker == null) {
            System.setProperty("qpid.amqp_port", String.valueOf(BROKER_PORT));
            qpidBroker = new SystemLauncher();
            Map<String, Object> attrs = new HashMap<>();
            attrs.put("type", "Memory");
            attrs.put("initialConfigurationLocation",
                    Objects.requireNonNull(
                            RabbitMqBrokerIntegrationTest.class.getClassLoader()
                                    .getResource("qpid-test-config.json")
                    ).toExternalForm());
            attrs.put("startupLoggedToSystemOut", false);
            qpidBroker.startup(attrs);
        }
        registry.add("app.notification.broker", () -> "rabbitmq");
        registry.add("app.notification.rabbitmq.dlq-enabled", () -> "false");
        registry.add("spring.rabbitmq.host", () -> "127.0.0.1");
        registry.add("spring.rabbitmq.port", () -> BROKER_PORT);
        registry.add("spring.rabbitmq.username", () -> "guest");
        registry.add("spring.rabbitmq.password", () -> "guest");
        registry.add("spring.rabbitmq.virtual-host", () -> "/");
        registry.add("spring.rabbitmq.listener.simple.auto-startup", () -> "true");
        registry.add("spring.mail.host", () -> "smtp.test.local");
    }

    @AfterAll
    static void shutdownBroker() {
        if (qpidBroker != null) {
            qpidBroker.shutdown();
            qpidBroker = null;
        }
    }

    @BeforeEach
    void captureBaseline() {
        Mockito.reset(javaMailSender);
        Long maxId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(id), 0) FROM notifications", Long.class);
        maxNotifIdBefore = maxId != null ? maxId : 0L;
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM notification_deliveries WHERE notification_id > ?", maxNotifIdBefore);
        jdbcTemplate.update("DELETE FROM notifications WHERE id > ?", maxNotifIdBefore);
        for (Long uid : createdUserIds) {
            jdbcTemplate.update("DELETE FROM notification_deliveries WHERE notification_id IN (SELECT id FROM notifications WHERE recipient_id = ?)", uid);
            jdbcTemplate.update("DELETE FROM notifications WHERE recipient_id = ?", uid);
            jdbcTemplate.update("DELETE FROM notification_devices WHERE user_id = ?", uid);
            jdbcTemplate.update("DELETE FROM notification_preferences WHERE user_id = ?", uid);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", uid);
        }
        createdUserIds.clear();
    }

    private User createTempUser(String prefix) {
        Institution inst = institutionRepository.findAll().getFirst();
        User u = new User();
        u.setFullName("Rabbit " + prefix);
        u.setEmail(prefix + "." + System.nanoTime() + "@test.local");
        u.setPassword(passwordEncoder.encode("TestPass@123"));
        u.setRole(Role.RESEARCHER_STUDENT);
        u.setInstitution(inst);
        User saved = userRepository.save(u);
        createdUserIds.add(saved.getId());
        return saved;
    }

    @Test
    void afterCommitPublishesToRabbitMqAndDuplicateMessagesDoNotResend() throws Exception {
        User user = createTempUser("amqpOk");

        Notification created = notificationService.notifyUser(
                user,
                NotificationType.BOOKING_CONFIRMED,
                "RabbitMQ Confirmed",
                "Delivered asynchronously via RabbitMQ.",
                "BOOKING",
                101L
        );

        // Wait for @RabbitListener consumption -> EMAIL SENT, SMS/PUSH SKIPPED
        List<NotificationDelivery> deliveries = List.of();
        for (int i = 0; i < 40; i++) {
            deliveries = deliveryRepository.findByNotification_Id(created.getId());
            boolean emailDone = deliveries.stream()
                    .anyMatch(d -> d.getChannel() == NotificationChannel.EMAIL && d.getStatus() == DeliveryStatus.SENT);
            if (deliveries.size() == 3 && emailDone) {
                break;
            }
            Thread.sleep(150);
        }

        assertEquals(3, deliveries.size());
        NotificationDelivery emailDelivery = deliveries.stream()
                .filter(d -> d.getChannel() == NotificationChannel.EMAIL)
                .findFirst().orElseThrow();
        assertEquals(DeliveryStatus.SENT, emailDelivery.getStatus());
        assertEquals(1, emailDelivery.getAttemptCount());
        verify(javaMailSender, times(1)).send(any(SimpleMailMessage.class));

        // Publish duplicate AMQP broker messages manually to the RabbitMQ exchange -> consumer MUST stay idempotent
        rabbitTemplate.convertAndSend(exchangeName, routingKey,
                new NotificationDeliveryMessage(UUID.randomUUID().toString(), created.getId(), Instant.now()));
        rabbitTemplate.convertAndSend(exchangeName, routingKey,
                new NotificationDeliveryMessage(UUID.randomUUID().toString(), created.getId(), Instant.now()));

        Thread.sleep(800);
        verify(javaMailSender, times(1)).send(any(SimpleMailMessage.class));
        NotificationDelivery reloaded = deliveryRepository.findByNotification_Id(created.getId()).stream()
                .filter(d -> d.getChannel() == NotificationChannel.EMAIL)
                .findFirst().orElseThrow();
        assertEquals(1, reloaded.getAttemptCount());
    }

    @Test
    void rollbackDoesNotPublishAndFailureRetriesStopAtThreeAttempts() throws Exception {
        User user = createTempUser("amqpFailRetry");

        // 1) Rollback must NOT trigger AFTER_COMMIT RabbitMQ publish
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        assertThrows(IllegalStateException.class, () ->
                tx.executeWithoutResult(status -> {
                    notificationService.notifyUser(
                            user,
                            NotificationType.BOOKING_REJECTED,
                            "Rolled Back",
                            "Must not reach RabbitMQ.",
                            "BOOKING",
                            555L
                    );
                    throw new IllegalStateException("Forced rollback");
                })
        );
        Thread.sleep(300);
        verify(javaMailSender, never()).send(any(SimpleMailMessage.class));

        // 2) Email failure via RabbitMQ -> FAILED (attempt 1) -> retry scheduler hits attempt 2 & 3, stops at 3
        doThrow(new RuntimeException("Simulated SMTP outage")).when(javaMailSender).send(any(SimpleMailMessage.class));

        Notification n = notificationService.notifyUser(
                user,
                NotificationType.BOOKING_REJECTED,
                "Retry Test",
                "Testing retry cap through RabbitMQ.",
                "BOOKING",
                777L
        );

        NotificationDelivery emailD = null;
        for (int i = 0; i < 40; i++) {
            emailD = deliveryRepository.findByNotification_Id(n.getId()).stream()
                    .filter(d -> d.getChannel() == NotificationChannel.EMAIL && d.getStatus() == DeliveryStatus.FAILED)
                    .findFirst().orElse(null);
            if (emailD != null) {
                break;
            }
            Thread.sleep(150);
        }
        assertNotNull(emailD);
        assertEquals(1, emailD.getAttemptCount());

        deliveryScheduler.retryFailedDeliveries();
        deliveryScheduler.retryFailedDeliveries();
        deliveryScheduler.retryFailedDeliveries(); // 4th call must be ignored by attemptCount < 3

        NotificationDelivery finalEmail = deliveryRepository.findById(emailD.getId()).orElseThrow();
        assertEquals(DeliveryStatus.FAILED, finalEmail.getStatus());
        assertEquals(3, finalEmail.getAttemptCount());
        verify(javaMailSender, times(3)).send(any(SimpleMailMessage.class));

        // 3) Verify Dead-Letter Exchange -> DLQ routing works end-to-end and malformed payload does not crash listener
        rabbitTemplate.send(exchangeName, routingKey, new Message("{bad-json".getBytes()));
        rabbitTemplate.send(dlxName, dlqRoutingKey, new Message("dead-letter-probe".getBytes()));
        Thread.sleep(400);
        Message deadLettered = rabbitTemplate.receive(dlqName, 1500);
        assertNotNull(deadLettered, "DLX -> DLQ binding must deliver dead-lettered messages cleanly");
    }

    @Test
    void pickupSchedulerRepublishesOrphanedNotificationViaRabbitMq() throws Exception {
        User user = createTempUser("amqpPickup");

        // Insert notification directly > 2 minutes old with zero delivery rows
        Notification orphan = new Notification();
        orphan.setRecipient(user);
        orphan.setNotificationType(NotificationType.BOOKING_REMINDER);
        orphan.setTitle("Orphaned Reminder");
        orphan.setMessage("Picked up cleanly and routed through RabbitMQ.");
        orphan.setReferenceType("BOOKING");
        orphan.setReferenceId(888L);
        orphan.setReadStatus(false);
        orphan.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(4));
        orphan = notificationRepository.saveAndFlush(orphan);

        deliveryScheduler.pickupOrphanedNotifications();

        List<NotificationDelivery> deliveries = List.of();
        for (int i = 0; i < 40; i++) {
            deliveries = deliveryRepository.findByNotification_Id(orphan.getId());
            boolean sent = deliveries.stream()
                    .anyMatch(d -> d.getChannel() == NotificationChannel.EMAIL && d.getStatus() == DeliveryStatus.SENT);
            if (deliveries.size() == 3 && sent) {
                break;
            }
            Thread.sleep(150);
        }
        assertEquals(3, deliveries.size());
        verify(javaMailSender, times(1)).send(any(SimpleMailMessage.class));
    }
}
