/* global firebase, importScripts, clients */

const params = new URLSearchParams(self.location.search);
const firebaseConfig = {
    apiKey: params.get("apiKey") || "",
    authDomain: params.get("authDomain") || "",
    projectId: params.get("projectId") || "",
    storageBucket: params.get("storageBucket") || "",
    messagingSenderId: params.get("messagingSenderId") || "",
    appId: params.get("appId") || "",
};

if (firebaseConfig.apiKey && firebaseConfig.projectId && firebaseConfig.appId) {
    importScripts("https://www.gstatic.com/firebasejs/11.4.0/firebase-app-compat.js");
    importScripts("https://www.gstatic.com/firebasejs/11.4.0/firebase-messaging-compat.js");

    firebase.initializeApp(firebaseConfig);
    const messaging = firebase.messaging();

    messaging.onBackgroundMessage((payload) => {
        const title = payload?.notification?.title || "LabResource Notification";
        const body = payload?.notification?.body || "";
        const link = payload?.data?.link || "/notifications";

        self.registration.showNotification(title, {
            body,
            data: { link },
        });
    });
}

self.addEventListener("notificationclick", (event) => {
    event.notification.close();
    const targetUrl = event.notification?.data?.link || "/notifications";
    event.waitUntil(
        clients.matchAll({ type: "window", includeUncontrolled: true }).then((windowClients) => {
            for (const client of windowClients) {
                if ("focus" in client) {
                    client.navigate(targetUrl);
                    return client.focus();
                }
            }
            if (clients.openWindow) {
                return clients.openWindow(targetUrl);
            }
            return undefined;
        })
    );
});
