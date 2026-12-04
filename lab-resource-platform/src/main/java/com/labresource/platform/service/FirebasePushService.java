package com.labresource.platform.service;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.SendResponse;
import com.labresource.platform.entity.DeliveryStatus;
import com.labresource.platform.entity.Notification;
import com.labresource.platform.entity.NotificationDevice;
import com.labresource.platform.repository.NotificationDeviceRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
public class FirebasePushService {

    private static final Logger log = LoggerFactory.getLogger(FirebasePushService.class);

    private final NotificationDeviceRepository deviceRepository;
    private final NotificationLinkResolver linkResolver;
    private final boolean firebaseEnabled;
    private final String credentialsPath;

    private volatile boolean initialized = false;

    public FirebasePushService(
            NotificationDeviceRepository deviceRepository,
            NotificationLinkResolver linkResolver,
            @Value("${app.notification.firebase.enabled:false}") boolean firebaseEnabled,
            @Value("${app.notification.firebase.credentials-path:}") String credentialsPath) {
        this.deviceRepository = deviceRepository;
        this.linkResolver = linkResolver;
        this.firebaseEnabled = firebaseEnabled;
        this.credentialsPath = credentialsPath;
    }

    @PostConstruct
    public void init() {
        if (!firebaseEnabled) {
            return;
        }
        try {
            if (!FirebaseApp.getApps().isEmpty()) {
                this.initialized = true;
                return;
            }
            if (credentialsPath != null && !credentialsPath.isBlank()) {
                Path path = Path.of(credentialsPath.trim());
                if (Files.isRegularFile(path)) {
                    try (InputStream stream = new FileInputStream(path.toFile())) {
                        FirebaseOptions options = FirebaseOptions.builder()
                                .setCredentials(GoogleCredentials.fromStream(stream))
                                .build();
                        FirebaseApp.initializeApp(options);
                        this.initialized = true;
                        log.info("Firebase Admin SDK initialized for push notifications");
                    }
                } else {
                    log.warn("Firebase credentials file not found at configured path; push delivery unavailable");
                }
            } else {
                log.warn("FIREBASE_CREDENTIALS_PATH is empty; push delivery unavailable");
            }
        } catch (Exception ex) {
            log.warn("Unable to initialize Firebase Admin SDK: {}", ex.getMessage());
            this.initialized = false;
        }
    }

    public boolean isConfigured() {
        return initialized && !FirebaseApp.getApps().isEmpty();
    }

    public record PushDispatchResult(DeliveryStatus status, String detail) {
    }

    public PushDispatchResult sendPushNotification(Long userId, Notification notification) {
        List<NotificationDevice> devices = deviceRepository.findByUser_IdOrderByLastUsedAtDesc(userId);
        if (devices.isEmpty()) {
            return new PushDispatchResult(DeliveryStatus.SKIPPED, "No registered push devices for user");
        }

        if (!isConfigured()) {
            return new PushDispatchResult(
                    DeliveryStatus.FAILED,
                    "Push channel unavailable: Firebase Admin SDK is not configured"
            );
        }

        List<String> tokens = devices.stream().map(NotificationDevice::getDeviceToken).toList();
        try {
            MulticastMessage message = MulticastMessage.builder()
                    .addAllTokens(tokens)
                    .setNotification(com.google.firebase.messaging.Notification.builder()
                            .setTitle(notification.getTitle())
                            .setBody(notification.getMessage())
                            .build())
                    .putData("notificationId", String.valueOf(notification.getId()))
                    .putData("notificationType", notification.getNotificationType().name())
                    .putData("link", linkResolver.resolveRelativePath(notification))
                    .build();

            BatchResponse response = FirebaseMessaging.getInstance().sendEachForMulticast(message);
            List<NotificationDevice> invalidDevices = new ArrayList<>();
            List<SendResponse> responses = response.getResponses();
            for (int i = 0; i < responses.size(); i++) {
                SendResponse sr = responses.get(i);
                if (!sr.isSuccessful()) {
                    FirebaseMessagingException ex = sr.getException();
                    if (ex != null && (ex.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED
                            || ex.getMessagingErrorCode() == MessagingErrorCode.INVALID_ARGUMENT)) {
                        invalidDevices.add(devices.get(i));
                    }
                }
            }
            if (!invalidDevices.isEmpty()) {
                deviceRepository.deleteAll(invalidDevices);
            }

            if (response.getSuccessCount() > 0) {
                return new PushDispatchResult(DeliveryStatus.SENT, null);
            }
            if (invalidDevices.size() == devices.size()) {
                return new PushDispatchResult(DeliveryStatus.SKIPPED, "All registered push tokens were invalid or expired");
            }
            return new PushDispatchResult(DeliveryStatus.FAILED, "Firebase rejected push delivery for all devices");
        } catch (Exception ex) {
            String reason = ex.getMessage() != null && !ex.getMessage().isBlank()
                    ? ex.getMessage()
                    : ex.getClass().getSimpleName();
            return new PushDispatchResult(
                    DeliveryStatus.FAILED,
                    reason.length() > 950 ? reason.substring(0, 950) : reason
            );
        }
    }
}
