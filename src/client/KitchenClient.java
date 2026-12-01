package client;

import model.Menu;
import model.Message;
import model.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.GridBagLayout;
import java.awt.Toolkit;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Kitchen Display System: dữ liệu và trạng thái đều đến từ server. */
public class KitchenClient extends JFrame {
    private static final Color BG = new Color(244, 247, 251), PANEL = Color.WHITE, CARD = new Color(249, 251, 255), HOT = new Color(255, 241, 240);
    private static final Color TEXT = new Color(23, 32, 51), MUTED = new Color(82, 99, 122), BORDER = new Color(203, 213, 225);
    private static final Color AMBER = new Color(180, 83, 9), BLUE = new Color(29, 78, 216), GREEN = new Color(21, 128, 61), RED = new Color(185, 28, 28);
    private final Map<Long, Protocol.Order> orders = new LinkedHashMap<>();
    private final Map<Long, String> pending = new HashMap<>();
    private final Map<Long, Long> pendingSince = new HashMap<>();
    private final JPanel content = new JPanel(new CardLayout());
    private final JPanel board = new JPanel(new GridLayout(1, 3, 14, 0));
    private JPanel waitingBody, cookingBody, readyBody;
    private final JPanel historyList = new JPanel();
    private final JComboBox<String> filter = new JComboBox<>(new String[]{"Tất cả", "NEW", "COOKING", "READY"});
    private final JComboBox<String> sort = new JComboBox<>(new String[]{"Cũ trước", "Mới trước"});
    private final JTextField search = new JTextField();
    private final JTextField historySearch = new JTextField();
    private final JLabel connection = text("Offline", 12, false, RED);
    private final JLabel clock = text("--:--", 18, true, TEXT);
    private final JLabel feedback = text("Đang chờ dữ liệu từ server", 12, false, MUTED);
    private final String username;
    private NetworkClient net;
    private javax.swing.Timer refreshTimer;
    private javax.swing.Timer timeoutTimer;

