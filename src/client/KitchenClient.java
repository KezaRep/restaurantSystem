package client;

import model.Menu;
import model.Message;
import model.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Màn hình KDS riêng cho bếp, tối ưu để quan sát từ xa. */
public class KitchenClient extends JFrame {
    private static final Color BG = new Color(244, 247, 251), PANEL = Color.WHITE, CARD = new Color(249, 251, 255), CARD_HOT = new Color(255, 241, 240);
    private static final Color TEXT = new Color(23, 32, 51), MUTED = new Color(82, 99, 122), BORDER = new Color(203, 213, 225);
    private static final Color AMBER = new Color(180, 83, 9), BLUE = new Color(29, 78, 216), GREEN = new Color(21, 128, 61), RED = new Color(185, 28, 28);

    private final Map<Long, Protocol.Order> orders = new LinkedHashMap<>();
    private final JPanel waitingColumn = columnBody(), cookingColumn = columnBody(), readyColumn = columnBody();
    private final JLabel waitingCount = badge("0", RED), cookingCount = badge("0", AMBER), readyCount = badge("0", GREEN);
    private final JLabel connection = text("Chế độ xem thử · chưa kết nối", 12, false, MUTED), clock = text("--:--", 18, true, TEXT), totalLabel = text("0 đơn", 13, true, TEXT);
    private final String username;
    private NetworkClient net;
    private Timer refreshTimer;

