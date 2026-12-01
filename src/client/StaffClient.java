package client;

import model.Menu;
import model.Message;
import model.Protocol;
import ui.FoodArt;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.*;

/** POS cho nhân viên phục vụ. Mọi dữ liệu nghiệp vụ đều lấy qua NetworkClient. */
public class StaffClient extends JFrame {
    private static final Color BG = new Color(246, 250, 248);
    private static final Color GREEN = new Color(20, 142, 78);
    private static final Color DARK = new Color(10, 91, 57);
    private static final Color SOFT = new Color(218, 244, 227);
    private static final Color ORANGE = new Color(241, 139, 61);
    private static final Color TEXT = new Color(30, 48, 40);
    private static final Color MUTED = new Color(119, 137, 128);
    private static final Color BORDER = new Color(222, 235, 226);

    private final Map<Long, Protocol.Order> orders = new LinkedHashMap<>();
    private final Map<Integer, TableInfo> tables = new LinkedHashMap<>();
    private final Map<Integer, LinkedHashMap<String, CartLine>> carts = new LinkedHashMap<>();
    private final JPanel content = new JPanel(new CardLayout());
    private final JPanel menuGrid = new JPanel(new GridLayout(0, 3, 16, 16));
    private final JPanel cartList = new JPanel();
    private final JPanel tableGrid = new JPanel(new GridLayout(0, 6, 10, 10));
    private final JPanel tablesPageGrid = new JPanel(new GridLayout(0, 6, 10, 10));
    private final JPanel menuPageGrid = new JPanel(new GridLayout(0, 3, 16, 16));
    private final JPanel historyList = new JPanel();
    private final JLabel total = label("0 đ", 24, true, TEXT);
    private final JLabel connection = label("Offline", 11, false, ORANGE);
    private final JLabel feedback = label("Chọn bàn và món để bắt đầu phục vụ", 12, false, MUTED);
    private final JLabel orderTableLabel = label("Bàn --", 19, true, TEXT);
    private final JTextField search = new JTextField();
    private final JTextField historySearch = new JTextField();
    private final JTextArea note = new JTextArea(3, 18);
    private final JTextField host = new JTextField("localhost");
    private final JTextField port = new JTextField("1099");
    private final String username;
    private NetworkClient net;
    private int selectedTable = -1;
    private String selectedCategory = "Tất cả";
    private long cartTotal;
    private String pendingRequestId;

