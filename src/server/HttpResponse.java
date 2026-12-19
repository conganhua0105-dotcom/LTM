package server;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Xây dựng và gửi phản hồi HTTP (HTTP Response) tới Client
 */
public class HttpResponse {
    private static final String HTTP_VERSION = "HTTP/1.1";
    private static final DateTimeFormatter RFC_1123_FORMATTER = DateTimeFormatter.RFC_1123_DATE_TIME;

    private HttpStatus status;
    private final Map<String, String> headers = new LinkedHashMap<>();
    private final List<String> setCookies = new ArrayList<>();
    private byte[] body = new byte[0];

    public HttpResponse(HttpStatus status) {
        this.status = status;
        // Các header mặc định
        setHeader("Date", ZonedDateTime.now(ZoneOffset.UTC).format(RFC_1123_FORMATTER));
        setHeader("Server", "Java-Custom-WebServer/1.0 (LTM-Client-Server)");
        setHeader("Connection", "close");
    }

    public HttpResponse setHeader(String name, String value) {
        headers.put(name, value);
        return this;
    }

    public HttpResponse setCookie(String name, String value, String path, boolean httpOnly) {
        StringBuilder cookieStr = new StringBuilder();
        cookieStr.append(name).append("=").append(value);
        if (path != null) cookieStr.append("; Path=").append(path);
        cookieStr.append("; Max-Age=86400; SameSite=Lax");
        if (httpOnly) cookieStr.append("; HttpOnly");
        setCookies.add(cookieStr.toString());
        return this;
    }

    public HttpResponse setBody(byte[] data, String contentType) {
        this.body = (data != null) ? data : new byte[0];
        setHeader("Content-Type", contentType);
        setHeader("Content-Length", String.valueOf(this.body.length));
        return this;
    }

    public HttpResponse setBody(String text, String contentType) {
        byte[] bytes = (text != null) ? text.getBytes(StandardCharsets.UTF_8) : new byte[0];
        return setBody(bytes, contentType);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public int getBodyLength() {
        return body.length;
    }

    /**
     * Gửi toàn bộ Response (Header + Body) qua OutputStream của Socket
     */
    public void send(OutputStream out, boolean sendBody) throws IOException {
        StringBuilder headerBuilder = new StringBuilder();
        // 1. Dòng trạng thái (Status Line)
        headerBuilder.append(HTTP_VERSION).append(" ").append(status.getCode()).append(" ").append(status.getReasonPhrase()).append("\r\n");

        // 2. Các dòng Headers
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            headerBuilder.append(entry.getKey()).append(": ").append(entry.getValue()).append("\r\n");
        }

        // Các header Set-Cookie
        for (String cookie : setCookies) {
            headerBuilder.append("Set-Cookie: ").append(cookie).append("\r\n");
        }

        headerBuilder.append("\r\n");

        // Ghi header
        out.write(headerBuilder.toString().getBytes(StandardCharsets.UTF_8));

        // 3. Ghi Body (nếu không phải HEAD request)
        if (sendBody && body.length > 0) {
            out.write(body);
        }
        out.flush();
    }

    // --- Các phương thức Factory hỗ trợ tạo nhanh phản hồi ---

    public static HttpResponse ok(byte[] content, String mimeType) {
        return new HttpResponse(HttpStatus.OK).setBody(content, mimeType);
    }

    public static HttpResponse ok(String content, String mimeType) {
        return new HttpResponse(HttpStatus.OK).setBody(content, mimeType);
    }

    public static HttpResponse created(String content, String mimeType) {
        return new HttpResponse(HttpStatus.CREATED).setBody(content, mimeType);
    }

    public static HttpResponse redirect(String location) {
        HttpResponse res = new HttpResponse(HttpStatus.FOUND);
        res.setHeader("Location", location);
        res.setHeader("Content-Length", "0");
        return res;
    }

    public static HttpResponse unauthorized(String message) {
        String html = createErrorHtml(401, "Unauthorized", message);
        HttpResponse res = new HttpResponse(HttpStatus.UNAUTHORIZED);
        res.setHeader("WWW-Authenticate", "Basic realm=\"Access to Admin Zone\"");
        return res.setBody(html, "text/html; charset=UTF-8");
    }

    public static HttpResponse forbidden(String message) {
        String html = createErrorHtml(403, "Forbidden", message);
        return new HttpResponse(HttpStatus.FORBIDDEN).setBody(html, "text/html; charset=UTF-8");
    }

    public static HttpResponse badRequest(String message) {
        String html = createErrorHtml(400, "Bad Request", message);
        return new HttpResponse(HttpStatus.BAD_REQUEST).setBody(html, "text/html; charset=UTF-8");
    }

    public static HttpResponse notFound(String message) {
        String html = createErrorHtml(404, "Not Found", message);
        return new HttpResponse(HttpStatus.NOT_FOUND).setBody(html, "text/html; charset=UTF-8");
    }

    public static HttpResponse methodNotAllowed(String message) {
        String html = createErrorHtml(405, "Method Not Allowed", message);
        HttpResponse res = new HttpResponse(HttpStatus.METHOD_NOT_ALLOWED).setBody(html, "text/html; charset=UTF-8");
        res.setHeader("Allow", "GET, POST, HEAD, PUT, DELETE");
        return res;
    }

    public static HttpResponse conflict(String message) {
        String html = createErrorHtml(409, "Conflict", message);
        return new HttpResponse(HttpStatus.CONFLICT).setBody(html, "text/html; charset=UTF-8");
    }

    public static HttpResponse internalServerError(String message) {
        String html = createErrorHtml(500, "Internal Server Error", message);
        return new HttpResponse(HttpStatus.INTERNAL_SERVER_ERROR).setBody(html, "text/html; charset=UTF-8");
    }

    private static String createErrorHtml(int code, String title, String description) {
        return "<!DOCTYPE html>\n" +
                "<html lang=\"vi\">\n" +
                "<head><meta charset=\"UTF-8\"><title>" + code + " - " + title + "</title>\n" +
                "<style>\n" +
                "  body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: #0f172a; color: #f8fafc; display: flex; align-items: center; justify-content: center; height: 100vh; margin: 0; }\n" +
                "  .box { text-align: center; background: #1e293b; padding: 40px; border-radius: 12px; box-shadow: 0 10px 25px rgba(0,0,0,0.5); max-width: 500px; border: 1px solid #334155; }\n" +
                "  h1 { font-size: 72px; margin: 0; color: #ef4444; }\n" +
                "  h2 { font-size: 24px; margin: 10px 0; color: #f1f5f9; }\n" +
                "  p { color: #94a3b8; font-size: 16px; margin-bottom: 25px; }\n" +
                "  a { display: inline-block; background: #3b82f6; color: white; padding: 10px 20px; border-radius: 6px; text-decoration: none; font-weight: 500; transition: 0.2s; }\n" +
                "  a:hover { background: #2563eb; }\n" +
                "</style></head>\n" +
                "<body>\n" +
                "  <div class=\"box\">\n" +
                "    <h1>" + code + "</h1>\n" +
                "    <h2>" + title + "</h2>\n" +
                "    <p>" + description + "</p>\n" +
                "    <a href=\"/\">Quay về Trang chủ</a>\n" +
                "  </div>\n" +
                "</body>\n" +
                "</html>";
    }
}
