package model;

/** Các nhóm cấu hình dùng chung cho các client. Mật khẩu database không nằm trong model lưu trữ local. */
public final class SettingsConfig {
    private final Account account;
    private final Connection connection;
    private final Appearance appearance;
    private final Restaurant restaurant;
    private final Database database;
    public SettingsConfig(Account account, Connection connection, Appearance appearance, Restaurant restaurant, Database database) { this.account = account; this.connection = connection; this.appearance = appearance; this.restaurant = restaurant; this.database = database; }
    public Account account() { return account; }
    public Connection connection() { return connection; }
    public Appearance appearance() { return appearance; }
    public Restaurant restaurant() { return restaurant; }
    public Database database() { return database; }

    public record Account(String displayName, String username, String role, String sessionInfo) {}
    public record Connection(String primaryHost, int primaryPort, String backupHost, int backupPort,
                             int timeoutMs, int reconnectIntervalMs, boolean autoReconnect, boolean failover) {}
    public record Appearance(boolean darkMode, String language, int fontSize, String accent) {}
    public record Restaurant(String name, String logo, String address, String phone,
                             String invoiceInfo, String currency, String taxRate, String paymentInfo) {}
    public record Database(String host, int port, String name, String username, boolean tls, int timeoutMs) {}
}
