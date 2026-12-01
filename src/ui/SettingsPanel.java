package ui;

import model.SettingsConfig;
import service.SettingsService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.function.Consumer;

/** Trang Settings dùng chung, có điều hướng tab thay vì hộp thoại rời rạc. */
public final class SettingsPanel extends JPanel {
    private final String username;
    private final String role;
    private final Consumer<SettingsConfig> onApply;
    private final Consumer<SettingsConfig.Restaurant> onBusinessSave;
    private final Runnable onCancel;
    private final java.util.function.BiConsumer<String, String> onPasswordChange;
    private SettingsConfig config;
    private final JTextField displayName = new JTextField();
    private final JTextField primaryHost = new JTextField(), primaryPort = new JTextField(), backupHost = new JTextField(), backupPort = new JTextField();
    private final JTextField timeout = new JTextField(), reconnect = new JTextField();
    private final JCheckBox autoReconnect = new JCheckBox("Tự động kết nối lại"), failover = new JCheckBox("Bật failover");
    private final JCheckBox darkMode = new JCheckBox("Dark Mode");
    private final JComboBox<String> language = new JComboBox<>(new String[]{"Tiếng Việt", "English"});
    private final JSpinner fontSize = new JSpinner(new SpinnerNumberModel(13, 10, 24, 1));
    private final JTextField accent = new JTextField();
    private final JTextField restaurantName = new JTextField(), restaurantLogo = new JTextField(), restaurantAddress = new JTextField(), restaurantPhone = new JTextField(), invoiceInfo = new JTextField(), currency = new JTextField(), taxRate = new JTextField(), paymentInfo = new JTextField();
    private final JTextField dbHost = new JTextField(), dbPort = new JTextField(), dbName = new JTextField(), dbUser = new JTextField(), dbTimeout = new JTextField();
    private final JCheckBox dbTls = new JCheckBox("TLS/SSL");
    private final JLabel status = new JLabel(" ");

    public SettingsPanel(String username, String role, Consumer<SettingsConfig> onApply, Runnable onCancel) {
        this(username, role, onApply, onCancel, (oldPassword, newPassword) -> {}, restaurant -> {});
    }
    public SettingsPanel(String username, String role, Consumer<SettingsConfig> onApply, Runnable onCancel, java.util.function.BiConsumer<String, String> onPasswordChange) {
        this(username, role, onApply, onCancel, onPasswordChange, restaurant -> {});
    }
    public SettingsPanel(String username, String role, Consumer<SettingsConfig> onApply, Runnable onCancel, java.util.function.BiConsumer<String, String> onPasswordChange, Consumer<SettingsConfig.Restaurant> onBusinessSave) {
        super(new BorderLayout(0, 12)); this.username = username; this.role = role; this.onApply = onApply; this.onCancel = onCancel; this.onPasswordChange = onPasswordChange; this.onBusinessSave = onBusinessSave; setBorder(new EmptyBorder(22, 26, 22, 26));
        config = SettingsService.load(username, role); build(); load(config);
    }

