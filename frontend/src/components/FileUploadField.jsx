import { useRef, useState } from "react";
import {
    Upload,
    FileText,
    Download,
    Trash2,
    AlertTriangle,
    CheckCircle2,
    Eye,
} from "lucide-react";
import api from "../api";
import { openSignedFileDownload, formatFileSize } from "./fileApiHelper";
import "./FileUploadField.css";

const MAX_SIZE_BYTES = 10 * 1024 * 1024;
const ALLOWED_EXTENSIONS = ["pdf", "png", "jpg", "jpeg"];
const ALLOWED_MIME_TYPES = [
    "application/pdf",
    "image/png",
    "image/jpeg",
    "image/jpg",
];

const getApiError = (err, fallback) =>
    err.response?.data?.message ||
    err.response?.data?.error ||
    (typeof err.response?.data === "string" && err.response.data) ||
    fallback;

export default function FileUploadField({
    category,
    equipmentId,
    workOrderId,
    calibrationRecordId,
    label = "Upload Document (PDF, PNG, JPEG — max 10 MB)",
    files = [],
    canUpload = true,
    canDelete = false,
    onUploaded,
    onDeleted,
    singleSelectionNote,
}) {
    const inputRef = useRef(null);
    const [uploading, setUploading] = useState(false);
    const [progress, setProgress] = useState(0);
    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");
    const [openingFileId, setOpeningFileId] = useState(null);
    const [deletingFileId, setDeletingFileId] = useState(null);

    const handleFileChange = async (event) => {
        const selected = event.target.files?.[0];
        event.target.value = "";
        if (!selected) return;

        setError("");
        setSuccess("");

        const ext = selected.name.split(".").pop()?.toLowerCase() || "";
        if (!ALLOWED_EXTENSIONS.includes(ext)) {
            setError("Invalid file type. Only PDF, PNG, and JPEG files are allowed.");
            return;
        }
        if (selected.type && !ALLOWED_MIME_TYPES.includes(selected.type.toLowerCase())) {
            setError("Unsupported file MIME type. Allowed: PDF, PNG, JPEG.");
            return;
        }
        if (selected.size > MAX_SIZE_BYTES) {
            setError("File exceeds the 10 MB maximum size limit.");
            return;
        }

        const formData = new FormData();
        formData.append("file", selected);
        formData.append("category", category);
        if (equipmentId != null) formData.append("equipmentId", String(equipmentId));
        if (workOrderId != null) formData.append("workOrderId", String(workOrderId));
        if (calibrationRecordId != null) {
            formData.append("calibrationRecordId", String(calibrationRecordId));
        }

        setUploading(true);
        setProgress(0);

        try {
            const response = await api.post("/files/upload", formData, {
                headers: { "Content-Type": "multipart/form-data" },
                onUploadProgress: (progressEvent) => {
                    if (progressEvent.total) {
                        setProgress(
                            Math.round((progressEvent.loaded * 100) / progressEvent.total)
                        );
                    }
                },
            });

            setSuccess(`Uploaded "${response.data.originalFilename}" successfully.`);
            if (onUploaded) {
                onUploaded(response.data);
            }
        } catch (err) {
            setError(getApiError(err, "File upload failed. Please try again."));
        } finally {
            setUploading(false);
        }
    };

    const handleOpen = async (fileId, download) => {
        setError("");
        setOpeningFileId(fileId);
        try {
            await openSignedFileDownload(fileId, download);
        } catch (err) {
            setError(getApiError(err, "Failed to generate signed download link."));
        } finally {
            setOpeningFileId(null);
        }
    };

    const handleDelete = async (fileId) => {
        setError("");
        setSuccess("");
        setDeletingFileId(fileId);
        try {
            await api.delete(`/files/${fileId}`);
            setSuccess("File deleted.");
            if (onDeleted) {
                onDeleted(fileId);
            }
        } catch (err) {
            setError(getApiError(err, "Failed to delete file."));
        } finally {
            setDeletingFileId(null);
        }
    };

    return (
        <div className="fuf-container">
            {canUpload && (
                <div className="fuf-header-row">
                    <span className="fuf-label">{label}</span>

                    <input
                        ref={inputRef}
                        type="file"
                        accept=".pdf,.png,.jpg,.jpeg,application/pdf,image/png,image/jpeg"
                        style={{ display: "none" }}
                        onChange={handleFileChange}
                        disabled={uploading}
                    />
                    <button
                        type="button"
                        className="fuf-upload-btn"
                        onClick={() => inputRef.current?.click()}
                        disabled={uploading}
                    >
                        <Upload size={15} />
                        {uploading ? `Uploading (${progress}%)...` : "Select & Upload File"}
                    </button>
                </div>
            )}

            {!canUpload && files.length === 0 && (
                <p className="fuf-note" style={{ color: "#64748b" }}>
                    No documents attached yet.
                </p>
            )}

            {singleSelectionNote && (
                <p className="fuf-note">{singleSelectionNote}</p>
            )}

            {uploading && (
                <div className="fuf-progress-track">
                    <div
                        className="fuf-progress-fill"
                        style={{ width: `${progress}%` }}
                    />
                </div>
            )}

            {error && (
                <div className="fuf-error" role="alert">
                    <AlertTriangle size={15} />
                    <span>{error}</span>
                </div>
            )}

            {success && (
                <div className="fuf-success" role="status">
                    <CheckCircle2 size={15} />
                    <span>{success}</span>
                </div>
            )}

            {files.length > 0 && (
                <div className="fuf-file-list">
                    {files.map((file) => (
                        <div key={file.id} className="fuf-file-item">
                            <div className="fuf-file-info">
                                <FileText size={16} />
                                <div>
                                    <strong>{file.originalFilename}</strong>
                                    <small>
                                        {file.category?.replaceAll("_", " ")} ·{" "}
                                        {formatFileSize(file.fileSizeBytes)} ·{" "}
                                        {file.contentType}
                                        {file.uploadedByName
                                            ? ` · Uploaded by ${file.uploadedByName}`
                                            : ""}
                                    </small>
                                </div>
                            </div>

                            <div className="fuf-file-actions">
                                <button
                                    type="button"
                                    className="fuf-action-btn"
                                    onClick={() => handleOpen(file.id, false)}
                                    disabled={openingFileId === file.id}
                                    title="View using temporary signed link (10 min)"
                                >
                                    <Eye size={14} />
                                    {openingFileId === file.id ? "Opening..." : "View"}
                                </button>

                                <button
                                    type="button"
                                    className="fuf-action-btn"
                                    onClick={() => handleOpen(file.id, true)}
                                    disabled={openingFileId === file.id}
                                    title="Download using temporary signed link (10 min)"
                                >
                                    <Download size={14} />
                                    Download
                                </button>

                                {canDelete && (
                                    <button
                                        type="button"
                                        className="fuf-action-btn danger"
                                        onClick={() => handleDelete(file.id)}
                                        disabled={deletingFileId === file.id}
                                    >
                                        <Trash2 size={14} />
                                    </button>
                                )}
                            </div>
                        </div>
                    ))}
                </div>
            )}
        </div>
    );
}
