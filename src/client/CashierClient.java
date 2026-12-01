package client;

import model.Menu;
import model.Message;
import model.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Giao diện thu ngân độc lập: bàn/đơn bên trái, hóa đơn bên phải. */
public class CashierClient extends JFrame {
    private static final Color BG = new Color(246, 248, 251);
    private static final Color NAVY = new Color(25, 31, 43);
    private static final Color NAVY_SOFT = new Color(47, 55, 71);
    private static final Color ORANGE = new Color(235, 128, 53);
    private static final Color ORANGE_SOFT = new Color(255, 236, 215);
    private static final Color GREEN = new Color(38, 174, 108);
    private static final Color GREEN_SOFT = new Color(226, 244, 236);
    private static final Color TEXT = new Color(29, 35, 45);
    private static final Color MUTED = new Color(112, 120, 132);
    private static final Color BORDER = new Color(224, 228, 234);
    private static final Color WHITE = Color.WHITE;

    private final Map<Long, Protocol.Order> orders = new LinkedHashMap<>();
    private final Map<Integer, Long> tableTotals = new LinkedHashMap<>();
    private final Map<Integer, List<BillItem>> bills = new LinkedHashMap<>();
    private final JPanel orderList = new JPanel(), billList = new JPanel();
    private final JLabel invoiceTitle = label("Chưa chọn bàn", 20, true, TEXT);
    private final JLabel subtotalLabel = label("0 đ", 13, true, TEXT);
    private final JLabel totalLabel = label("0 đ", 24, true, ORANGE);
    private final JLabel changeLabel = label("0 đ", 16, true, GREEN);
    private final JLabel connection = label("●  Chế độ xem thử", 11, false, MUTED);
    private final JLabel methodHint = label("Thanh toán tiền mặt", 11, false, MUTED);
    private final JTextField paidField = new JTextField(), discountField = new JTextField("0");
    private final JComboBox<String> paymentMethod = new JComboBox<>(new String[]{"Tiền mặt", "Chuyển khoản QR", "Thẻ ngân hàng"});
    private final List<String> history = new ArrayList<>();
    private NetworkClient net;
    private int selectedTable = -1;
    private long subtotal;
    private boolean preview;