    public StaffClient() {
        super("RestaurantSystem · POS phục vụ");
        username = System.getProperty("restaurant.username", "staff");
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setSize(1440, 900);
        setMinimumSize(new Dimension(1180, 760));
        setLocationRelativeTo(null);
        buildWindow();
        initNetwork();
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) { logout(); }
        });
    }

    private void buildWindow() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BG);
        root.add(buildRail(), BorderLayout.WEST);
        content.setOpaque(false);
        content.add(buildSalesPage(), "sales");
        content.add(buildTablesPage(), "tables");
        content.add(buildMenuPage(), "menu");
        content.add(buildHistoryPage(), "history");
        content.add(buildSettingsPage(), "settings");
        root.add(content, BorderLayout.CENTER);
        setContentPane(root);
        JRootPane rp = getRootPane();
        rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("F2"), "send-order");
        rp.getActionMap().put("send-order", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { sendOrder(); } });
        rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "sales-page");
        rp.getActionMap().put("sales-page", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { showPage("sales"); } });
    }

    private JPanel buildRail() {
        JPanel rail = new JPanel();
        rail.setBackground(DARK);
        rail.setPreferredSize(new Dimension(92, 0));
        rail.setBorder(new EmptyBorder(22, 12, 18, 12));
        rail.setLayout(new BoxLayout(rail, BoxLayout.Y_AXIS));
        JLabel logo = label("R", 28, true, Color.WHITE);
        logo.setHorizontalAlignment(SwingConstants.CENTER);
        logo.setOpaque(true); logo.setBackground(ORANGE);
        logo.setBorder(new EmptyBorder(7, 13, 7, 13));
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);
        rail.add(logo); rail.add(Box.createVerticalStrut(28));
        String[][] nav = {{"⌂", "Bán hàng", "sales"}, {"▦", "Bàn ăn", "tables"},
                {"☷", "Thực đơn", "menu"}, {"◷", "Lịch sử", "history"}, {"⚙", "Cài đặt", "settings"}};
        for (String[] item : nav) {
            JButton b = railButton(item[0], item[1], item[2].equals("sales"));
            b.addActionListener(e -> showPage(item[2]));
            rail.add(b); rail.add(Box.createVerticalStrut(10));
        }
        rail.add(Box.createVerticalGlue());
        JButton logout = railButton("↪", "Đăng xuất", false);
        logout.addActionListener(e -> logout());
        rail.add(logout);
        return rail;
    }

    private JButton railButton(String icon, String hint, boolean active) {
        JButton b = new JButton(icon);
        b.setToolTipText(hint); b.setFont(new Font("Segoe UI Symbol", Font.PLAIN, 22));
        b.setForeground(active ? DARK : new Color(194, 232, 208));
        b.setBackground(active ? SOFT : DARK); b.setOpaque(true);
        b.setBorder(new EmptyBorder(13, 14, 13, 14)); b.setFocusPainted(false);
        b.setAlignmentX(Component.CENTER_ALIGNMENT); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private JPanel buildSalesPage() {
        JPanel page = new JPanel(new BorderLayout(18, 0)); page.setOpaque(false);
        JPanel center = new JPanel(new BorderLayout(0, 15)); center.setOpaque(false);
        center.setBorder(new EmptyBorder(22, 22, 18, 0));
        center.add(buildTopBar(), BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(0, 15)); body.setOpaque(false);
        body.add(buildFloorPlan(), BorderLayout.NORTH); body.add(buildMenuArea(), BorderLayout.CENTER);
        center.add(body, BorderLayout.CENTER); page.add(center, BorderLayout.CENTER);
        page.add(buildOrderPanel(), BorderLayout.EAST); return page;
    }

    private JPanel buildTopBar() {
        JPanel top = new JPanel(new BorderLayout(18, 0)); top.setOpaque(false);
        JPanel title = new JPanel(new GridLayout(2, 1, 0, 3)); title.setOpaque(false);
        title.add(label("Bán hàng tại bàn", 25, true, TEXT));
        title.add(label("Chọn món nhanh · gửi yêu cầu trực tiếp xuống bếp", 12, false, MUTED));
        top.add(title, BorderLayout.WEST);
        search.setColumns(22); search.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        search.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER, 1, true), new EmptyBorder(10, 13, 10, 13)));
        search.setToolTipText("Tìm theo tên hoặc mã món");
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { renderMenu(); }
            public void removeUpdate(DocumentEvent e) { renderMenu(); }
            public void changedUpdate(DocumentEvent e) { renderMenu(); }
        });
        top.add(search, BorderLayout.CENTER);
        JPanel status = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0)); status.setOpaque(false);
        status.add(label("●", 14, true, GREEN)); status.add(connection); top.add(status, BorderLayout.SOUTH);
        return top;
    }

    private JPanel buildFloorPlan() {
        JPanel panel = card(); panel.setLayout(new BorderLayout(0, 9));
        JPanel heading = new JPanel(new BorderLayout()); heading.setOpaque(false);
        heading.add(label("SƠ ĐỒ BÀN ĂN", 11, true, MUTED), BorderLayout.WEST);
        heading.add(label("Dữ liệu đồng bộ từ server", 10, false, MUTED), BorderLayout.EAST);
        panel.add(heading, BorderLayout.NORTH);
        tableGrid.setOpaque(false); JScrollPane scroll = new JScrollPane(tableGrid);
        scroll.setBorder(BorderFactory.createEmptyBorder()); scroll.setOpaque(false); scroll.getViewport().setOpaque(false);
        panel.add(scroll, BorderLayout.CENTER); return panel;
    }

    private JPanel buildMenuArea() {
        JPanel area = new JPanel(new BorderLayout(0, 12)); area.setOpaque(false);
        JPanel heading = new JPanel(new BorderLayout(10, 0)); heading.setOpaque(false);
        heading.add(label("Thực đơn", 19, true, TEXT), BorderLayout.WEST);
        JPanel categories = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); categories.setOpaque(false);
        Set<String> cats = new LinkedHashSet<>(); cats.add("Tất cả");
        for (Menu.Dish d : Menu.ITEMS) cats.add(d.category());
        for (String category : cats) {
            JButton filter = smallButton(category, selectedCategory.equals(category) ? GREEN : Color.WHITE,
                    selectedCategory.equals(category) ? Color.WHITE : TEXT);
            filter.addActionListener(e -> { selectedCategory = category; renderMenu(); }); categories.add(filter);
        }
        heading.add(categories, BorderLayout.CENTER); area.add(heading, BorderLayout.NORTH);
        menuGrid.setOpaque(false); JScrollPane scroll = new JScrollPane(menuGrid);
        scroll.setBorder(BorderFactory.createEmptyBorder()); scroll.setOpaque(false); scroll.getViewport().setOpaque(false);
        area.add(scroll, BorderLayout.CENTER); return area;
    }

    private JPanel buildOrderPanel() {
        JPanel panel = card(); panel.setPreferredSize(new Dimension(360, 0));
        panel.setLayout(new BorderLayout(0, 14));
        JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
        JPanel info = new JPanel(new GridLayout(2, 1, 0, 2)); info.setOpaque(false);
        info.add(orderTableLabel); info.add(label("Đơn đang phục vụ", 11, false, MUTED)); head.add(info, BorderLayout.WEST);
        JButton transfer = smallButton("Chuyển bàn", Color.WHITE, DARK); transfer.addActionListener(e -> transferTable()); head.add(transfer, BorderLayout.EAST);
        panel.add(head, BorderLayout.NORTH);
        cartList.setOpaque(false); cartList.setLayout(new BoxLayout(cartList, BoxLayout.Y_AXIS));
        JScrollPane list = new JScrollPane(cartList); list.setBorder(BorderFactory.createEmptyBorder()); list.setOpaque(false); list.getViewport().setOpaque(false);
        panel.add(list, BorderLayout.CENTER);
        JPanel bottom = new JPanel(); bottom.setOpaque(false); bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.add(label("GHI CHÚ CHO ĐƠN", 10, true, MUTED));
        note.setLineWrap(true); note.setWrapStyleWord(true); note.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        note.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER, 1, true), new EmptyBorder(8, 9, 8, 9)));
        bottom.add(Box.createVerticalStrut(5)); bottom.add(note); bottom.add(Box.createVerticalStrut(13));
        JPanel totalRow = new JPanel(new BorderLayout()); totalRow.setOpaque(false); totalRow.add(label("Tạm tính", 12, false, MUTED), BorderLayout.WEST); totalRow.add(total, BorderLayout.EAST); bottom.add(totalRow);
        bottom.add(Box.createVerticalStrut(10)); bottom.add(feedback); bottom.add(Box.createVerticalStrut(9));
        JButton send = bigButton("Gửi yêu cầu xuống bếp", GREEN); send.addActionListener(e -> sendOrder()); bottom.add(send);
        JButton bill = bigButton("Xem hóa đơn / yêu cầu thanh toán", Color.WHITE); bill.setForeground(DARK); bill.setBorder(BorderFactory.createLineBorder(GREEN, 1, true));
        bill.addActionListener(e -> send(new Message(Message.Type.REQUEST_CHECKOUT, "STAFF", selectedTable, "")));
        bottom.add(Box.createVerticalStrut(7)); bottom.add(bill); panel.add(bottom, BorderLayout.SOUTH); return panel;
    }

    private JPanel buildTablesPage() {
        JPanel page = pagePanel("Bàn ăn", "Chọn bàn, xem chi tiết hoặc chuyển bàn");
        JScrollPane scroll = new JScrollPane(tablesPageGrid); scroll.setBorder(BorderFactory.createEmptyBorder()); scroll.setOpaque(false); tablesPageGrid.setOpaque(false);
        page.add(scroll, BorderLayout.CENTER); return page;
    }

    private JPanel buildMenuPage() {
        JPanel page = pagePanel("Thực đơn", "Danh sách món hiện tại từ server");
        JScrollPane scroll = new JScrollPane(menuPageGrid); scroll.setBorder(BorderFactory.createEmptyBorder()); scroll.setOpaque(false); menuPageGrid.setOpaque(false);
        page.add(scroll, BorderLayout.CENTER); return page;
    }

    private JPanel buildHistoryPage() {
        JPanel page = pagePanel("Lịch sử đơn hàng", "Tra cứu lịch sử từ database qua server");
        JPanel bar = new JPanel(new BorderLayout(8, 0)); bar.setOpaque(false); historySearch.setToolTipText("Tìm mã đơn, bàn hoặc trạng thái");
        bar.add(historySearch, BorderLayout.CENTER); JButton find = smallButton("Tìm kiếm", GREEN, Color.WHITE); find.addActionListener(e -> requestHistory()); bar.add(find, BorderLayout.EAST);
        page.add(bar, BorderLayout.NORTH); historyList.setLayout(new BoxLayout(historyList, BoxLayout.Y_AXIS)); historyList.setOpaque(false);
        JScrollPane scroll = new JScrollPane(historyList); scroll.setBorder(BorderFactory.createEmptyBorder()); page.add(scroll, BorderLayout.CENTER); return page;
    }

    private JPanel buildSettingsPage() {
        JPanel page = pagePanel("Cài đặt", "Kết nối và phiên làm việc");
        JPanel form = card(); form.setLayout(new GridLayout(0, 2, 10, 10));
        form.add(new JLabel("Máy chủ RMI")); form.add(host); form.add(new JLabel("Cổng")); form.add(port);
        JButton reconnect = bigButton("Kết nối lại", GREEN); reconnect.addActionListener(e -> reconnect());
        JButton logout = bigButton("Đăng xuất", Color.WHITE); logout.setForeground(DARK); logout.addActionListener(e -> logout());
        page.add(form, BorderLayout.NORTH); JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT)); actions.setOpaque(false); actions.add(reconnect); actions.add(logout); page.add(actions, BorderLayout.CENTER); return page;
    }

    private JPanel pagePanel(String title, String subtitle) {
        JPanel p = new JPanel(new BorderLayout(18, 18)); p.setOpaque(false); p.setBorder(new EmptyBorder(28, 28, 24, 28));
        JPanel h = new JPanel(new GridLayout(2, 1, 0, 4)); h.setOpaque(false); h.add(label(title, 25, true, TEXT)); h.add(label(subtitle, 12, false, MUTED)); p.add(h, BorderLayout.NORTH); return p;
    }

    private void showPage(String name) {
        ((CardLayout) content.getLayout()).show(content, name);
        if ("tables".equals(name)) requestTables();
        if ("history".equals(name)) requestHistory();
        if ("menu".equals(name)) { renderMenu(); }
    }

    private void renderMenu() {
        menuGrid.removeAll(); menuPageGrid.removeAll(); String q = search.getText().trim().toLowerCase(Locale.ROOT);
        for (Menu.Dish dish : Menu.ITEMS) {
            if (!selectedCategory.equals("Tất cả") && !selectedCategory.equals(dish.category())) continue;
            if (!q.isBlank() && !(dish.name().toLowerCase(Locale.ROOT).contains(q) || dish.id().toLowerCase(Locale.ROOT).contains(q))) continue;
            menuGrid.add(dishCard(dish)); menuPageGrid.add(dishCard(dish));
        }
        if (menuGrid.getComponentCount() == 0) { menuGrid.add(emptyState("Không có món phù hợp")); menuPageGrid.add(emptyState("Không có món phù hợp")); }
        menuGrid.revalidate(); menuGrid.repaint();
        menuPageGrid.revalidate(); menuPageGrid.repaint();
    }

    private JPanel dishCard(Menu.Dish dish) {
        JPanel p = card(); p.setLayout(new BorderLayout(0, 8)); p.setPreferredSize(new Dimension(218, 260)); p.add(new FoodArt(dish.icon()), BorderLayout.NORTH);
        JPanel info = new JPanel(new GridLayout(3, 1, 0, 3)); info.setOpaque(false); info.add(label(dish.id() + " · " + dish.category().toUpperCase(), 9, true, ORANGE)); info.add(label(dish.name(), 14, true, TEXT)); info.add(label(dish.description(), 10, false, MUTED)); p.add(info, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout(8, 0)); bottom.setOpaque(false); bottom.add(label(money(dish.price()), 13, true, DARK), BorderLayout.WEST);
        JButton add = smallButton("＋ Thêm", SOFT, DARK); add.addActionListener(e -> addToCart(dish)); bottom.add(add, BorderLayout.EAST); p.add(bottom, BorderLayout.SOUTH); return p;
    }

    private void addToCart(Menu.Dish dish) {
        if (selectedTable < 0) { toast("Hãy chọn bàn trước", true); return; }
        LinkedHashMap<String, CartLine> cart = currentCart(); CartLine line = cart.get(dish.id());
        if (line == null) cart.put(dish.id(), new CartLine(dish.id(), 1, "")); else if (line.quantity < 30) line.quantity++;
        renderCart();
    }

    private void renderCart() {
        cartList.removeAll(); cartTotal = 0; LinkedHashMap<String, CartLine> cart = currentCart(); boolean empty = true;
        for (Protocol.Order order : orders.values()) {
            if (order.table() != selectedTable || "PAID".equals(order.status())) continue;
            Menu.Dish dish = Menu.get(order.dish()); if (dish == null) continue; empty = false; cartTotal += (long) dish.price() * order.qty();
            cartList.add(orderLine(dish.name(), order.qty(), statusText(order.status()), null, order.status()));
        }
        for (CartLine line : cart.values()) {
            Menu.Dish dish = Menu.get(line.code); if (dish == null) continue; empty = false; cartTotal += (long) dish.price() * line.quantity;
            cartList.add(orderLine(dish.name(), line.quantity, "Chưa gửi", () -> editLine(line), "DRAFT"));
        }
        if (empty) cartList.add(emptyState("Giỏ hàng đang trống"));
        total.setText(money(cartTotal)); cartList.revalidate(); cartList.repaint();
    }

    private JPanel orderLine(String name, int quantity, String state, Runnable edit, String status) {
        JPanel row = card(); row.setLayout(new BorderLayout(7, 0)); row.setBorder(new EmptyBorder(10, 10, 10, 10));
        JPanel info = new JPanel(new GridLayout(2, 1, 0, 3)); info.setOpaque(false); info.add(label(name, 12, true, TEXT)); info.add(label(quantity + " món · " + state, 10, false, "DRAFT".equals(status) ? ORANGE : MUTED)); row.add(info, BorderLayout.CENTER);
        if (edit != null) { JButton editButton = smallButton("±", new Color(244, 249, 245), DARK); editButton.setToolTipText("Tăng/giảm, xóa, ghi chú"); editButton.addActionListener(e -> edit.run()); row.add(editButton, BorderLayout.EAST); }
        row.setAlignmentX(Component.LEFT_ALIGNMENT); return row;
    }

    private void editLine(CartLine line) {
        JPanel form = new JPanel(new GridLayout(0, 1, 5, 5)); JSpinner qty = new JSpinner(new SpinnerNumberModel(line.quantity, 1, 30, 1)); JTextField itemNote = new JTextField(line.note);
        form.add(new JLabel("Số lượng")); form.add(qty); form.add(new JLabel("Ghi chú món")); form.add(itemNote);
        Object[] options = {"Lưu", "Xóa", "Hủy"}; int result = JOptionPane.showOptionDialog(this, form, "Chỉnh món", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        if (result == 0) { line.quantity = (Integer) qty.getValue(); line.note = itemNote.getText().trim(); renderCart(); }
        else if (result == 1) { currentCart().remove(line.code); renderCart(); }
    }

    private void sendOrder() {
        LinkedHashMap<String, CartLine> cart = currentCart();
        if (selectedTable < 0 || cart.isEmpty()) { toast("Hãy chọn bàn và ít nhất một món", true); return; }
        if (pendingRequestId != null) { toast("Yêu cầu trước đang chờ server xác nhận", true); return; }
        String requestId = UUID.randomUUID().toString(); StringBuilder payload = new StringBuilder(requestId).append('\n');
        boolean first = true; String orderNote = note.getText().trim();
        for (CartLine line : cart.values()) {
            String itemNote = line.note;
            if (first && !orderNote.isBlank()) itemNote = "[Đơn] " + orderNote + (itemNote.isBlank() ? "" : " | " + itemNote);
            if (itemNote.length() > 200) { toast("Ghi chú không được vượt quá 200 ký tự", true); return; }
            payload.append(line.code).append('\t').append(line.quantity).append('\t').append(Protocol.encode(itemNote)).append('\n');
            first = false;
        }
        pendingRequestId = requestId; send(new Message(Message.Type.CREATE_ORDER_BATCH, "STAFF", selectedTable, payload.toString()));
        feedback.setText("Đang gửi yêu cầu…");
    }

    private void requestTables() { send(new Message(Message.Type.REQUEST_TABLES, "STAFF", 0, "")); }
    private void requestHistory() { send(new Message(Message.Type.REQUEST_HISTORY, "STAFF", 0, historySearch.getText().trim())); }

    private void receive(Message message) {
        switch (message.getType()) {
            case MENU_UPDATE -> { Menu.applyServerSnapshot(message.getContent()); renderMenu(); }
            case SNAPSHOT -> { orders.clear(); for (String line : message.getContent().split("\\n")) try { if (!line.isBlank()) { Protocol.Order o = Protocol.parse(line); orders.put(o.id(), o); } } catch (RuntimeException ignored) {} render(); requestTables(); }
            case TABLES -> parseTables(message.getContent());
            case TABLE_DETAIL -> showTableDetail(message.getTableNo(), message.getContent());
            case HISTORY -> renderHistory(message.getContent());
            case SERVE_NOTIFY -> { feedback.setText("Món bàn " + message.getTableNo() + " đã sẵn sàng"); toast(feedback.getText(), false); Toolkit.getDefaultToolkit().beep(); confirmServed(message.getTableNo(), message.getContent()); }
            case BATCH_ACK -> { if (Objects.equals(pendingRequestId, message.getContent())) { currentCart().clear(); pendingRequestId = null; note.setText(""); feedback.setText("✓ Đã gửi toàn bộ món xuống bếp"); renderCart(); } }
            case ORDER_ACK -> { feedback.setText("✓ " + message.getContent()); render(); }
            case BILL_INFO -> showBill(message.getTableNo(), message.getContent());
            case ERROR -> { pendingRequestId = null; feedback.setText("! " + message.getContent()); toast(message.getContent(), true); }
            default -> { }
        }
    }

    private void parseTables(String data) {
        tables.clear(); for (String line : data.split("\\n")) { String[] p = line.split("\\t", -1); if (p.length >= 3) try { tables.put(Integer.parseInt(p[0]), new TableInfo(Integer.parseInt(p[0]), Protocol.decode(p[1]), p[2])); } catch (RuntimeException ignored) {} }
        if (selectedTable < 0 && !tables.isEmpty()) selectedTable = tables.keySet().iterator().next(); renderTables(); render();
    }

    private void renderTables() {
        tableGrid.removeAll(); tablesPageGrid.removeAll();
        for (TableInfo t : tables.values()) {
            JButton b = tableButton(t); JButton pageButton = tableButton(t);
            tableGrid.add(b); tablesPageGrid.add(pageButton);
        }
        if (tables.isEmpty()) { tableGrid.add(emptyState("Đang tải danh sách bàn…")); tablesPageGrid.add(emptyState("Đang tải danh sách bàn…")); }
        tableGrid.revalidate(); tableGrid.repaint(); tablesPageGrid.revalidate(); tablesPageGrid.repaint();
    }

    private JButton tableButton(TableInfo t) {
        JButton b = smallButton(t.name, tableColor(t.status), TEXT); b.setToolTipText(t.status);
        b.addActionListener(e -> { selectedTable = t.id; send(new Message(Message.Type.REQUEST_TABLE_DETAIL, "STAFF", t.id, "")); render(); });
        return b;
    }

    private void confirmServed(int table, String wire) {
        long itemId;
        try { itemId = Protocol.parse(wire).id(); } catch (RuntimeException e) { toast("Thông báo món không hợp lệ", true); return; }
        if (JOptionPane.showConfirmDialog(this, "Xác nhận đã phục vụ món tại bàn " + table + "?", "Xác nhận phục vụ", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
            send(new Message(Message.Type.SERVE_CONFIRM, "STAFF", table, String.valueOf(itemId)));
    }

    private void showTableDetail(int table, String data) { StringBuilder text = new StringBuilder("Bàn ").append(table).append("\n\n"); for (String line : data.split("\\n")) try { if (!line.isBlank()) { Protocol.Order o = Protocol.parse(line); text.append(o.dish()).append(" x ").append(o.qty()).append(" · ").append(statusText(o.status())).append('\n'); } } catch (RuntimeException ignored) {} JOptionPane.showMessageDialog(this, text.toString(), "Chi tiết bàn", JOptionPane.INFORMATION_MESSAGE); }

    private void renderHistory(String data) { historyList.removeAll(); for (String line : data.split("\\n")) { if (line.isBlank()) continue; String[] p = line.split("\\t", -1); if (p.length >= 7) { JPanel row = card(); row.setAlignmentX(Component.LEFT_ALIGNMENT); row.add(label("Đơn #" + p[0] + " · Bàn " + p[1] + " · " + p[2] + " · " + p[5], 12, true, TEXT)); historyList.add(row); historyList.add(Box.createVerticalStrut(7)); } } if (historyList.getComponentCount() == 0) historyList.add(emptyState("Chưa có lịch sử phù hợp")); historyList.revalidate(); historyList.repaint(); }

    private void transferTable() { if (selectedTable < 0) return; String value = JOptionPane.showInputDialog(this, "Nhập mã bàn đích:"); if (value == null || value.isBlank()) return; try { int target = Integer.parseInt(value.trim()); if (!tables.containsKey(target)) { toast("Bàn đích không tồn tại", true); return; } if (JOptionPane.showConfirmDialog(this, "Chuyển bàn " + selectedTable + " sang " + target + "?", "Xác nhận", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) send(new Message(Message.Type.REQUEST_TRANSFER_TABLE, "STAFF", selectedTable, String.valueOf(target))); } catch (NumberFormatException e) { toast("Mã bàn không hợp lệ", true); } }

    private void showBill(int table, String data) { StringBuilder text = new StringBuilder("HÓA ĐƠN BÀN ").append(table).append("\n----------------------\n"); for (String line : data.split("\\n")) text.append(line).append('\n'); text.append("\nStaff chỉ gửi yêu cầu thanh toán tới Cashier."); JOptionPane.showMessageDialog(this, text.toString(), "Hóa đơn", JOptionPane.INFORMATION_MESSAGE); }

    private void initNetwork() { net = new NetworkClient("STAFF", m -> SwingUtilities.invokeLater(() -> receive(m)), state -> SwingUtilities.invokeLater(() -> { connection.setText(state); connection.setForeground(state.startsWith("Online") ? GREEN : state.startsWith("Offline") ? new Color(205, 65, 65) : ORANGE); })); net.setUsername(username); reconnect(); }
    private void reconnect() { try { net.close(); net.setUsername(username); net.connect(host.getText().trim(), Integer.parseInt(port.getText().trim())); connection.setText("Reconnecting…"); } catch (NumberFormatException e) { connection.setText("Offline · cổng không hợp lệ"); } }
    private void logout() { if (JOptionPane.showConfirmDialog(this, "Bạn có chắc muốn đăng xuất?", "Xác nhận", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return; if (net != null) net.close(); dispose(); new LoginApp().setVisible(true); }
    private void send(Message message) { if (net != null) net.send(message); }
    private LinkedHashMap<String, CartLine> currentCart() { if (selectedTable < 0) return new LinkedHashMap<>(); return carts.computeIfAbsent(selectedTable, k -> new LinkedHashMap<>()); }
    private void render() { orderTableLabel.setText(selectedTable < 0 ? "Bàn --" : "Bàn " + String.format("%02d", selectedTable)); renderTables(); renderMenu(); renderCart(); }
    private Color tableColor(String state) { if (state == null) return new Color(238, 242, 239); return switch (state.toUpperCase(Locale.ROOT)) { case "RESERVED", "ĐÃ ĐẶT" -> new Color(226, 236, 252); case "OCCUPIED", "ĐANG PHỤC VỤ" -> new Color(255, 235, 215); case "WAIT_PAYMENT", "CHỜ THANH TOÁN" -> new Color(255, 222, 222); default -> new Color(226, 241, 230); }; }
    private String statusText(String s) { return switch (s) { case "NEW", "PENDING" -> "Chờ bếp"; case "COOKING" -> "Đang chế biến"; case "READY" -> "Sẵn sàng"; case "SERVED" -> "Đã phục vụ"; default -> s; }; }
    private void toast(String text, boolean error) { feedback.setText(text); feedback.setForeground(error ? new Color(190, 55, 45) : GREEN); }
    private JPanel emptyState(String text) { JPanel p = new JPanel(new GridBagLayout()); p.setOpaque(false); p.add(label(text, 13, false, MUTED)); return p; }
    private JPanel card() { JPanel p = new JPanel(); p.setOpaque(true); p.setBackground(Color.WHITE); p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER, 1, true), new EmptyBorder(14, 15, 14, 15))); return p; }
    private JButton smallButton(String text, Color bg, Color fg) { JButton b = new JButton(text); b.setFont(new Font("Segoe UI", Font.BOLD, 11)); b.setForeground(fg); b.setBackground(bg); b.setFocusPainted(false); b.setBorder(new EmptyBorder(9, 12, 9, 12)); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); Color normal = bg; b.addMouseListener(new java.awt.event.MouseAdapter() { public void mouseEntered(java.awt.event.MouseEvent e) { b.setBackground(normal.brighter()); } public void mouseExited(java.awt.event.MouseEvent e) { b.setBackground(normal); } }); return b; }
    private JButton bigButton(String text, Color bg) { JButton b = smallButton(text, bg, bg.equals(Color.WHITE) ? TEXT : Color.WHITE); b.setFont(new Font("Segoe UI", Font.BOLD, 12)); b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44)); b.setAlignmentX(Component.LEFT_ALIGNMENT); return b; }
    private static JLabel label(String text, int size, boolean bold, Color color) { JLabel l = new JLabel(text); l.setFont(new Font("Segoe UI", bold ? Font.BOLD : Font.PLAIN, size)); l.setForeground(color); return l; }
    private String money(long value) { return String.format("%,d đ", value).replace(',', '.'); }
    private record TableInfo(int id, String name, String status) { }
    private static final class CartLine { final String code; int quantity; String note; CartLine(String code, int quantity, String note) { this.code = code; this.quantity = quantity; this.note = note; } }
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> new StaffClient().setVisible(true)); }
}
