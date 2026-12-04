import { getApps, initializeApp } from "firebase/app";
import { getMessaging, getToken, isSupported } from "firebase/messaging";

const PUSH_TOKEN_STORAGE_KEY = "pushDeviceToken";

const firebaseConfig = {
    apiKey: import.meta.env.VITE_FIREBASE_API_KEY || "",
    authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN || "",
    projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID || "",
    storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET || "",
    messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID || "",
    appId: import.meta.env.VITE_FIREBASE_APP_ID || "",
};

const vapidKey = import.meta.env.VITE_FIREBASE_VAPID_KEY || "";

export function isFirebaseConfigured() {
    return Boolean(
        firebaseConfig.apiKey &&
        firebaseConfig.projectId &&
        firebaseConfig.messagingSenderId &&
        firebaseConfig.appId &&
        vapidKey
    );
}

export async function isPushSupported() {
    if (
        typeof window === "undefined" ||
        !("Notification" in window) ||
        !("serviceWorker" in navigator)
    ) {
        return false;
    }
    try {
        return await isSupported();
    } catch {
        return false;
    }
}

export function getStoredPushToken() {
    return sessionStorage.getItem(PUSH_TOKEN_STORAGE_KEY) || "";
}

export function setStoredPushToken(token) {
    if (token) {
        sessionStorage.setItem(PUSH_TOKEN_STORAGE_KEY, token);
    } else {
        sessionStorage.removeItem(PUSH_TOKEN_STORAGE_KEY);
    }
}

export function clearStoredPushToken() {
    sessionStorage.removeItem(PUSH_TOKEN_STORAGE_KEY);
}

export async function requestPushRegistrationToken() {
    const supported = await isPushSupported();
    if (!supported) {
        return {
            ok: false,
            reason: "unsupported",
            message: "Push notifications are not supported in this browser.",
        };
    }

    const permission = await window.Notification.requestPermission();
    if (permission === "denied") {
        return {
            ok: false,
            reason: "denied",
            message:
                "Browser notification permission was denied. Enable notifications in browser site settings to receive push alerts.",
        };
    }
    if (permission !== "granted") {
        return {
            ok: false,
            reason: "dismissed",
            message:
                "Notification permission request was dismissed. Please allow notifications when prompted.",
        };
    }

    if (!isFirebaseConfigured()) {
        return {
            ok: false,
            reason: "unconfigured",
            message:
                "Browser permission was granted, but Firebase Web Push is not configured (VITE_FIREBASE_* environment variables are required).",
        };
    }

    try {
        const app = getApps().length > 0 ? getApps()[0] : initializeApp(firebaseConfig);
        const params = new URLSearchParams(firebaseConfig);
        const registration = await navigator.serviceWorker.register(
            `/firebase-messaging-sw.js?${params.toString()}`
        );

        const messaging = getMessaging(app);
        const token = await getToken(messaging, {
            vapidKey,
            serviceWorkerRegistration: registration,
        });

        if (!token) {
            return {
                ok: false,
                reason: "token_failed",
                message: "Unable to generate a Firebase Cloud Messaging token for this browser.",
            };
        }

        setStoredPushToken(token);
        return {
            ok: true,
            token,
            platform: "WEB",
        };
    } catch (error) {
        return {
            ok: false,
            reason: "error",
            message:
                error?.message || "Failed to register browser push service worker and device token.",
        };
    }
}
