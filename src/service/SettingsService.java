package service;

import model.SettingsConfig;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.prefs.Preferences;

/** Lưu cấu hình cá nhân bằng Java Preferences; bí mật database chỉ đọc từ environment. */
public final class SettingsService {
    private static final Preferences PREFS = Preferences.userRoot().node("restaurantSystem/settings");
    private SettingsService() {}

    public static SettingsConfig load(String username, String role) {
        String primary = PREFS.get("primaryHost", System.getProperty("restaurant.host", "localhost"));
        int primaryPort = integer("primaryPort", Integer.getInteger("restaurant.port", 1099));
        String backup = PREFS.get("backupHost", primary);
        int backupPort = integer("backupPort", primaryPort == 1099 ? 1100 : primaryPort + 1);
        return new SettingsConfig(
                new SettingsConfig.Account(PREFS.get("displayName", username), username, role, "Phiên hiện tại: " + username),
                new SettingsConfig.Connection(primary, primaryPort, backup, backupPort,
                        integer("timeoutMs", 5000), integer("reconnectIntervalMs", 3000),
                        PREFS.getBoolean("autoReconnect", true), PREFS.getBoolean("failover", true)),
                new SettingsConfig.Appearance(PREFS.getBoolean("darkMode", false), PREFS.get("language", "Tiếng Việt"), integer("fontSize", 13), PREFS.get("accent", "#EB8035")),
                new SettingsConfig.Restaurant(PREFS.get("restaurantName", "RestaurantSystem"), PREFS.get("restaurantLogo", ""), PREFS.get("restaurantAddress", ""), PREFS.get("restaurantPhone", ""), PREFS.get("invoiceInfo", ""), PREFS.get("currency", "VND"), PREFS.get("taxRate", "0"), PREFS.get("paymentInfo", "")),
                new SettingsConfig.Database(env("DB_HOST", "localhost"), integerEnv("DB_PORT", 3306), env("DB_NAME", "restaurant_db"), env("DB_USER", "root"), Boolean.parseBoolean(env("DB_TLS", "false")), integerEnv("DB_CONNECT_TIMEOUT", 5000)));
    }

    public static void savePersonal(SettingsConfig config) {
        SettingsConfig.Connection c = config.connection(); SettingsConfig.Appearance a = config.appearance(); SettingsConfig.Account account = config.account();
        PREFS.put("displayName", account.displayName()); PREFS.put("primaryHost", c.primaryHost()); PREFS.putInt("primaryPort", c.primaryPort()); PREFS.put("backupHost", c.backupHost()); PREFS.putInt("backupPort", c.backupPort()); PREFS.putInt("timeoutMs", c.timeoutMs()); PREFS.putInt("reconnectIntervalMs", c.reconnectIntervalMs()); PREFS.putBoolean("autoReconnect", c.autoReconnect()); PREFS.putBoolean("failover", c.failover()); PREFS.putBoolean("darkMode", a.darkMode()); PREFS.put("language", a.language()); PREFS.putInt("fontSize", a.fontSize()); PREFS.put("accent", a.accent());
    }

    public static void resetPersonal() { try { PREFS.clear(); } catch (Exception ignored) {} }
    public static boolean testEndpoint(String host, int port, int timeoutMs) { try (Socket socket = new Socket()) { socket.connect(new InetSocketAddress(host, port), Math.max(500, timeoutMs)); return true; } catch (Exception e) { return false; } }
    private static int integer(String key, int fallback) { return Math.max(1, PREFS.getInt(key, fallback)); }
    private static int integerEnv(String key, int fallback) { try { return Integer.parseInt(env(key, String.valueOf(fallback))); } catch (NumberFormatException e) { return fallback; } }
    private static String env(String key, String fallback) { String value = System.getenv(key); return value == null || value.isBlank() ? fallback : value; }
}