    public KitchenClient() {
        super("RestaurantSystem · Màn hình bếp");
        username = System.getProperty("restaurant.username", "");
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setSize(1500, 920); setMinimumSize(new Dimension(1120, 700)); setLocationRelativeTo(null);
        buildWindow(); initNetwork();
        refreshTimer = new javax.swing.Timer(1000, e -> { clock.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))); renderBoard(); });
        timeoutTimer = new javax.swing.Timer(1000, e -> checkTimeouts());
        refreshTimer.start(); timeoutTimer.start();
        addWindowListener(new java.awt.event.WindowAdapter() { @Override public void windowClosing(java.awt.event.WindowEvent e) { logout(); } });
    }

    private void buildWindow() {
        JPanel root = new JPanel(new BorderLayout()); root.setBackground(BG); root.add(buildHeader(), BorderLayout.NORTH);
        content.setOpaque(false); content.add(buildBoardPage(), "board"); content.add(buildHistoryPage(), "history"); content.add(buildSettingsPage(), "settings");
        root.add(content, BorderLayout.CENTER); setContentPane(root);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("F5"), "refresh");
        getRootPane().getActionMap().put("refresh", new AbstractAction() { public void actionPerformed(java.awt.event.ActionEvent e) { refreshData(); } });
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(18, 0)); header.setBackground(PANEL); header.setBorder(new EmptyBorder(16, 22, 16, 22));
        JPanel title = new JPanel(new GridLayout(2, 1, 0, 2)); title.setOpaque(false); title.add(text("MÀN HÌNH BẾP", 22, true, TEXT)); title.add(text("Theo dõi và xử lý món theo thời gian thực", 12, false, MUTED)); header.add(title, BorderLayout.WEST);
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); nav.setOpaque(false);
        JButton boardButton = button("Đơn đang xử lý", PANEL, TEXT); boardButton.addActionListener(e -> showPage("board"));
        JButton historyButton = button("Lịch sử", PANEL, TEXT); historyButton.addActionListener(e -> { showPage("history"); requestHistory(); });
        JButton settingsButton = button("Cài đặt", PANEL, TEXT); settingsButton.addActionListener(e -> showPage("settings"));
        JButton refresh = button("↻ Làm mới", PANEL, TEXT); refresh.addActionListener(e -> refreshData());
        JButton logout = button("Đăng xuất", new Color(254, 226, 226), RED); logout.addActionListener(e -> logout());
        nav.add(connection); nav.add(clock); nav.add(boardButton); nav.add(historyButton); nav.add(settingsButton); nav.add(refresh); nav.add(logout); header.add(nav, BorderLayout.EAST); return header;
    }

    private JPanel buildBoardPage() {
        JPanel page = new JPanel(new BorderLayout(0, 12)); page.setOpaque(false); page.setBorder(new EmptyBorder(16, 18, 18, 18));
        JPanel toolbar = new JPanel(new BorderLayout(10, 0)); toolbar.setOpaque(false);
        search.setColumns(28); search.setToolTipText("Tìm theo mã đơn hoặc số bàn"); search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() { public void insertUpdate(javax.swing.event.DocumentEvent e) { renderBoard(); } public void removeUpdate(javax.swing.event.DocumentEvent e) { renderBoard(); } public void changedUpdate(javax.swing.event.DocumentEvent e) { renderBoard(); } });
        toolbar.add(search, BorderLayout.WEST); toolbar.add(filter, BorderLayout.CENTER); toolbar.add(sort, BorderLayout.EAST); filter.addActionListener(e -> renderBoard()); sort.addActionListener(e -> renderBoard()); page.add(toolbar, BorderLayout.NORTH);
        board.setBackground(BG); JPanel waiting = column("CHỜ CHẾ BIẾN", "Đơn mới gửi xuống bếp", RED); JPanel cooking = column("ĐANG CHẾ BIẾN", "Món đang được thực hiện", AMBER); JPanel ready = column("HOÀN THÀNH", "Sẵn sàng phục vụ", GREEN); waitingBody = columnBody(waiting); cookingBody = columnBody(cooking); readyBody = columnBody(ready); board.add(waiting); board.add(cooking); board.add(ready); page.add(board, BorderLayout.CENTER); page.add(feedback, BorderLayout.SOUTH); return page;
    }

    private JPanel buildHistoryPage() {
        JPanel page = pagePanel("Lịch sử chế biến", "Dữ liệu lịch sử lấy từ server/database");
        JPanel toolbar = new JPanel(new BorderLayout(8, 0)); toolbar.setOpaque(false); toolbar.add(historySearch, BorderLayout.CENTER); JButton find = button("Tìm", BLUE, Color.WHITE); find.addActionListener(e -> requestHistory()); toolbar.add(find, BorderLayout.EAST); page.add(toolbar, BorderLayout.NORTH);
        historyList.setLayout(new BoxLayout(historyList, BoxLayout.Y_AXIS)); historyList.setOpaque(false); JScrollPane scroll = new JScrollPane(historyList); scroll.setBorder(BorderFactory.createEmptyBorder()); page.add(scroll, BorderLayout.CENTER); return page;
    }

    private JPanel buildSettingsPage() {
        JPanel page = pagePanel("Cài đặt", "Kết nối máy chủ và phiên làm việc"); JPanel form = new JPanel(new GridLayout(0, 2, 8, 8)); form.setOpaque(false);
        JTextField host = new JTextField(System.getProperty("restaurant.host", "localhost")); JTextField port = new JTextField(System.getProperty("restaurant.port", "1099")); form.add(new JLabel("Máy chủ RMI")); form.add(host); form.add(new JLabel("Cổng")); form.add(port); page.add(form, BorderLayout.NORTH);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT)); actions.setOpaque(false); JButton reconnect = button("Kết nối lại", GREEN, Color.WHITE); reconnect.addActionListener(e -> reconnect(host.getText(), port.getText())); actions.add(reconnect); page.add(actions, BorderLayout.CENTER); return page;
    }

    private JPanel pagePanel(String title, String subtitle) { JPanel p = new JPanel(new BorderLayout(16, 16)); p.setOpaque(false); p.setBorder(new EmptyBorder(26, 28, 24, 28)); JPanel h = new JPanel(new GridLayout(2, 1, 0, 3)); h.setOpaque(false); h.add(text(title, 24, true, TEXT)); h.add(text(subtitle, 12, false, MUTED)); p.add(h, BorderLayout.NORTH); return p; }
    private JPanel column(String title, String subtitle, Color accent) { JPanel p = new JPanel(new BorderLayout(0, 10)); p.setBackground(PANEL); p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER, 1, true), new EmptyBorder(14, 14, 14, 14))); JPanel h = new JPanel(new GridLayout(2, 1, 0, 3)); h.setOpaque(false); h.add(text("●  " + title, 17, true, accent)); h.add(text(subtitle, 11, false, MUTED)); p.add(h, BorderLayout.NORTH); return p; }
    private JPanel columnBody(JPanel column) { JPanel body = new JPanel(); body.setOpaque(false); body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS)); column.add(new JScrollPane(body), BorderLayout.CENTER); return body; }

    private void renderBoard() {
        if (board.getComponentCount() < 3) return;
        fill(waitingBody, tickets("NEW"), "Chưa có đơn chờ chế biến"); fill(cookingBody, tickets("COOKING"), "Chưa có đơn đang chế biến"); fill(readyBody, tickets("READY"), "Chưa có món hoàn thành");
        totalLabel();
    }

    private void fill(JPanel body, List<Ticket> list, String empty) { body.removeAll(); if (list.isEmpty()) body.add(emptyState(empty)); else for (Ticket t : list) { body.add(ticketCard(t)); body.add(Box.createVerticalStrut(12)); } body.revalidate(); body.repaint(); }
    private List<Ticket> tickets(String status) {
        String selected = String.valueOf(filter.getSelectedItem()); String q = search.getText().trim().toLowerCase(Locale.ROOT); Map<String, Ticket> grouped = new LinkedHashMap<>();
        for (Protocol.Order o : orders.values()) { if (!status.equalsIgnoreCase(o.status())) continue; if (!"Tất cả".equals(selected) && !selected.equalsIgnoreCase(o.status())) continue; if (!q.isBlank() && !String.valueOf(o.table()).contains(q) && !String.valueOf(o.id()).contains(q)) continue; grouped.computeIfAbsent(o.table() + "|" + o.status(), k -> new Ticket(o.table(), o.status(), o.created())).items.add(o); }
        List<Ticket> result = new ArrayList<>(grouped.values()); result.sort(Comparator.comparingLong(Ticket::created)); if ("Mới trước".equals(sort.getSelectedItem())) Collections.reverse(result); return result;
    }

    private JPanel ticketCard(Ticket t) {
        long elapsed = Math.max(0, Duration.ofMillis(System.currentTimeMillis() - t.created).toMinutes()); boolean late = elapsed >= 15; JPanel card = new JPanel(new BorderLayout(0, 10)); card.setOpaque(true); card.setBackground(late ? HOT : CARD); card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(late ? RED : BORDER, late ? 2 : 1, true), new EmptyBorder(14, 14, 14, 14))); card.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false); head.add(text("BÀN " + t.table, 22, true, TEXT), BorderLayout.WEST); head.add(text((late ? "⚠ " : "") + elapsed + " phút", 14, true, late ? RED : AMBER), BorderLayout.EAST); card.add(head, BorderLayout.NORTH);
        JPanel items = new JPanel(); items.setOpaque(false); items.setLayout(new BoxLayout(items, BoxLayout.Y_AXIS)); for (Protocol.Order o : t.items) { Menu.Dish d = Menu.get(o.dish()); String name = d == null ? o.dish() : d.name(); JPanel row = new JPanel(new BorderLayout(12, 0)); row.setOpaque(false); row.add(text(o.qty() + "×", 18, true, AMBER), BorderLayout.WEST); JPanel detail = new JPanel(new GridLayout(o.note().isBlank() ? 1 : 2, 1, 0, 2)); detail.setOpaque(false); detail.add(text(name, 15, true, TEXT)); if (!o.note().isBlank()) detail.add(text("Ghi chú: " + o.note(), 12, false, AMBER)); row.add(detail, BorderLayout.CENTER); items.add(row); } card.add(items, BorderLayout.CENTER);
        JPanel foot = new JPanel(new BorderLayout(8, 0)); foot.setOpaque(false); foot.add(text("Mã đơn #" + t.items.get(0).id(), 11, false, MUTED), BorderLayout.WEST); JButton action = button(actionText(t.status), actionColor(t.status), Color.WHITE); boolean waiting = t.items.stream().anyMatch(o -> pending.containsKey(o.id())); action.setEnabled(!waiting && !"READY".equals(t.status)); action.addActionListener(e -> advance(t)); foot.add(action, BorderLayout.EAST); card.add(foot, BorderLayout.SOUTH); return card;
    }

    private String actionText(String s) { return "NEW".equals(s) ? "▶ Bắt đầu chế biến" : "COOKING".equals(s) ? "✓ Báo hoàn thành" : "Đã sẵn sàng"; }
    private Color actionColor(String s) { return "NEW".equals(s) ? AMBER : "COOKING".equals(s) ? GREEN : BLUE; }
    private void advance(Ticket t) { String next = "NEW".equals(t.status) ? "COOKING" : "READY"; long now = System.currentTimeMillis(); for (Protocol.Order o : t.items) { pending.put(o.id(), next); pendingSince.put(o.id(), now); send(new Message(Message.Type.UPDATE_COOK_STATUS, "KITCHEN", t.table, o.id() + "\t" + next)); } feedback.setText("Đang chờ server xác nhận…"); renderBoard(); }

    private void receive(Message m) {
        switch (m.getType()) {
            case MENU_UPDATE -> Menu.applyServerSnapshot(m.getContent());
            case NEW_ORDER_NOTIFY -> { parseOrder(m.getContent()); playAlert(); feedback.setText("Có đơn mới từ bàn " + m.getTableNo()); renderBoard(); }
            case SNAPSHOT -> { orders.clear(); for (String line : m.getContent().split("\\n")) parseOrder(line); pending.entrySet().removeIf(e -> { Protocol.Order o = orders.get(e.getKey()); boolean done = o != null && e.getValue().equalsIgnoreCase(o.status()); if (done) pendingSince.remove(e.getKey()); return done; }); renderBoard(); }
            case ERROR -> { pending.clear(); pendingSince.clear(); feedback.setText("Lỗi server: " + m.getContent()); feedback.setForeground(RED); renderBoard(); }
            case HISTORY -> renderHistory(m.getContent());
            default -> { }
        }
    }

    private void parseOrder(String line) { if (line == null || line.isBlank()) return; try { Protocol.Order o = Protocol.parse(line); if (!"PAID".equalsIgnoreCase(o.status())) orders.put(o.id(), o); } catch (RuntimeException ignored) { } }
    private void requestHistory() { send(new Message(Message.Type.REQUEST_HISTORY, "KITCHEN", 0, historySearch.getText().trim())); }
    private void renderHistory(String data) { historyList.removeAll(); for (String line : data.split("\\n")) { if (line.isBlank()) continue; String[] p = line.split("\\t", -1); if (p.length >= 6) { JPanel row = new JPanel(new BorderLayout()); row.setAlignmentX(Component.LEFT_ALIGNMENT); row.setBackground(Color.WHITE); row.setBorder(new EmptyBorder(12, 12, 12, 12)); row.add(text("Đơn #" + p[0] + " · Bàn " + p[1] + " · " + p[2] + " · " + p[5], 13, true, TEXT), BorderLayout.WEST); historyList.add(row); historyList.add(Box.createVerticalStrut(7)); } } if (historyList.getComponentCount() == 0) historyList.add(emptyState("Chưa có lịch sử chế biến")); historyList.revalidate(); historyList.repaint(); }
    private void refreshData() { send(new Message(Message.Type.REQUEST_SNAPSHOT, "KITCHEN", 0, "")); feedback.setText("Đang làm mới dữ liệu…"); }
    private void checkTimeouts() { long now = System.currentTimeMillis(); boolean timedOut = false; Iterator<Map.Entry<Long, Long>> it = pendingSince.entrySet().iterator(); while (it.hasNext()) { Map.Entry<Long, Long> e = it.next(); if (now - e.getValue() > 8000) { pending.remove(e.getKey()); it.remove(); timedOut = true; } } if (timedOut) { feedback.setText("Timeout: server chưa xác nhận, vui lòng thử lại"); feedback.setForeground(RED); renderBoard(); } else if (!pending.isEmpty()) { feedback.setText("Đang chờ server xác nhận thao tác…"); feedback.setForeground(AMBER); } }
    private void initNetwork() { net = new NetworkClient("KITCHEN", m -> SwingUtilities.invokeLater(() -> receive(m)), state -> SwingUtilities.invokeLater(() -> { connection.setText(state); connection.setForeground(state.startsWith("Online") ? GREEN : state.startsWith("Offline") ? RED : AMBER); })); net.setUsername(username); if (!username.isBlank()) reconnect(System.getProperty("restaurant.host", "localhost"), System.getProperty("restaurant.port", "1099")); }
    private void reconnect(String host, String port) { try { net.close(); net.setUsername(username); net.connect(host.trim(), Integer.parseInt(port.trim())); connection.setText("Reconnecting…"); } catch (NumberFormatException e) { connection.setText("Offline · cổng không hợp lệ"); } }
    private void send(Message message) { if (net != null) net.send(message); }
    private void playAlert() { Toolkit.getDefaultToolkit().beep(); javax.swing.Timer alert = new javax.swing.Timer(180, null); alert.addActionListener(new java.awt.event.ActionListener() { int count; public void actionPerformed(java.awt.event.ActionEvent e) { Toolkit.getDefaultToolkit().beep(); if (++count >= 2) ((javax.swing.Timer) e.getSource()).stop(); } }); alert.start(); }
    private void logout() { if (JOptionPane.showConfirmDialog(this, "Bạn có chắc muốn đăng xuất?", "Xác nhận", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return; if (refreshTimer != null) refreshTimer.stop(); if (timeoutTimer != null) timeoutTimer.stop(); pending.clear(); pendingSince.clear(); if (net != null) net.close(); dispose(); new LoginApp().setVisible(true); }
    private void showPage(String name) { ((CardLayout) content.getLayout()).show(content, name); }
    private void totalLabel() { long count = orders.values().stream().filter(o -> Set.of("NEW", "COOKING").contains(o.status())).count(); feedback.setText(count + " món đang cần xử lý"); }
    private JButton button(String value, Color bg, Color fg) { JButton b = new JButton(value); b.setFont(new Font("SansSerif", Font.BOLD, 12)); b.setForeground(fg); b.setBackground(bg); b.setFocusPainted(false); b.setOpaque(true); b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER, 1, true), new EmptyBorder(8, 12, 8, 12))); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); Color normal = bg; b.addMouseListener(new java.awt.event.MouseAdapter() { public void mouseEntered(java.awt.event.MouseEvent e) { b.setBackground(normal.brighter()); } public void mouseExited(java.awt.event.MouseEvent e) { b.setBackground(normal); } }); return b; }
    private JPanel emptyState(String value) { JPanel p = new JPanel(new GridBagLayout()); p.setOpaque(false); p.add(text(value, 14, false, MUTED)); return p; }
    private static JLabel text(String value, int size, boolean bold, Color color) { JLabel l = new JLabel(value); l.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size)); l.setForeground(color); return l; }
    private static final class Ticket {
        final int table; final String status; final long created; final List<Protocol.Order> items = new ArrayList<>();
        Ticket(int table, String status, long created) { this.table = table; this.status = status; this.created = created; }
        long created() { return created; }
    }
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> new KitchenClient().setVisible(true)); }
}