    public CashierClient() {
        super("RestaurantSystem · Thu ngân");
        preview = System.getProperty("restaurant.username", "").isBlank();
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1380, 860);
        setMinimumSize(new Dimension(1100, 700));
        setLocationRelativeTo(null);
        buildWindow();
        initNetwork();
    }

    private void buildWindow() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BG);
        root.add(sidebar(), BorderLayout.WEST);
        JPanel main = new JPanel(new BorderLayout(0, 18));
        main.setOpaque(false);
        main.setBorder(new EmptyBorder(22, 26, 24, 28));
        main.add(topBar(), BorderLayout.NORTH);
        JPanel columns = new JPanel(new BorderLayout(18, 0));
        columns.setOpaque(false);
        columns.add(leftColumn(), BorderLayout.CENTER);
        columns.add(invoiceColumn(), BorderLayout.EAST);
        main.add(columns, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);
        render();
    }

    private JPanel sidebar() {
        JPanel p = new JPanel();
        p.setBackground(NAVY);
        p.setPreferredSize(new Dimension(86, 0));
        p.setBorder(new EmptyBorder(22, 12, 20, 12));
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));

        JLabel logo = label("$", 25, true, WHITE);
        logo.setHorizontalAlignment(SwingConstants.CENTER);
        logo.setOpaque(true);
        logo.setBackground(ORANGE);
        logo.setBorder(new EmptyBorder(8, 13, 8, 13));
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(logo);
        p.add(Box.createVerticalStrut(34));

        String[][] nav = {
                {"⌂", "Tổng quan"},
                {"▦", "Bàn đang phục vụ"},
                {"▣", "Đơn chờ thanh toán"},
                {"◷", "Lịch sử giao dịch"},
                {"⚙", "Cài đặt"}
        };
        for (int i = 0; i < nav.length; i++) {
            JButton b = navButton(nav[i][0], nav[i][1], i == 2);
            if (i == 3) b.addActionListener(e -> {
                send(new Message(Message.Type.REQUEST_PAYMENT_HISTORY, "CASHIER", 0, ""));
                showHistory();
            });
            p.add(b);
            p.add(Box.createVerticalStrut(12));
        }
        p.add(Box.createVerticalGlue());

        JButton out = navButton("↪", "Đăng xuất", false);
        out.addActionListener(e -> {
            if (net != null) net.close();
            dispose();
            new LoginApp().setVisible(true);
        });
        p.add(out);
        return p;
    }

    private JButton navButton(String icon, String tip, boolean active) {
        JButton b = new JButton(icon);
        b.setToolTipText(tip);
        b.setFont(new Font("Segoe UI Symbol", Font.PLAIN, 21));
        b.setForeground(active ? ORANGE : new Color(183, 192, 207));
        b.setBackground(active ? NAVY_SOFT : NAVY);
        b.setBorder(new EmptyBorder(13, 15, 13, 15));
        b.setFocusPainted(false);
        b.setOpaque(true);
        b.setAlignmentX(Component.CENTER_ALIGNMENT);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                if (!active) b.setBackground(NAVY_SOFT);
            }
            public void mouseExited(MouseEvent e) {
                if (!active) b.setBackground(NAVY);
            }
        });
        return b;
    }

    private JPanel topBar() {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        JPanel title = new JPanel(new GridLayout(2, 1, 0, 3));
        title.setOpaque(false);
        title.add(label("Thanh toán", 25, true, TEXT));
        title.add(label("Xử lý đơn hàng nhanh và chính xác", 12, false, MUTED));
        p.add(title, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 13, 0));
        right.setOpaque(false);
        right.add(connection);
        right.add(label("♧", 20, true, MUTED));
        right.add(label("◉  Thu ngân", 12, true, TEXT));
        p.add(right, BorderLayout.EAST);
        return p;
    }

    private JPanel leftColumn() {
        JPanel wrap = new JPanel(new BorderLayout(0, 12));
        wrap.setOpaque(false);
        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        heading.add(label("Bàn và đơn chờ thanh toán", 18, true, TEXT), BorderLayout.WEST);
        JButton historyButton = button("Lịch sử giao dịch", WHITE, TEXT);
        historyButton.addActionListener(e -> {
            send(new Message(Message.Type.REQUEST_PAYMENT_HISTORY, "CASHIER", 0, ""));
            showHistory();
        });
        heading.add(historyButton, BorderLayout.EAST);
        wrap.add(heading, BorderLayout.NORTH);

        orderList.setLayout(new BoxLayout(orderList, BoxLayout.Y_AXIS));
        orderList.setOpaque(false);
        JScrollPane scroll = new JScrollPane(orderList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        wrap.add(scroll, BorderLayout.CENTER);
        return wrap;
    }

    private JPanel invoiceColumn() {
        JPanel p = card();
        p.setPreferredSize(new Dimension(410, 0));
        p.setLayout(new BorderLayout(0, 14));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(invoiceTitle, BorderLayout.WEST);
        header.add(label("HÓA ĐƠN", 10, true, MUTED), BorderLayout.SOUTH);
        p.add(header, BorderLayout.NORTH);

        billList.setLayout(new BoxLayout(billList, BoxLayout.Y_AXIS));
        billList.setOpaque(false);
        JScrollPane scroll = new JScrollPane(billList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        p.add(scroll, BorderLayout.CENTER);
        p.add(paymentPanel(), BorderLayout.SOUTH);
        return p;
    }

    private JPanel paymentPanel() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.add(summaryLine("Tạm tính", subtotalLabel));
        p.add(inputBox("GIẢM GIÁ (VNĐ)", discountField));
        p.add(Box.createVerticalStrut(5));
        JPanel divider = new JPanel();
        divider.setBackground(BORDER);
        divider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        p.add(divider);
        p.add(Box.createVerticalStrut(8));

        JPanel totalRow = new JPanel(new BorderLayout());
        totalRow.setOpaque(false);
        totalRow.add(label("TỔNG TIỀN", 12, true, TEXT), BorderLayout.WEST);
        totalRow.add(totalLabel, BorderLayout.EAST);
        p.add(totalRow);
        p.add(Box.createVerticalStrut(9));

        JPanel methodRow = new JPanel(new BorderLayout(8, 0));
        methodRow.setOpaque(false);
        methodRow.add(label("Phương thức", 11, true, MUTED), BorderLayout.WEST);
        paymentMethod.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        paymentMethod.addActionListener(e -> {
            methodHint.setText("Thanh toán " + paymentMethod.getSelectedItem().toString().toLowerCase());
            if (paymentMethod.getSelectedIndex() == 1) showQrDialog();
        });
        methodRow.add(paymentMethod, BorderLayout.CENTER);
        p.add(methodRow);
        p.add(methodHint);
        p.add(Box.createVerticalStrut(7));

        JPanel money = new JPanel(new GridLayout(1, 2, 8, 0));
        money.setOpaque(false);
        money.add(inputBox("TIỀN KHÁCH ĐƯA", paidField));
        money.add(valueBox("TIỀN THỪA", changeLabel));
        p.add(money);
        p.add(Box.createVerticalStrut(9));

        JPanel actions = new JPanel(new GridLayout(1, 2, 8, 0));
        actions.setOpaque(false);
        JButton print = button("▣ In hóa đơn", WHITE, TEXT);
        print.addActionListener(e -> printInvoice());
        JButton pay = button("Xác nhận thanh toán", ORANGE, WHITE);
        pay.addActionListener(e -> pay());
        actions.add(print);
        actions.add(pay);
        p.add(actions);
        return p;
    }

    private JPanel inputBox(String caption, JTextField field) {
        JPanel p = new JPanel(new BorderLayout(0, 3));
        p.setOpaque(false);
        p.add(label(caption, 9, true, MUTED), BorderLayout.NORTH);
        field.setFont(new Font("Segoe UI", Font.BOLD, 13));
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1, true),
                new EmptyBorder(8, 8, 8, 8)));
        field.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { calculateChange(); }
            public void removeUpdate(DocumentEvent e) { calculateChange(); }
            public void changedUpdate(DocumentEvent e) { calculateChange(); }
        });
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    private JPanel valueBox(String caption, JLabel value) {
        JPanel p = new JPanel(new BorderLayout(0, 3));
        p.setOpaque(false);
        p.add(label(caption, 9, true, MUTED), BorderLayout.NORTH);
        p.add(value, BorderLayout.CENTER);
        return p;
    }

    private JPanel summaryLine(String name, JLabel value) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(label(name, 12, false, MUTED), BorderLayout.WEST);
        p.add(value, BorderLayout.EAST);
        return p;
    }

    private JPanel orderCard(int table, long amount, int count) {
        JPanel p = card();
        p.setBorder(new EmptyBorder(13, 15, 13, 15));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 132));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(label("Bàn " + String.format("%02d", table), 16, true, TEXT), BorderLayout.WEST);
        head.add(label("Đơn #" + (900000 + table), 11, false, MUTED), BorderLayout.EAST);
        p.add(head, BorderLayout.NORTH);

        JPanel mid = new JPanel(new BorderLayout());
        mid.setOpaque(false);
        mid.add(label(count + " món · Chờ thanh toán", 11, false, MUTED), BorderLayout.WEST);
        mid.add(label(money(amount), 18, true, ORANGE), BorderLayout.EAST);
        p.add(mid, BorderLayout.CENTER);

        boolean active = selectedTable == table;
        JButton select = button(active ? "Đang xem" : "Xem hóa đơn",
                active ? ORANGE_SOFT : new Color(242, 246, 250),
                active ? ORANGE : TEXT);
        select.addActionListener(e -> {
            selectedTable = table;
            send(new Message(Message.Type.REQUEST_CHECKOUT, "CASHIER", table, ""));
            render();
        });
        p.add(select, BorderLayout.SOUTH);
        return p;
    }

    private void render() {
        orderList.removeAll();
        if (tableTotals.isEmpty() && preview) {
            tableTotals.put(1, 405000L);
            tableTotals.put(2, 280000L);
            tableTotals.put(4, 175000L);
            bills.put(1, List.of(new BillItem("Bò bít tết", 2, 189000), new BillItem("Trà đào cam sả", 1, 49000)));
            bills.put(2, List.of(new BillItem("Burger bò phô mai", 2, 139000)));
            bills.put(4, List.of(new BillItem("Mì Ý sốt bò", 1, 129000), new BillItem("Nước ép cam", 1, 45000)));
        }
        if (tableTotals.isEmpty()) {
            orderList.add(label("Không có bàn chờ thanh toán", 14, false, MUTED));
        } else {
            for (Map.Entry<Integer, Long> entry : tableTotals.entrySet()) {
                orderList.add(orderCard(entry.getKey(), entry.getValue(),
                        bills.getOrDefault(entry.getKey(), List.of()).size()));
                orderList.add(Box.createVerticalStrut(10));
            }
        }
        renderInvoice();
        orderList.revalidate();
        orderList.repaint();
    }

    private void renderInvoice() {
        billList.removeAll();
        subtotal = 0;
        List<BillItem> items = bills.getOrDefault(selectedTable, List.of());
        invoiceTitle.setText(selectedTable < 1 ? "Chưa chọn bàn" : "Bàn " + String.format("%02d", selectedTable));
        for (BillItem item : items) {
            subtotal += (long) item.price() * item.qty();
            billList.add(itemRow(item));
            billList.add(Box.createVerticalStrut(6));
        }
        if (items.isEmpty()) billList.add(label("Chọn một bàn để xem chi tiết hóa đơn", 13, false, MUTED));
        long discount = parseLong(discountField.getText());
        long finalTotal = Math.max(0, subtotal - discount);
        subtotalLabel.setText(money(subtotal));
        totalLabel.setText(money(finalTotal));
        calculateChange();
        billList.revalidate();
        billList.repaint();
    }

    private JPanel itemRow(BillItem item) {
        JPanel p = new RoundedPanel(12, new Color(250, 251, 253));
        p.setBorder(new EmptyBorder(10, 12, 10, 12));
        p.setLayout(new BorderLayout(7, 0));
        JPanel info = new JPanel(new GridLayout(2, 1, 0, 3));
        info.setOpaque(false);
        info.add(label(item.name(), 12, true, TEXT));
        info.add(label(item.qty() + " × " + money(item.price()), 10, false, MUTED));
        p.add(info, BorderLayout.CENTER);
        p.add(label(money((long) item.price() * item.qty()), 12, true, TEXT), BorderLayout.EAST);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        return p;
    }

    private void calculateChange() {
        long paid = parseLong(paidField.getText()), discount = parseLong(discountField.getText());
        long due = Math.max(0, subtotal - discount);
        changeLabel.setText(money(Math.max(0, paid - due)));
        changeLabel.setForeground(paid >= due && due > 0 ? GREEN : ORANGE);
    }

    private void pay() {
        if (selectedTable < 1) { notice("Vui lòng chọn bàn cần thanh toán"); return; }
        long paid = parseLong(paidField.getText()), due = Math.max(0, subtotal - parseLong(discountField.getText()));
        if (due <= 0) { notice("Hóa đơn chưa có món"); return; }
        if (paymentMethod.getSelectedIndex() == 0 && paid < due) { notice("Tiền khách đưa chưa đủ"); return; }
        if (JOptionPane.showConfirmDialog(this, "Xác nhận thanh toán Bàn " + selectedTable + " với tổng " + money(due) + "?", "Xác nhận thanh toán", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        String method = paymentMethod.getSelectedIndex() == 0 ? "CASH" : paymentMethod.getSelectedIndex() == 1 ? "TRANSFER" : "CARD";
        send(new Message(Message.Type.CONFIRM_PAYMENT, "CASHIER", selectedTable, method));
        history.add("Bàn " + selectedTable + " · " + money(due) + " · " + method + " · " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm")));
        tableTotals.remove(selectedTable);
        bills.remove(selectedTable);
        selectedTable = -1;
        paidField.setText("");
        render();
    }

    private void printInvoice() {
        if (selectedTable < 1) { notice("Chọn hóa đơn trước khi in"); return; }
        JOptionPane.showMessageDialog(this, "Đã gửi hóa đơn Bàn " + selectedTable + " đến máy in.", "In hóa đơn", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showQrDialog() {
        JPanel qr = new JPanel(new BorderLayout(0, 10));
        qr.setPreferredSize(new Dimension(230, 260));
        JLabel code = label("▦\nQR", 48, true, NAVY);
        code.setHorizontalAlignment(SwingConstants.CENTER);
        code.setOpaque(true);
        code.setBackground(WHITE);
        code.setBorder(BorderFactory.createLineBorder(NAVY, 8));
        qr.add(code, BorderLayout.CENTER);
        qr.add(label("Quét mã để thanh toán chuyển khoản", 12, false, TEXT), BorderLayout.SOUTH);
        JOptionPane.showMessageDialog(this, qr, "Mã QR thanh toán", JOptionPane.PLAIN_MESSAGE);
    }

    private void showHistory() {
        String text = history.isEmpty() ? "Chưa có giao dịch trong phiên." : String.join("\n", history);
        JTextArea area = new JTextArea(text, 12, 45);
        area.setEditable(false);
        area.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        JOptionPane.showMessageDialog(this, new JScrollPane(area), "Lịch sử giao dịch", JOptionPane.INFORMATION_MESSAGE);
    }

    private void initNetwork() {
        String user = System.getProperty("restaurant.username", "");
        net = new NetworkClient("CASHIER",
                m -> SwingUtilities.invokeLater(() -> receive(m)),
                s -> SwingUtilities.invokeLater(() -> {
                    connection.setText(s);
                    connection.setForeground(s.startsWith("Đã") ? GREEN : ORANGE);
                }));
        net.setUsername(user.isBlank() ? "cashier" : user);
        if (!user.isBlank()) {
            String host = System.getProperty("restaurant.host", "localhost");
            try {
                int p = Integer.parseInt(System.getProperty("restaurant.port", "1099"));
                net.connect(host, p, host, p == 1099 ? 1100 : 1099);
            } catch (NumberFormatException ignored) {}
        }
    }

    private void receive(Message message) {
        if (message.getType() == Message.Type.SNAPSHOT) {
            orders.clear();
            tableTotals.clear();
            bills.clear();
            for (String line : message.getContent().split("\\n")) {
                try {
                    if (line.isBlank()) continue;
                    Protocol.Order o = Protocol.parse(line);
                    if ("PAID".equalsIgnoreCase(o.status())) continue;
                    orders.put(o.id(), o);
                    Menu.Dish d = Menu.get(o.dish());
                    if (d != null) {
                        tableTotals.put(o.table(), tableTotals.getOrDefault(o.table(), 0L) + (long) d.price() * o.qty());
                        bills.computeIfAbsent(o.table(), k -> new ArrayList<>()).add(new BillItem(d.name(), o.qty(), d.price()));
                    }
                } catch (RuntimeException ignored) {}
            }
            render();
        } else if (message.getType() == Message.Type.BILL_INFO) {
            parseBill(message.getTableNo(), message.getContent());
            render();
        } else if (message.getType() == Message.Type.PAYMENT_DONE) {
            tableTotals.remove(message.getTableNo());
            bills.remove(message.getTableNo());
            render();
        } else if (message.getType() == Message.Type.PAYMENT_HISTORY) {
            history.add("Dữ liệu lịch sử đã được đồng bộ từ máy chủ");
            showHistory();
        }
    }

    private void parseBill(int table, String content) {
        List<BillItem> items = new ArrayList<>();
        long total = 0;
        for (String line : content.split("\\n")) {
            if (line.startsWith("TOTAL\t")) { total = parseLong(line.substring(6)); continue; }
            String[] p = line.split("\t");
            if (p.length >= 4) items.add(new BillItem(p[0], (int) parseLong(p[1]), (int) parseLong(p[2])));
        }
        selectedTable = table;
        bills.put(table, items);
        tableTotals.put(table, total);
    }

    private long parseLong(String value) {
        try { return Long.parseLong(value.replace(".", "").replace(",", "").replace("đ", "").trim()); }
        catch (Exception e) { return 0; }
    }

    private void send(Message message) { if (net != null) net.send(message); }
    private void notice(String text) { JOptionPane.showMessageDialog(this, text, "Thông báo", JOptionPane.INFORMATION_MESSAGE); }

    private JPanel card() {
        JPanel p = new RoundedPanel(18, WHITE);
        p.setLayout(new BorderLayout(0, 12));
        p.setBorder(new EmptyBorder(16, 18, 16, 18));
        return p;
    }

    private JButton button(String text, Color bg, Color fg) {
        JButton b = new JButton(text);
        b.setFont(new Font("Segoe UI", Font.BOLD, 11));
        b.setBackground(bg);
        b.setForeground(fg);
        b.setBorder(new EmptyBorder(10, 13, 10, 13));
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private static JLabel label(String text, int size, boolean bold, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("Segoe UI", bold ? Font.BOLD : Font.PLAIN, size));
        l.setForeground(color);
        return l;
    }

    private String money(long value) {
        return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(value) + " đ";
    }

    private record BillItem(String name, int qty, int price) {}

    /** Panel bo góc, nền trắng hoặc màu tùy chỉnh, có đổ bóng nhẹ. */
    private static final class RoundedPanel extends JPanel {
        private final int radius;
        private final Color fill;
        RoundedPanel(int radius, Color fill) {
            this.radius = radius;
            this.fill = fill;
            setOpaque(false);
        }
        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // shadow
            g.setColor(new Color(0, 0, 0, 8));
            g.fillRoundRect(2, 3, getWidth() - 2, getHeight() - 2, radius, radius);
            // fill
            g.setColor(fill);
            g.fillRoundRect(0, 0, getWidth() - 2, getHeight() - 3, radius, radius);
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new CashierClient().setVisible(true));
    }
}