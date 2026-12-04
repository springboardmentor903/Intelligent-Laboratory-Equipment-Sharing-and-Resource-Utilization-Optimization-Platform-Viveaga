import api from "../api";

export function resolveBackendOrigin() {
    const baseURL = api.defaults.baseURL || "http://localhost:8080/api";
    return baseURL.replace(/\/api\/?$/, "");
}

export async function openSignedFileDownload(fileId, download = false) {
    const response = await api.get(`/files/${fileId}/download-link`);
    const data = response.data;
    if (!data?.downloadUrl) {
        throw new Error("Signed download link was not returned by the server.");
    }
    const separator = data.downloadUrl.includes("?") ? "&" : "?";
    const fullUrl = `${resolveBackendOrigin()}${data.downloadUrl}${
        download ? `${separator}download=true` : ""
    }`;

    if (download) {
        const link = document.createElement("a");
        link.href = fullUrl;
        link.download = data.fileName || "document";
        link.rel = "noopener noreferrer";
        document.body.appendChild(link);
        link.click();
        link.remove();
    } else {
        window.open(fullUrl, "_blank", "noopener,noreferrer");
    }
    return data;
}

export function formatFileSize(bytes) {
    if (bytes == null) return "—";
    if (bytes < 1024) return `${bytes} B`;
    if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
    return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}
