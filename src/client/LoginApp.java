package client;

import database.DatabaseConnection;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.AbstractBorder;
import java.awt.*;
import java.awt.event.*;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.*;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class LoginApp extends JFrame {

    // =====================================================
    // COLOR PALETTE - Modern Restaurant POS
    // =====================================================

    private static final Color BACKGROUND = new Color(246, 248, 246);
    private static final Color CREAM = new Color(252, 253, 252);
    private static final Color WHITE = Color.WHITE;

    private static final Color EMERALD = new Color(22, 114, 83);
    private static final Color EMERALD_DARK = new Color(14, 79, 59);
    private static final Color DARK_LIGHT = new Color(27, 78, 61);

    private static final Color ORANGE = new Color(235, 128, 53);
    private static final Color ORANGE_LIGHT = new Color(255, 224, 202);

    private static final Color TEXT = new Color(27, 45, 37);
    private static final Color SUBTEXT = new Color(105, 122, 113);
    private static final Color BORDER = new Color(220, 231, 224);

    private static final Font FONT = new Font("Segoe UI", Font.PLAIN, 13);
    // =====================================================
    // COMPONENTS
    // =====================================================

    private final JTextField username = new JTextField();
    private final JPasswordField password = new JPasswordField();

    private JButton loginButton;
    private JButton showPasswordButton;

    private boolean passwordVisible = false;

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    public LoginApp() {
        super("RestaurantSystem | Quản lý nhà hàng");

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 740);
        setMinimumSize(new Dimension(950, 650));
        setLocationRelativeTo(null);

        getContentPane().setBackground(BACKGROUND);
        setContentPane(buildMainPanel());

        getRootPane().setDefaultButton(loginButton);
    }

    // =====================================================
    // MAIN LAYOUT
    // =====================================================

    private JPanel buildMainPanel() {

        JPanel main = new JPanel(new GridBagLayout());
        main.setBackground(BACKGROUND);
        main.setBorder(new EmptyBorder(30, 35, 30, 35));

        RoundedPanel card = new RoundedPanel(28, WHITE);
        card.setLayout(new GridLayout(1, 2));
        card.setPreferredSize(new Dimension(990, 620));

        card.add(buildBrandPanel());
        card.add(buildLoginPanel());

        main.add(card);

        return main;
    }

    // =====================================================
    // LEFT PANEL - BRANDING
    // =====================================================

    private JPanel buildBrandPanel() {

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(EMERALD_DARK);
        panel.setBorder(new EmptyBorder(42, 46, 32, 46));

        // Top brand section
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        JLabel brand = new JLabel("RestaurantSystem");
        brand.setFont(new Font("Segoe UI", Font.BOLD, 26));
        brand.setForeground(WHITE);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel brandSubtitle = new JLabel("RESTAURANT MANAGEMENT");
        brandSubtitle.setFont(new Font("Segoe UI", Font.BOLD, 9));
        brandSubtitle.setForeground(ORANGE_LIGHT);
        brandSubtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        brandSubtitle.setBorder(
                new EmptyBorder(7, 2, 0, 0)
        );

        top.add(brand);
        top.add(brandSubtitle);

        panel.add(top, BorderLayout.NORTH);

        // Center content
        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        center.add(Box.createVerticalGlue());

        JPanel goldLine = new JPanel();
        goldLine.setBackground(ORANGE);
        goldLine.setMaximumSize(new Dimension(48, 4));
        goldLine.setPreferredSize(new Dimension(48, 4));
        goldLine.setAlignmentX(Component.LEFT_ALIGNMENT);

        center.add(goldLine);
        center.add(Box.createVerticalStrut(28));

        JLabel heading = new JLabel(
                "<html>Vận hành thông minh,<br>phục vụ tận tâm.</html>"
        );

        heading.setFont(new Font("Segoe UI", Font.BOLD, 32));
        heading.setForeground(WHITE);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel description = new JLabel(
                "<html><div style='width:310px; line-height:1.8;'>"
                        + "Một nền tảng quản lý nhà hàng hiện đại, "
                        + "kết nối quy trình vận hành, nhân viên, "
                        + "phòng bàn, bếp và thu ngân trong cùng một hệ thống."
                        + "</div></html>"
        );

        description.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        description.setForeground(new Color(195, 194, 184));
        description.setAlignmentX(Component.LEFT_ALIGNMENT);
        description.setBorder(new EmptyBorder(20, 0, 0, 0));

        center.add(heading);
        center.add(description);
        center.add(Box.createVerticalStrut(35));

        JPanel status = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        status.setOpaque(false);
        status.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel statusLabel = new JLabel("●  HỆ THỐNG ĐANG HOẠT ĐỘNG");
        statusLabel.setFont(new Font("Segoe UI", Font.BOLD, 10));
        statusLabel.setForeground(new Color(181, 232, 205));
        status.add(statusLabel);
        center.add(status);

        
        center.add(Box.createVerticalGlue());

        panel.add(center, BorderLayout.CENTER);

        // Footer
        JPanel footerPanel = new JPanel(new BorderLayout());
        footerPanel.setOpaque(false);
        footerPanel.setBorder(new EmptyBorder(14, 0, 0, 0));

        JLabel footer = new JLabel("© 2026 RestaurantSystem");
        footer.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        footer.setForeground(new Color(145, 145, 135));

        JLabel version = new JLabel("VERSION 1.0");
        version.setFont(new Font("Segoe UI", Font.BOLD, 9));
        version.setForeground(ORANGE_LIGHT);

        footerPanel.add(footer, BorderLayout.WEST);
        footerPanel.add(version, BorderLayout.EAST);

        panel.add(footerPanel, BorderLayout.SOUTH);

        return panel;
    }

    // =====================================================
    // RIGHT PANEL - LOGIN
    // =====================================================

    private JPanel buildLoginPanel() {

        JPanel panel = new JPanel();
        panel.setBackground(CREAM);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(48, 54, 32, 54));

        // Heading
        JLabel eyebrow = new JLabel("KHU VỰC NHÂN VIÊN");
        eyebrow.setFont(new Font("Segoe UI", Font.BOLD, 9));
        eyebrow.setForeground(EMERALD);
        eyebrow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel heading = new JLabel("Chào mừng trở lại");
        heading.setFont(new Font("Segoe UI", Font.BOLD, 28));
        heading.setForeground(TEXT);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel description = new JLabel(
                "Đăng nhập để bắt đầu ca làm việc của bạn."
        );

        description.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        description.setForeground(SUBTEXT);
        description.setAlignmentX(Component.LEFT_ALIGNMENT);

        panel.add(eyebrow);
        panel.add(Box.createVerticalStrut(12));
        panel.add(heading);
        panel.add(Box.createVerticalStrut(9));
        panel.add(description);

        panel.add(Box.createVerticalStrut(34));

        // Username
        panel.add(createLabel("TÊN ĐĂNG NHẬP"));
        panel.add(Box.createVerticalStrut(9));

        styleInput(username);
        username.setToolTipText("Nhập tên đăng nhập");

        panel.add(username);

        panel.add(Box.createVerticalStrut(23));

        // Password
        panel.add(createLabel("MẬT KHẨU"));
        panel.add(Box.createVerticalStrut(9));

        JPanel passwordPanel = createPasswordPanel();
        panel.add(passwordPanel);

        panel.add(Box.createVerticalStrut(26));

        // Login button
        loginButton = new RoundedButton("ĐĂNG NHẬP", 12);

        styleLoginButton(loginButton);

        loginButton.addActionListener(e -> signIn());

        panel.add(loginButton);

        panel.add(Box.createVerticalGlue());

        // Bottom footer
        JPanel footerPanel = new JPanel();
        footerPanel.setOpaque(false);
        footerPanel.setLayout(new BoxLayout(
                footerPanel, BoxLayout.Y_AXIS
        ));

        JPanel divider = new JPanel();
        divider.setBackground(BORDER);
        divider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        divider.setPreferredSize(new Dimension(300, 1));
        divider.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel footer = new JLabel(
                "RestaurantSystem  |  QUẢN LÝ NHÀ HÀNG"
        );

        footer.setFont(new Font("Segoe UI", Font.PLAIN, 9));
        footer.setForeground(SUBTEXT);
        footer.setAlignmentX(Component.LEFT_ALIGNMENT);
        footer.setBorder(new EmptyBorder(15, 0, 0, 0));

        footerPanel.add(divider);
        footerPanel.add(footer);

        panel.add(footerPanel);

        return panel;
    }

    // =====================================================
    // PASSWORD FIELD
    // =====================================================

    private JPanel createPasswordPanel() {

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(WHITE);
        wrapper.setBorder(new RoundedBorder(BORDER, 12));
        wrapper.setPreferredSize(new Dimension(300, 46));
        wrapper.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 46)
        );
        wrapper.setAlignmentX(Component.LEFT_ALIGNMENT);

        password.setFont(FONT);
        password.setForeground(TEXT);
        password.setBackground(WHITE);
        password.setCaretColor(EMERALD);
        password.setEchoChar('•');
        password.setBorder(new EmptyBorder(10, 13, 10, 5));

        showPasswordButton = new JButton("HIỆN");
        showPasswordButton.setFont(
                new Font("Segoe UI", Font.BOLD, 9)
        );
        showPasswordButton.setForeground(EMERALD);
        showPasswordButton.setBackground(WHITE);
        showPasswordButton.setBorder(
                new EmptyBorder(0, 12, 0, 13)
        );
        showPasswordButton.setFocusPainted(false);
        showPasswordButton.setContentAreaFilled(false);
        showPasswordButton.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        showPasswordButton.addActionListener(e -> togglePassword());

        wrapper.add(password, BorderLayout.CENTER);
        wrapper.add(showPasswordButton, BorderLayout.EAST);

        addFocusEffect(password, wrapper);

        return wrapper;
    }

    private void togglePassword() {

        passwordVisible = !passwordVisible;

        if (passwordVisible) {
            password.setEchoChar((char) 0);
            showPasswordButton.setText("ẨN");
            showPasswordButton.setToolTipText("Ẩn mật khẩu");
        } else {
            password.setEchoChar('•');
            showPasswordButton.setText("HIỆN");
            showPasswordButton.setToolTipText("Hiện mật khẩu");
        }

        password.requestFocusInWindow();
    }

    // =====================================================
    // INPUT HELPERS
    // =====================================================

    private JLabel createLabel(String text) {

        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", Font.BOLD, 9));
        label.setForeground(new Color(83, 105, 94));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);

        return label;
    }

    private void styleInput(JTextField field) {

        field.setFont(FONT);
        field.setForeground(TEXT);
        field.setBackground(WHITE);
        field.setCaretColor(EMERALD);

        field.setBorder(BorderFactory.createCompoundBorder(
                new RoundedBorder(BORDER, 12),
                new EmptyBorder(10, 13, 10, 13)
        ));

        field.setPreferredSize(new Dimension(300, 46));
        field.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 46)
        );

        field.setAlignmentX(Component.LEFT_ALIGNMENT);

        addFocusEffect(field, field);
    }

    private void addFocusEffect(
            JTextField field,
            JComponent wrapper
    ) {

        field.addFocusListener(new FocusAdapter() {

            @Override
            public void focusGained(FocusEvent e) {

                wrapper.setBorder(
                        new RoundedBorder(EMERALD, 12)
                );
            }

            @Override
            public void focusLost(FocusEvent e) {

                wrapper.setBorder(
                        new RoundedBorder(BORDER, 12)
                );
            }
        });
    }

    // =====================================================
    // LOGIN BUTTON STYLE
    // =====================================================

    private void styleLoginButton(JButton button) {

        button.setFont(new Font("Segoe UI", Font.BOLD, 11));
        button.setForeground(WHITE);
        button.setBackground(EMERALD);

        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setOpaque(true);

        button.setCursor(
                Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        );

        button.setPreferredSize(new Dimension(300, 49));
        button.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 49)
        );

        button.setAlignmentX(Component.LEFT_ALIGNMENT);

        button.addMouseListener(new MouseAdapter() {

            @Override
            public void mouseEntered(MouseEvent e) {
                button.setBackground(DARK_LIGHT);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                button.setBackground(EMERALD_DARK);
            }
        });
    }

    // =====================================================
    // LOGIN LOGIC
    // =====================================================

    private void signIn() {

        String u = username.getText().trim();
        char[] pw = password.getPassword();

        if (u.isBlank() || pw.length == 0) {

            JOptionPane.showMessageDialog(
                    this,
                    "Vui lòng nhập tên đăng nhập và mật khẩu.",
                    "Thông báo",
                    JOptionPane.WARNING_MESSAGE
            );

            Arrays.fill(pw, '\0');
            return;
        }

        String role = null;

        setLoginLoading(true);

        try {

            ensureAuthSchema();

            try (Connection c = DatabaseConnection.getConnection();
                 PreparedStatement q = c.prepareStatement(
                         "SELECT password_hash, role, active "
                                 + "FROM app_users WHERE username=?"
                 )) {

                q.setString(1, u);

                try (ResultSet rs = q.executeQuery()) {

                    if (!rs.next()
                            || !rs.getBoolean("active")
                            || !verify(pw, rs.getString("password_hash"))) {

                        JOptionPane.showMessageDialog(
                                this,
                                "Tên đăng nhập hoặc mật khẩu không chính xác.",
                                "Đăng nhập thất bại",
                                JOptionPane.ERROR_MESSAGE
                        );

                        password.setText("");
                        password.requestFocus();

                        return;
                    }

                    role = rs.getString("role");
                }
            }

            // Save username
            System.setProperty("restaurant.username", u);

            // Open interface based on database role
            switch (role) {

                case "ADMIN" ->
                        new AdminClient(u).setVisible(true);

                case "STAFF" ->
                        new StaffClient().setVisible(true);

                case "KITCHEN" ->
                        new KitchenClient().setVisible(true);

                case "CASHIER" ->
                        new CashierClient().setVisible(true);

                default -> {

                    JOptionPane.showMessageDialog(
                            this,
                            "Tài khoản chưa được cấp quyền hợp lệ.",
                            "Không có quyền truy cập",
                            JOptionPane.ERROR_MESSAGE
                    );

                    return;
                }
            }

            dispose();

        } catch (Exception ex) {

            JOptionPane.showMessageDialog(
                    this,
                    "Không thể đăng nhập.\n\n"
                            + ex.getMessage()
                            + "\n\nVui lòng kiểm tra MySQL và database.",
                    "Lỗi kết nối",
                    JOptionPane.ERROR_MESSAGE
            );

        } finally {

            Arrays.fill(pw, '\0');
            setLoginLoading(false);
        }
    }

    private void setLoginLoading(boolean loading) {

        loginButton.setEnabled(!loading);
        loginButton.setText(
                loading ? "ĐANG XÁC THỰC..." : "ĐĂNG NHẬP"
        );

        username.setEnabled(!loading);
        password.setEnabled(!loading);
    }

    // =====================================================
    // DATABASE SCHEMA
    // =====================================================

    public static void ensureAuthSchema() throws Exception {

        try (Connection c = DatabaseConnection.getConnection();
             Statement s = c.createStatement()) {

            s.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS app_users("
                            + "user_id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                            + "username VARCHAR(60) NOT NULL UNIQUE,"
                            + "password_hash VARCHAR(255) NOT NULL,"
                            + "role VARCHAR(20) NOT NULL,"
                            + "full_name VARCHAR(120),"
                            + "active TINYINT(1) NOT NULL DEFAULT 1,"
                            + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                            + ")"
            );

            s.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS client_sessions("
                            + "client_id VARCHAR(64) PRIMARY KEY,"
                            + "username VARCHAR(60) NOT NULL,"
                            + "role VARCHAR(20) NOT NULL,"
                            + "ip VARCHAR(64),"
                            + "hostname VARCHAR(255),"
                            + "login_time BIGINT NOT NULL,"
                            + "last_activity_time BIGINT NOT NULL,"
                            + "logout_time BIGINT NULL,"
                            + "status VARCHAR(16) NOT NULL,"
                            + "INDEX idx_client_status(status),"
                            + "INDEX idx_client_login(login_time)"
                            + ")"
            );

            s.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS sync_events("
                            + "event_id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                            + "node_id VARCHAR(80) NOT NULL,"
                            + "event_type VARCHAR(40) NOT NULL,"
                            + "event_data TEXT,"
                            + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,"
                            + "INDEX idx_sync_created(created_at)"
                            + ")"
            );
        }

        /*
         * Tạo tài khoản mẫu nếu chưa tồn tại.
         * Nếu không muốn tự động tạo tài khoản mẫu,
         * hãy bỏ 4 dòng seed bên dưới.
         */

        seed("admin", "admin123", "ADMIN", "Administrator");
        seed("staff", "123456", "STAFF", "Nhân viên phục vụ");
        seed("kitchen", "123456", "KITCHEN", "Nhân viên bếp");
        seed("cashier", "123456", "CASHIER", "Nhân viên thu ngân");
    }

    // =====================================================
    // PASSWORD HASHING - PBKDF2
    // =====================================================

    public static String hash(char[] password) throws Exception {

        byte[] salt = new byte[16];
        SecureRandom.getInstanceStrong().nextBytes(salt);

        PBEKeySpec spec = new PBEKeySpec(
                password,
                salt,
                120000,
                256
        );

        try {

            byte[] key = SecretKeyFactory
                    .getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();

            return "PBKDF2$120000$"
                    + Base64.getEncoder().encodeToString(salt)
                    + "$"
                    + Base64.getEncoder().encodeToString(key);

        } finally {
            spec.clearPassword();
        }
    }

    private static boolean verify(
            char[] password,
            String stored
    ) throws Exception {

        if (stored == null) {
            return false;
        }

        String[] parts = stored.split("\\$");

        if (parts.length != 4 || !parts[0].equals("PBKDF2")) {
            return false;
        }

        byte[] salt;
        byte[] expected;
        int iterations;

        try {

            iterations = Integer.parseInt(parts[1]);
            salt = Base64.getDecoder().decode(parts[2]);
            expected = Base64.getDecoder().decode(parts[3]);

        } catch (IllegalArgumentException ex) {
            return false;
        }

        if (iterations < 10000
                || iterations > 1000000
                || expected.length != 32) {

            return false;
        }

        PBEKeySpec spec = new PBEKeySpec(
                password,
                salt,
                iterations,
                expected.length * 8
        );

        try {

            byte[] actual = SecretKeyFactory
                    .getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();

            return MessageDigest.isEqual(expected, actual);

        } finally {
            spec.clearPassword();
        }
    }

    // =====================================================
    // SEED DEFAULT USERS
    // =====================================================

    private static void seed(
            String username,
            String rawPassword,
            String role,
            String fullName
    ) throws Exception {

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement q = c.prepareStatement(
                     "SELECT 1 FROM app_users WHERE username=?"
             )) {

            q.setString(1, username);

            try (ResultSet rs = q.executeQuery()) {

                if (rs.next()) {
                    return;
                }
            }
        }

        char[] password = rawPassword.toCharArray();

        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement q = c.prepareStatement(
                     "INSERT INTO app_users "
                             + "(username, password_hash, role, full_name) "
                             + "VALUES (?, ?, ?, ?)"
             )) {

            q.setString(1, username);
            q.setString(2, hash(password));
            q.setString(3, role);
            q.setString(4, fullName);

            q.executeUpdate();

        } finally {
            Arrays.fill(password, '\0');
        }
    }

    // =====================================================
    // MAIN
    // =====================================================

    public static void main(String[] args) {

        System.setProperty(
                "awt.useSystemAAFontSettings",
                "on"
        );

        System.setProperty("swing.aatext", "true");

        SwingUtilities.invokeLater(() -> {

            try {
                UIManager.setLookAndFeel(
                        UIManager.getSystemLookAndFeelClassName()
                );
            } catch (Exception ignored) {
            }

            new LoginApp().setVisible(true);
        });
    }

    // =====================================================
    // SMALL HELPER
    // =====================================================

    private static final class RoundedPanel extends JPanel {

        private final int radius;
        private final Color fill;

        private RoundedPanel(int radius, Color fill) {
            this.radius = radius;
            this.fill = fill;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(fill);
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1,
                    radius, radius);
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    private static final class RoundedButton extends JButton {

        private final int radius;

        private RoundedButton(String text, int radius) {
            super(text);
            this.radius = radius;
            setContentAreaFilled(false);
            setBorderPainted(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(getBackground());
            g.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    private static final class RoundedBorder extends AbstractBorder {

        private final Color color;
        private final int radius;

        private RoundedBorder(Color color, int radius) {
            this.color = color;
            this.radius = radius;
        }

        @Override
        public void paintBorder(Component component, Graphics graphics,
                                 int x, int y, int width, int height) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(color);
            g.drawRoundRect(x, y, width - 1, height - 1, radius, radius);
            g.dispose();
        }

        @Override
        public Insets getBorderInsets(Component component) {
            return new Insets(1, 1, 1, 1);
        }
    }

}