    private void build() {
        JLabel title = new JLabel("Cài đặt hệ thống"); title.setFont(new Font("Segoe UI", Font.BOLD, 25)); add(title, BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane(); tabs.addTab("Tài khoản", accountTab()); tabs.addTab("Kết nối", connectionTab()); tabs.addTab("Giao diện", appearanceTab());
        if ("ADMIN".equalsIgnoreCase(role)) tabs.addTab("Nhà hàng", restaurantTab());
        if ("SERVER_OPERATOR".equalsIgnoreCase(role)) tabs.addTab("Database", databaseTab());
        add(tabs, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout()); status.setForeground(new Color(38, 174, 108)); footer.add(status, BorderLayout.WEST); JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton save = action("Save", new Color(38, 174, 108)); save.addActionListener(e -> save()); JButton apply = action("Apply", new Color(29, 78, 216)); apply.addActionListener(e -> apply()); JButton cancel = action("Cancel", Color.GRAY); cancel.addActionListener(e -> onCancel.run()); JButton reset = action("Reset Default", new Color(180, 83, 9)); reset.addActionListener(e -> reset()); actions.add(save); actions.add(apply); actions.add(cancel); actions.add(reset); footer.add(actions, BorderLayout.EAST); add(footer, BorderLayout.SOUTH);
    }

    private JPanel accountTab() { JPanel p = form(); addRow(p, "Tên hiển thị", displayName); addRow(p, "Username", new JLabel(username)); addRow(p, "Vai trò", new JLabel(role)); addRow(p, "Phiên đăng nhập", new JLabel(config.account().sessionInfo())); JPasswordField old = new JPasswordField(), next = new JPasswordField(), confirm = new JPasswordField(); addRow(p, "Mật khẩu cũ", old); addRow(p, "Mật khẩu mới", next); addRow(p, "Xác nhận mật khẩu", confirm); JButton change = action("Đổi mật khẩu", new Color(29, 78, 216)); change.addActionListener(e -> { if (next.getPassword().length < 6 || !java.util.Arrays.equals(next.getPassword(), confirm.getPassword())) setStatus("Mật khẩu mới phải giống nhau và dài ít nhất 6 ký tự", true); else { onPasswordChange.accept(new String(old.getPassword()), new String(next.getPassword())); setStatus("Đã gửi yêu cầu đổi mật khẩu đến server", false); } }); addRow(p, "", change); return scroll(p); }
    private JPanel connectionTab() { JPanel p = form(); addRow(p, "Primary Server IP", primaryHost); addRow(p, "Primary Server Port", primaryPort); addRow(p, "Backup Server IP", backupHost); addRow(p, "Backup Server Port", backupPort); addRow(p, "Connection timeout (ms)", timeout); addRow(p, "Reconnect interval (ms)", reconnect); addRow(p, "", autoReconnect); addRow(p, "", failover); JButton testPrimary = action("Test Primary", new Color(29, 78, 216)); testPrimary.addActionListener(e -> test(primaryHost.getText(), primaryPort.getText(), "Primary")); JButton testBackup = action("Test Backup", new Color(29, 78, 216)); testBackup.addActionListener(e -> test(backupHost.getText(), backupPort.getText(), "Backup")); addRow(p, "Kiểm tra server", pair(testPrimary, testBackup)); return scroll(p); }
    private JPanel appearanceTab() { JPanel p = form(); addRow(p, "Chế độ sáng/tối", darkMode); addRow(p, "Ngôn ngữ", language); addRow(p, "Cỡ chữ", fontSize); addRow(p, "Màu chủ đạo", accent); JPanel preview = new JPanel(new BorderLayout()); preview.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY)); preview.add(new JLabel("Xem trước giao diện"), BorderLayout.CENTER); JButton applyPreview = action("Xem trước và áp dụng", new Color(29, 78, 216)); applyPreview.addActionListener(e -> setStatus("Đã áp dụng xem trước giao diện", false)); addRow(p, "", preview); addRow(p, "", applyPreview); return scroll(p); }
    private JPanel restaurantTab() { JPanel p = form(); addRow(p, "Tên nhà hàng", restaurantName); addRow(p, "Logo", restaurantLogo); addRow(p, "Địa chỉ", restaurantAddress); addRow(p, "Số điện thoại", restaurantPhone); addRow(p, "Thông tin hóa đơn", invoiceInfo); addRow(p, "Đơn vị tiền tệ", currency); addRow(p, "Thuế (%)", taxRate); addRow(p, "Thông tin thanh toán", paymentInfo); addRow(p, "", new JLabel("Lưu nghiệp vụ qua server/database khi Apply/Save")); return scroll(p); }
    private JPanel databaseTab() { JPanel p = form(); addRow(p, "DB Host", dbHost); addRow(p, "DB Port", dbPort); addRow(p, "DB Name", dbName); addRow(p, "Username", dbUser); addRow(p, "TLS/SSL", dbTls); addRow(p, "Connection Timeout", dbTimeout); addRow(p, "Password", new JLabel("Đọc từ DB_PASSWORD / secret store, không lưu local")); JButton test = action("Test Connection", new Color(29, 78, 216)); test.addActionListener(e -> test(dbHost.getText(), dbPort.getText(), "Database")); JButton reconnectDb = action("Reconnect", new Color(38, 174, 108)); reconnectDb.addActionListener(e -> test(dbHost.getText(), dbPort.getText(), "Database reconnect")); addRow(p, "", pair(test, reconnectDb)); return scroll(p); }

    private void load(SettingsConfig c) { displayName.setText(c.account().displayName()); SettingsConfig.Connection x=c.connection(); primaryHost.setText(x.primaryHost()); primaryPort.setText(String.valueOf(x.primaryPort())); backupHost.setText(x.backupHost()); backupPort.setText(String.valueOf(x.backupPort())); timeout.setText(String.valueOf(x.timeoutMs())); reconnect.setText(String.valueOf(x.reconnectIntervalMs())); autoReconnect.setSelected(x.autoReconnect()); failover.setSelected(x.failover()); SettingsConfig.Appearance a=c.appearance(); darkMode.setSelected(a.darkMode()); language.setSelectedItem(a.language()); fontSize.setValue(a.fontSize()); accent.setText(a.accent()); SettingsConfig.Restaurant r=c.restaurant(); restaurantName.setText(r.name()); restaurantLogo.setText(r.logo()); restaurantAddress.setText(r.address()); restaurantPhone.setText(r.phone()); invoiceInfo.setText(r.invoiceInfo()); currency.setText(r.currency()); taxRate.setText(r.taxRate()); paymentInfo.setText(r.paymentInfo()); SettingsConfig.Database d=c.database(); dbHost.setText(d.host()); dbPort.setText(String.valueOf(d.port())); dbName.setText(d.name()); dbUser.setText(d.username()); dbTls.setSelected(d.tls()); dbTimeout.setText(String.valueOf(d.timeoutMs())); }
    private SettingsConfig collect() { try { return new SettingsConfig(new SettingsConfig.Account(displayName.getText().trim(), username, role, config.account().sessionInfo()), new SettingsConfig.Connection(primaryHost.getText().trim(), Integer.parseInt(primaryPort.getText().trim()), backupHost.getText().trim(), Integer.parseInt(backupPort.getText().trim()), Integer.parseInt(timeout.getText().trim()), Integer.parseInt(reconnect.getText().trim()), autoReconnect.isSelected(), failover.isSelected()), new SettingsConfig.Appearance(darkMode.isSelected(), String.valueOf(language.getSelectedItem()), (Integer) fontSize.getValue(), accent.getText().trim()), new SettingsConfig.Restaurant(restaurantName.getText().trim(), restaurantLogo.getText().trim(), restaurantAddress.getText().trim(), restaurantPhone.getText().trim(), invoiceInfo.getText().trim(), currency.getText().trim(), taxRate.getText().trim(), paymentInfo.getText().trim()), new SettingsConfig.Database(dbHost.getText().trim(), Integer.parseInt(dbPort.getText().trim()), dbName.getText().trim(), dbUser.getText().trim(), dbTls.isSelected(), Integer.parseInt(dbTimeout.getText().trim()))); } catch (NumberFormatException e) { throw new IllegalArgumentException("Cổng/timeout phải là số hợp lệ"); } }
    private void save() { try { config=collect(); SettingsService.savePersonal(config); if ("ADMIN".equalsIgnoreCase(role)) onBusinessSave.accept(config.restaurant()); onApply.accept(config); setStatus("Đã lưu cài đặt", false); } catch (IllegalArgumentException e) { setStatus(e.getMessage(), true); } }
    private void apply() { save(); }
    private void reset() { SettingsService.resetPersonal(); config=SettingsService.load(username, role); load(config); setStatus("Đã khôi phục mặc định local", false); }
    private void test(String host, String port, String name) { try { boolean ok=SettingsService.testEndpoint(host.trim(), Integer.parseInt(port.trim()), Integer.parseInt(timeout.getText().trim())); setStatus(name + (ok ? " hoạt động" : " không phản hồi"), !ok); } catch (NumberFormatException e) { setStatus("Cổng/timeout không hợp lệ", true); } }
    private void setStatus(String value, boolean error) { status.setText(value); status.setForeground(error ? new Color(185,28,28) : new Color(38,174,108)); }
    private JPanel form() { JPanel p=new JPanel(new GridBagLayout()); p.setBorder(new EmptyBorder(12,12,12,12)); return p; }
    private JPanel scroll(JPanel p) { JPanel wrap=new JPanel(new BorderLayout()); wrap.add(p,BorderLayout.NORTH); return wrap; }
    private void addRow(JPanel p,String name,Component value) { GridBagConstraints g=new GridBagConstraints(); g.gridx=0;g.gridy=p.getComponentCount()/2;g.weightx=.25;g.fill=GridBagConstraints.HORIZONTAL;g.insets=new Insets(6,6,6,12);p.add(new JLabel(name),g);g.gridx=1;g.weightx=.75;g.insets=new Insets(6,0,6,6);p.add(value,g); }
    private JPanel pair(Component a,Component b) { JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0));p.add(a);p.add(b);return p; }
    private JButton action(String text, Color color) { JButton b=new JButton(text);b.setBackground(color);b.setForeground(Color.WHITE);b.setFocusPainted(false);return b; }
}
