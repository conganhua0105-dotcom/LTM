package server;

import java.util.HashMap;
import java.util.Map;

/**
 * Lớp quản lý ánh xạ định dạng file (extension) sang MIME type (Content-Type)
 */
public class MimeTypes {
    private static final Map<String, String> MIME_MAP = new HashMap<>();

    static {
        // Text & Documents
        MIME_MAP.put("html", "text/html; charset=UTF-8");
        MIME_MAP.put("htm", "text/html; charset=UTF-8");
        MIME_MAP.put("css", "text/css; charset=UTF-8");
        MIME_MAP.put("js", "application/javascript; charset=UTF-8");
        MIME_MAP.put("json", "application/json; charset=UTF-8");
        MIME_MAP.put("xml", "application/xml; charset=UTF-8");
        MIME_MAP.put("txt", "text/plain; charset=UTF-8");
        MIME_MAP.put("pdf", "application/pdf");

        // Images
        MIME_MAP.put("png", "image/png");
        MIME_MAP.put("jpg", "image/jpeg");
        MIME_MAP.put("jpeg", "image/jpeg");
        MIME_MAP.put("gif", "image/gif");
        MIME_MAP.put("svg", "image/svg+xml");
        MIME_MAP.put("ico", "image/x-icon");
        MIME_MAP.put("webp", "image/webp");

        // Fonts & Audio/Video
        MIME_MAP.put("woff", "font/woff");
        MIME_MAP.put("woff2", "font/woff2");
        MIME_MAP.put("ttf", "font/ttf");
        MIME_MAP.put("mp3", "audio/mpeg");
        MIME_MAP.put("wav", "audio/wav");
        MIME_MAP.put("mp4", "video/mp4");
        MIME_MAP.put("webm", "video/webm");
    }

    /**
     * Lấy MIME type dựa vào tên file
     * @param fileName Tên file hoặc đường dẫn
     * @return Chuỗi MIME type phù hợp, mặc định là application/octet-stream
     */
    public static String getMimeType(String fileName) {
        if (fileName == null) {
            return "application/octet-stream";
        }
        int lastDotIndex = fileName.lastIndexOf('.');
        if (lastDotIndex != -1 && lastDotIndex < fileName.length() - 1) {
            String ext = fileName.substring(lastDotIndex + 1).toLowerCase();
            return MIME_MAP.getOrDefault(ext, "application/octet-stream");
        }
        return "application/octet-stream";
    }
}