    public KitchenClient() {
        super("RestaurantSystem · Màn hình bếp");
        username = System.getProperty("restaurant.username", "");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1500, 920); setMinimumSize(new Dimension(1120, 700)); setLocationRelativeTo(null);
        buildWindow();
        if (username.isBlank()) seedPreview();
        initNetwork();
        refreshTimer = new Timer(1000, e -> { clock.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))); renderBoard(); });
        refreshTimer.start();
    }

    private void buildWindow() {
        JPanel root = new JPanel(new BorderLayout()); root.setBackground(BG); root.add(buildHeader(), BorderLayout.NORTH);
        JPanel board = new JPanel(new GridLayout(1, 3, 14, 0)); board.setBackground(BG); board.setBorder(new EmptyBorder(16, 18, 18, 18));
        board.add(column("CHỜ CHẾ BIẾN", "Đơn mới gửi xuống bếp", waitingCount, RED, waitingColumn));
        board.add(column("ĐANG CHẾ BIẾN", "Món đang được thực hiện", cookingCount, AMBER, cookingColumn));
        board.add(column("HOÀN THÀNH", "Sẵn sàng phục vụ", readyCount, GREEN, readyColumn));
        root.add(board, BorderLayout.CENTER); setContentPane(root);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(22, 0)); header.setBackground(PANEL); header.setBorder(new EmptyBorder(18, 22, 18, 22));
        JPanel identity = new JPanel(new BorderLayout(14, 0)); identity.setOpaque(false);
        JLabel mark = text("K", 25, true, TEXT); mark.setHorizontalAlignment(SwingConstants.CENTER); mark.setOpaque(true); mark.setBackground(new Color(254, 243, 199)); mark.setBorder(new EmptyBorder(10, 15, 10, 15)); identity.add(mark, BorderLayout.WEST);
        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 2)); titles.setOpaque(false); titles.add(text("MÀN HÌNH BẾP", 22, true, TEXT)); titles.add(text("Theo dõi và xử lý đơn hàng theo thời gian thực", 12, false, MUTED)); identity.add(titles, BorderLayout.CENTER); header.add(identity, BorderLayout.WEST);
        JPanel status = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 0)); status.setOpaque(false); status.add(text("ĐANG XỬ LÝ", 11, true, MUTED)); status.add(totalLabel); status.add(connection); status.add(clock);
        JButton refresh = headerButton("↻ Làm mới", PANEL); refresh.addActionListener(e -> { send(new Message(Message.Type.REQUEST_SNAPSHOT, "KITCHEN", 0, "")); renderBoard(); }); status.add(refresh); header.add(status, BorderLayout.EAST); return header;
    }

    private JPanel column(String title, String subtitle, JLabel count, Color accent, JPanel body) {
        JPanel panel = new JPanel(new BorderLayout(0, 12)); panel.setBackground(PANEL); panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER, 1, true), new EmptyBorder(14, 14, 14, 14)));
        JPanel heading = new JPanel(new BorderLayout(10, 3)); heading.setOpaque(false); JPanel labels = new JPanel(new GridLayout(2, 1, 0, 3)); labels.setOpaque(false); labels.add(text("●  " + title, 17, true, accent)); labels.add(text(subtitle, 11, false, MUTED)); heading.add(labels, BorderLayout.WEST); heading.add(count, BorderLayout.EAST); panel.add(heading, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(body); scroll.setBorder(BorderFactory.createEmptyBorder()); scroll.setOpaque(false); scroll.getViewport().setOpaque(false); scroll.getVerticalScrollBar().setUnitIncrement(18); panel.add(scroll, BorderLayout.CENTER); return panel;
    }

    private JPanel columnBody() { JPanel p = new JPanel(); p.setOpaque(false); p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); return p; }

    private void renderBoard() {
        List<Ticket> waiting = tickets("NEW"), cooking = tickets("COOKING"), ready = tickets("READY");
        fill(waitingColumn, waiting, "Chưa có đơn chờ chế biến"); fill(cookingColumn, cooking, "Chưa có đơn đang chế biến"); fill(readyColumn, ready, "Chưa có món hoàn thành");
        waitingCount.setText(String.valueOf(waiting.size())); cookingCount.setText(String.valueOf(cooking.size())); readyCount.setText(String.valueOf(ready.size())); totalLabel.setText((waiting.size() + cooking.size()) + " đơn"); revalidate(); repaint();
    }

    private List<Ticket> tickets(String status) {
        Map<String, Ticket> grouped = new LinkedHashMap<>();
        for (Protocol.Order order : orders.values()) if (status.equalsIgnoreCase(order.status())) grouped.computeIfAbsent(order.table() + "|" + order.status(), k -> new Ticket(order.table(), order.status(), order.created())).items.add(order);
        List<Ticket> result = new ArrayList<>(grouped.values()); result.sort(Comparator.comparingLong(Ticket::created)); return result;
    }

    private void fill(JPanel body, List<Ticket> tickets, String emptyText) {
        body.removeAll();
        if (tickets.isEmpty()) { JLabel empty = text(emptyText, 15, false, MUTED); empty.setBorder(new EmptyBorder(28, 12, 28, 12)); body.add(empty); }
        else for (Ticket ticket : tickets) { body.add(ticketCard(ticket)); body.add(Box.createVerticalStrut(12)); }
        body.revalidate(); body.repaint();
    }

    private JPanel ticketCard(Ticket ticket) {
        long elapsed = Math.max(0, Duration.ofMillis(System.currentTimeMillis() - ticket.created()).toMinutes()); boolean late = elapsed >= 15;
        JPanel card = new JPanel(new BorderLayout(0, 12)); card.setOpaque(true); card.setBackground(late ? CARD_HOT : CARD); card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(late ? RED : BORDER, late ? 2 : 1, true), new EmptyBorder(15, 15, 15, 15))); card.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false); head.add(text("BÀN " + String.format("%02d", ticket.table()), 23, true, TEXT), BorderLayout.WEST); head.add(text((late ? "⚠ " : "") + elapsed + " phút", 15, true, late ? RED : AMBER), BorderLayout.EAST); card.add(head, BorderLayout.NORTH);
        JPanel items = new JPanel(); items.setOpaque(false); items.setLayout(new BoxLayout(items, BoxLayout.Y_AXIS));
        for (Protocol.Order order : ticket.items) {
            Menu.Dish dish = Menu.get(order.dish()); String name = dish == null ? order.dish() : dish.name();
            JPanel row = new JPanel(new BorderLayout(14, 0)); row.setOpaque(false); row.setBorder(new EmptyBorder(5, 0, 5, 0)); row.add(text(order.qty() + "×", 18, true, AMBER), BorderLayout.WEST);
            JPanel detail = new JPanel(new GridLayout(order.note().isBlank() ? 1 : 2, 1, 0, 2)); detail.setOpaque(false); detail.add(text(name, 16, true, TEXT)); if (!order.note().isBlank()) detail.add(text("Ghi chú: " + order.note(), 12, false, AMBER)); row.add(detail, BorderLayout.CENTER); items.add(row);
        }
        card.add(items, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout(8, 0)); footer.setOpaque(false); footer.add(text("Mã đơn #" + ticket.items.get(ticket.items.size() - 1).id(), 11, false, MUTED), BorderLayout.WEST);
        JButton action = headerButton(actionText(ticket.status()), actionColor(ticket.status())); action.setForeground(Color.WHITE); action.addActionListener(e -> advance(ticket)); footer.add(action, BorderLayout.EAST); card.add(footer, BorderLayout.SOUTH); return card;
    }

    private String actionText(String status) { return "NEW".equals(status) ? "▶  Bắt đầu chế biến" : "COOKING".equals(status) ? "✓  Báo hoàn thành" : "Đã báo phục vụ"; }
    private Color actionColor(String status) { return "NEW".equals(status) ? AMBER : "COOKING".equals(status) ? GREEN : BLUE; }

    private void advance(Ticket ticket) {
        if ("READY".equals(ticket.status())) return; String next = "NEW".equals(ticket.status()) ? "COOKING" : "READY";
        for (Protocol.Order order : ticket.items) { send(new Message(Message.Type.UPDATE_COOK_STATUS, "KITCHEN", ticket.table, order.id() + "\t" + next)); orders.put(order.id(), new Protocol.Order(order.id(), order.table(), order.dish(), order.qty(), next, order.created(), order.note(), order.sender())); }
        renderBoard();
    }

    private void initNetwork() {
        net = new NetworkClient("KITCHEN", message -> SwingUtilities.invokeLater(() -> receive(message)), state -> SwingUtilities.invokeLater(() -> { connection.setText(state); connection.setForeground(state.startsWith("Đã") ? GREEN : RED); }));
        net.setUsername(username.isBlank() ? "kitchen-preview" : username);
        if (!username.isBlank()) try { net.connect(System.getProperty("restaurant.host", "localhost"), Integer.parseInt(System.getProperty("restaurant.port", "1099"))); } catch (NumberFormatException e) { connection.setText("Cổng kết nối không hợp lệ"); }
    }

    private void receive(Message message) {
        if (message.getType() == Message.Type.NEW_ORDER_NOTIFY) { playAlert(); parseOrder(message.getContent()); renderBoard(); }
        else if (message.getType() == Message.Type.SNAPSHOT) { orders.clear(); for (String line : message.getContent().split("\\n")) parseOrder(line); renderBoard(); }
        else if (message.getType() == Message.Type.UPDATE_COOK_STATUS) renderBoard();
    }

    private void parseOrder(String line) { if (line == null || line.isBlank()) return; try { Protocol.Order order = Protocol.parse(line); if (!"PAID".equalsIgnoreCase(order.status())) orders.put(order.id(), order); } catch (RuntimeException ignored) { } }

    private void playAlert() {
        Toolkit.getDefaultToolkit().beep(); Timer alert = new Timer(180, null); alert.addActionListener(new java.awt.event.ActionListener() { int count = 0; public void actionPerformed(java.awt.event.ActionEvent e) { Toolkit.getDefaultToolkit().beep(); if (++count >= 2) ((Timer) e.getSource()).stop(); } }); alert.start();
    }

    private void seedPreview() {
        long now = System.currentTimeMillis(); addPreview(1, "M01", 2, "Ít chín", now - 4 * 60_000); addPreview(1, "B01", 1, "", now - 4 * 60_000); addPreview(6, "M02", 1, "Không hành", now - 18 * 60_000); addPreview(8, "M04", 1, "", now - 7 * 60_000); addPreview(8, "B04", 2, "", now - 7 * 60_000); addPreview(3, "D01", 2, "", now - 24 * 60_000);
    }

    private void addPreview(int table, String dish, int qty, String note, long created) { long id = 80000L + orders.size() + 1; String status = table == 1 ? "NEW" : table == 6 ? "COOKING" : "READY"; orders.put(id, new Protocol.Order(id, table, dish, qty, status, created, note, "Bàn phục vụ")); }

    private void send(Message message) { if (net != null) net.send(message); }
    private JButton headerButton(String value, Color background) { JButton b = new JButton(value); b.setFont(new Font("SansSerif", Font.BOLD, 13)); b.setForeground(TEXT); b.setBackground(background); b.setFocusPainted(false); b.setOpaque(true); b.setMargin(new Insets(9, 14, 9, 14)); b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER, 1, true), new EmptyBorder(2, 2, 2, 2))); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    private JLabel badge(String value, Color color) { JLabel l = text(value, 15, true, Color.WHITE); l.setHorizontalAlignment(SwingConstants.CENTER); l.setOpaque(true); l.setBackground(color.darker()); l.setBorder(new EmptyBorder(7, 11, 7, 11)); return l; }
    private static JLabel text(String value, int size, boolean bold, Color color) { JLabel l = new JLabel(value); l.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size)); l.setForeground(color); return l; }
    private record Ticket(int table, String status, long created, List<Protocol.Order> items) { Ticket(int table, String status, long created) { this(table, status, created, new ArrayList<>()); } }
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> new KitchenClient().setVisible(true)); }
}
