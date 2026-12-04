import { Client } from "@stomp/stompjs";

let stompClient = null;
let connectedToken = null;
let equipmentSub = null;
let notificationSub = null;

const equipmentListeners = new Set();
const notificationCountListeners = new Set();

function parsePayload(message) {
    try {
        return JSON.parse(message.body);
    } catch (error) {
        console.error("Failed to parse WebSocket message:", error);
        return null;
    }
}

function syncTopicSubscriptions() {
    if (!stompClient || !stompClient.connected) {
        return;
    }

    if (equipmentListeners.size > 0 && !equipmentSub) {
        equipmentSub = stompClient.subscribe("/topic/equipment-status", (message) => {
            const payload = parsePayload(message);
            if (payload !== null) {
                equipmentListeners.forEach((cb) => cb(payload));
            }
        });
    } else if (equipmentListeners.size === 0 && equipmentSub) {
        equipmentSub.unsubscribe();
        equipmentSub = null;
    }

    if (notificationCountListeners.size > 0 && !notificationSub) {
        notificationSub = stompClient.subscribe("/user/queue/notification-count", (message) => {
            const payload = parsePayload(message);
            if (payload !== null) {
                notificationCountListeners.forEach((cb) => cb(payload));
            }
        });
    } else if (notificationCountListeners.size === 0 && notificationSub) {
        notificationSub.unsubscribe();
        notificationSub = null;
    }
}

function ensureClientConnected() {
    const token = sessionStorage.getItem("token");
    if (!token) {
        return;
    }

    // Account switched in the same browser session -> force clean reconnect with new JWT.
    if (stompClient && connectedToken && connectedToken !== token) {
        disconnectWebSocket();
    }

    if (stompClient) {
        if (stompClient.connected) {
            syncTopicSubscriptions();
        }
        return;
    }

    connectedToken = token;
    stompClient = new Client({
        brokerURL: "ws://localhost:8080/ws",
        connectHeaders: {
            Authorization: `Bearer ${token}`,
        },
        reconnectDelay: 5000,
        onConnect: () => {
            syncTopicSubscriptions();
        },
        onStompError: (frame) => {
            console.error("WebSocket STOMP error:", frame?.headers?.message || frame);
        },
        onWebSocketClose: () => {
            equipmentSub = null;
            notificationSub = null;
        },
    });

    stompClient.activate();
}

function cleanupIfIdle() {
    if (equipmentListeners.size === 0 && notificationCountListeners.size === 0) {
        disconnectWebSocket();
    }
}

export function subscribeEquipmentStatus(callback) {
    if (typeof callback !== "function") {
        return () => {};
    }
    equipmentListeners.add(callback);
    ensureClientConnected();
    if (stompClient?.connected) {
        syncTopicSubscriptions();
    }

    return () => {
        equipmentListeners.delete(callback);
        if (stompClient?.connected) {
            syncTopicSubscriptions();
        }
        cleanupIfIdle();
    };
}

export function subscribeNotificationCount(callback) {
    if (typeof callback !== "function") {
        return () => {};
    }
    notificationCountListeners.add(callback);
    ensureClientConnected();
    if (stompClient?.connected) {
        syncTopicSubscriptions();
    }

    return () => {
        notificationCountListeners.delete(callback);
        if (stompClient?.connected) {
            syncTopicSubscriptions();
        }
        cleanupIfIdle();
    };
}

export function connectWebSocket(onEquipmentUpdate) {
    return subscribeEquipmentStatus(onEquipmentUpdate);
}

export function disconnectWebSocket() {
    if (equipmentSub) {
        try {
            equipmentSub.unsubscribe();
        } catch {
            // Ignore unsubscribe during teardown.
        }
        equipmentSub = null;
    }
    if (notificationSub) {
        try {
            notificationSub.unsubscribe();
        } catch {
            // Ignore unsubscribe during teardown.
        }
        notificationSub = null;
    }
    if (stompClient) {
        const active = stompClient;
        stompClient = null;
        connectedToken = null;
        active.deactivate();
    }
}
