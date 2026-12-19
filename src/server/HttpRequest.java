package server;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Phân tích và biểu diễn một HTTP Request nhận được từ Client
 */
public class HttpRequest {
    private String method;
    private String path;
    private String queryString;
    private String httpVersion;
    private final Map<String, String> headers = new HashMap<>();
    private final Map<String, String> queryParams = new HashMap<>();
    private byte[] bodyBytes = new byte[0];
    private String body = "";

    private HttpRequest() {}

    /**
     * Parse HTTP Request từ InputStream của Socket
     * @param inputStream luồng dữ liệu từ Client
     * @return đối tượng HttpRequest hoặc null nếu kết nối đóng / request rỗng
     * @throws IOException khi có lỗi đọc dữ liệu hoặc cú pháp không hợp lệ
     */
    public static HttpRequest parse(InputStream inputStream) throws IOException {
        // 1. Đọc phần Header dạng byte cho tới khi gặp chuỗi kết thúc "\r\n\r\n" hoặc "\n\n"
        ByteArrayOutputStream headerBuffer = new ByteArrayOutputStream();
        int b;
        int prev = -1;
        int prevPrev = -1;
        int prevPrevPrev = -1;

        while ((b = inputStream.read()) != -1) {
            headerBuffer.write(b);
            if ((prevPrevPrev == '\r' && prevPrev == '\n' && prev == '\r' && b == '\n') ||
                (prev == '\n' && b == '\n')) {
                break;
            }
            prevPrevPrev = prevPrev;
            prevPrev = prev;
            prev = b;
        }

        if (headerBuffer.size() == 0) {
            return null;
        }

        String headerText = headerBuffer.toString(StandardCharsets.UTF_8.name());
        String[] lines = headerText.split("\r?\n");

        if (lines.length == 0 || lines[0].trim().isEmpty()) {
            return null;
        }

        HttpRequest request = new HttpRequest();

        // Phân tích dòng yêu cầu (Request Line): METHOD PATH HTTP/VERSION
        String[] parts = lines[0].trim().split("\\s+");
        if (parts.length < 3) {
            throw new IllegalArgumentException("Invalid HTTP Request line: " + lines[0]);
        }

        request.method = parts[0].toUpperCase();
        String rawTarget = parts[1];
        request.httpVersion = parts[2];

        // Tách query string (nếu có)
        int queryIndex = rawTarget.indexOf('?');
        if (queryIndex != -1) {
            request.path = URLDecoder.decode(rawTarget.substring(0, queryIndex), StandardCharsets.UTF_8);
            request.queryString = rawTarget.substring(queryIndex + 1);
            parseQueryParams(request.queryString, request.queryParams);
        } else {
            request.path = URLDecoder.decode(rawTarget, StandardCharsets.UTF_8);
            request.queryString = "";
        }

        // Đọc các trường Header
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) break;
            int colonIndex = line.indexOf(':');
            if (colonIndex != -1) {
                String headerName = line.substring(0, colonIndex).trim().toLowerCase();
                String headerValue = line.substring(colonIndex + 1).trim();
                request.headers.put(headerName, headerValue);
            }
        }

        // 2. Đọc Body đúng chuẩn HTTP Content-Length (đo bằng số BYTE nhị phân)
        int contentLength = request.getContentLength();
        if (contentLength > 0) {
            request.bodyBytes = new byte[contentLength];
            int readTotal = 0;
            while (readTotal < contentLength) {
                int read = inputStream.read(request.bodyBytes, readTotal, contentLength - readTotal);
                if (read == -1) break;
                readTotal += read;
            }
            // Giải mã chuỗi text cho các request JSON / Form thông thường
            request.body = new String(request.bodyBytes, 0, readTotal, StandardCharsets.UTF_8);
        }

        return request;
    }

    private static void parseQueryParams(String qs, Map<String, String> map) {
        if (qs == null || qs.isEmpty()) return;
        String[] pairs = qs.split("&");
        for (String pair : pairs) {
            int idx = pair.indexOf('=');
            try {
                if (idx != -1) {
                    String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                    String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                    map.put(k, v);
                } else {
                    map.put(URLDecoder.decode(pair, StandardCharsets.UTF_8), "");
                }
            } catch (Exception ignored) {}
        }
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    public String getQueryString() {
        return queryString;
    }

    public String getQueryParam(String name) {
        return queryParams.get(name);
    }

    public String getHttpVersion() {
        return httpVersion;
    }

    public Map<String, String> getHeaders() {
        return Collections.unmodifiableMap(headers);
    }

    public String getHeader(String name) {
        if (name == null) return null;
        return headers.get(name.toLowerCase());
    }

    /**
     * Lấy giá trị của một Cookie gửi từ Client qua Header Cookie
     */
    public String getCookie(String cookieName) {
        String cookieHeader = getHeader("cookie");
        if (cookieHeader == null) return null;
        String[] items = cookieHeader.split(";");
        for (String item : items) {
            String[] pair = item.trim().split("=", 2);
            if (pair.length == 2 && pair[0].trim().equalsIgnoreCase(cookieName)) {
                return pair[1].trim();
            }
        }
        return null;
    }

    public int getContentLength() {
        String lenStr = getHeader("content-length");
        if (lenStr != null) {
            try {
                return Integer.parseInt(lenStr.trim());
            } catch (NumberFormatException ignored) {}
        }
        return 0;
    }

    public String getContentType() {
        return getHeader("content-type");
    }

    public String getBody() {
        return body;
    }

    public byte[] getBodyBytes() {
        return bodyBytes;
    }

    @Override
    public String toString() {
        return method + " " + path + (queryString.isEmpty() ? "" : "?" + queryString) + " " + httpVersion;
    }
}
