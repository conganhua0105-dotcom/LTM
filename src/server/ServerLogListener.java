package server;

/**
 * Interface cho phép GUI hoặc các công cụ giám sát lắng nghe sự kiện từ Web Server
 */
public interface ServerLogListener {
    void onLog(String time, String level, String client, String message);
    void onRequestCompleted(String client, String method, String path, int statusCode, long durationMs, int bytesSent);
}
