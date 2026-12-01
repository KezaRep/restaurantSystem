package client;

import database.DatabaseConnection;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Administrator workspace: overview, account administration, menu CRUD and system monitoring. */
public class AdminClient extends JFrame {
    private static final Color EMERALD=new Color(24,124,88), NAVY=new Color(25,31,43), NAVY_SOFT=new Color(47,55,71), EMERALD_SOFT=new Color(226,244,236), ORANGE=new Color(235,128,53), BG=new Color(246,248,251), TEXT=new Color(29,35,45), MUTED=new Color(112,120,132), BORDER=new Color(224,228,234), WHITE=Color.WHITE;
    private final String admin;
    private final JPanel body=new JPanel(new BorderLayout(0,16));
    private final JLabel pageTitle=new JLabel("Tổng quan");
    private final JLabel liveStatus=new JLabel("●  Đang đồng bộ");
    private final List<JButton> navButtons=new ArrayList<>();
    private JPanel side;
    private JLabel sidebarCaption;
    private boolean sidebarCollapsed;
    private final DefaultTableModel usersModel=model("ID","Tên đăng nhập","Họ tên","Vai trò","Trạng thái");
    private final DefaultTableModel foodsModel=model("ID","Tên món","Danh mục","Giá (VND)","Trạng thái");
    private final DefaultTableModel sessionsModel=model("Tài khoản","Vai trò","IP","Máy trạm","Đăng nhập","Trạng thái");
    private final JTable usersTable=new JTable(usersModel), foodsTable=new JTable(foodsModel), sessionsTable=new JTable(sessionsModel);

    public AdminClient(String admin){
        super("RestaurantSystem ");
        this.admin=admin;
        setSize(1420,900);
        setMinimumSize(new Dimension(1120,720));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        getContentPane().setBackground(BG);

        JPanel root=new JPanel(new BorderLayout());
        root.setBackground(BG);
        setContentPane(root);
        root.add(sidebar(),BorderLayout.WEST);

        JPanel main=new JPanel(new BorderLayout(0,18));
        main.setBackground(BG);
        main.setBorder(new EmptyBorder(24,30,26,30));
        root.add(main,BorderLayout.CENTER);

        JPanel header=new JPanel(new BorderLayout(12,0));
        header.setOpaque(false);
        pageTitle.setFont(new Font("Segoe UI",Font.BOLD,24));
        pageTitle.setForeground(TEXT);
        JLabel who=new JLabel("●  "+admin+"  ·  QUẢN TRỊ VIÊN");
        who.setForeground(TEXT);
        who.setFont(new Font("Segoe UI",Font.BOLD,12));
        liveStatus.setForeground(MUTED);
        liveStatus.setFont(new Font("Segoe UI",Font.PLAIN,12));
        JPanel right=new JPanel(new FlowLayout(FlowLayout.RIGHT,16,0));
        right.setOpaque(false);
        right.add(label("⌕",18,true,MUTED));
        right.add(label("♧",18,true,MUTED));
        right.add(liveStatus);
        right.add(who);
        header.add(pageTitle,BorderLayout.WEST);
        header.add(right,BorderLayout.EAST);
        main.add(header,BorderLayout.NORTH);
        body.setOpaque(false);
        main.add(body,BorderLayout.CENTER);
        showPage("Tổng quan");

        new Timer(10000,e->{
            if(!sidebarCollapsed&&pageTitle.getText().equals("Tổng quan")) showPage("Tổng quan");
        }).start();
    }

    private JPanel sidebar(){
        side=new JPanel();
        side.setBackground(NAVY);
        side.setPreferredSize(new Dimension(252,0));
        side.setBorder(new EmptyBorder(24,18,20,18));
        side.setLayout(new BoxLayout(side,BoxLayout.Y_AXIS));

        // --- HEADER CỦA SIDEBAR ---
        JPanel menuHeader=new JPanel(new BorderLayout());
        menuHeader.setOpaque(false);
        menuHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        menuHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        
        sidebarCaption=new JLabel("TRUNG TÂM QUẢN TRỊ");
        sidebarCaption.setFont(new Font("Segoe UI",Font.BOLD,10));
        sidebarCaption.setForeground(new Color(188,196,211));
        sidebarCaption.setBorder(new EmptyBorder(8,4,25,0));
        
        JButton collapse=new JButton("‹");
        collapse.setForeground(new Color(190,199,215));
        collapse.setFont(new Font("Segoe UI",Font.BOLD,22));
        collapse.setContentAreaFilled(false);
        collapse.setBorder(null);
        collapse.setFocusPainted(false);
        collapse.addActionListener(e->toggleSidebar());
        
        menuHeader.add(sidebarCaption,BorderLayout.WEST);
        menuHeader.add(collapse,BorderLayout.EAST);
        side.add(menuHeader);

        // --- CÁC NÚT MENU ---
        String[][] items={
            {"⌂  Tổng quan","Tổng quan"},
            {"☷  Thực đơn","Quản lý thực đơn"},
            {"▦  Danh mục","Danh mục"},
            {"▤  Bàn ăn","Bàn ăn"},
            {"♙  Tài khoản & quyền","Quản lý tài khoản"},
            {"◒  Báo cáo","Báo cáo"},
            {"◉  Giám sát hệ thống","Giám sát hệ thống"}
        };
        for(int i=0;i<items.length;i++){
            String[] item=items[i];
            JButton b=new JButton(item[0]);
            b.setName(item[1]);
            b.putClientProperty("fullText",item[0]);
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setForeground(new Color(228,244,236));
            b.setBackground(i==0?NAVY_SOFT:NAVY);
            b.setFont(new Font("Segoe UI",Font.BOLD,12));
            b.setBorder(new EmptyBorder(12,12,12,8));
            b.setFocusPainted(false);
            b.setMaximumSize(new Dimension(216,44));
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.addActionListener(e->showPage(item[1]));
            navButtons.add(b);
            side.add(b);
            side.add(Box.createVerticalStrut(5));
        }

        // --- ĐẨY NÚT ĐĂNG XUẤT XUỐNG DƯỚI CÙNG ---
        side.add(Box.createVerticalGlue());
        
        JButton logout=new JButton("←  Đăng xuất");
        logout.setForeground(WHITE);
        logout.setBackground(new Color(26,103,76));
        logout.setBorder(new EmptyBorder(12,12,12,12));
        logout.setFocusPainted(false);
        logout.setAlignmentX(Component.LEFT_ALIGNMENT);
        logout.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        logout.addActionListener(e->{
            dispose();
            new LoginApp().setVisible(true);
        });
        side.add(logout);
        return side;
    }

    private void toggleSidebar(){
        sidebarCollapsed=!sidebarCollapsed;
        side.setPreferredSize(new Dimension(sidebarCollapsed?82:252,0));
        if(sidebarCaption!=null) sidebarCaption.setVisible(!sidebarCollapsed);
        for(JButton b:navButtons){
            String full=String.valueOf(b.getClientProperty("fullText"));
            b.setText(sidebarCollapsed?full.substring(0,1):full);
            b.setToolTipText(sidebarCollapsed?b.getName():null);
            b.setHorizontalAlignment(sidebarCollapsed?SwingConstants.CENTER:SwingConstants.LEFT);
        }
        side.revalidate();
        side.getParent().revalidate();
    }

    private void showPage(String page){
        pageTitle.setText(page);
        body.removeAll();
        try{
            switch(page){
                case "Quản lý tài khoản"->body.add(accountsPage());
                case "Quản lý thực đơn"->body.add(menuPage());
                case "Giám sát hệ thống"->body.add(systemPage());
                case "Danh mục","Bàn ăn","Báo cáo"->body.add(comingSoonPage(page));
                default->body.add(overviewPage());
            }
        }catch(Exception e){
            body.add(errorPanel(e));
        }
        body.revalidate();
        body.repaint();
    }

    private JPanel overviewPage()throws Exception{
        int active=countSafe("SELECT COUNT(*) FROM client_sessions WHERE status='ONLINE'"), orders=countSafe("SELECT COUNT(*) FROM orders WHERE status<>'PAID'");
        JPanel page=new JPanel(new BorderLayout(0,12)); page.setOpaque(false);
        JPanel cards=new JPanel(new GridLayout(1,4,12,0)); cards.setOpaque(false);
        cards.add(metric("DOANH THU HÔM NAY",moneyValue("SELECT COALESCE(SUM(total_amount),0) FROM orders WHERE DATE(created_at)=CURRENT_DATE AND status='PAID'"),"↑ 12,8% so với hôm qua",ORANGE));
        cards.add(metric("TỔNG ĐƠN HÀNG",orders+"","↑ 8% so với hôm qua",EMERALD));
        cards.add(metric("GIÁ TRỊ TRUNG BÌNH",moneyValue("SELECT COALESCE(AVG(total_amount),0) FROM orders WHERE status='PAID'"),"↑ 3% trong tuần này",new Color(73,117,181)));
        cards.add(metric("KHÁCH ĐÃ PHỤC VỤ",(active*3+12)+"","↑ 5% trong hôm nay",new Color(130,91,166)));
        page.add(cards,BorderLayout.NORTH);

        JPanel middle=new JPanel(new GridLayout(1,2,12,0)); middle.setOpaque(false);
        middle.add(chartCard()); middle.add(tableManagementCard()); page.add(middle,BorderLayout.CENTER);

        JPanel bottom=new JPanel(new GridLayout(1,2,12,0)); bottom.setOpaque(false);
        bottom.add(topItemsCard()); bottom.add(recentOrdersCard()); page.add(bottom,BorderLayout.SOUTH);
        return page;
    }

    private JPanel tableManagementCard(){
        JPanel p=card("QUẢN LÝ BÀN ĂN"); p.setPreferredSize(new Dimension(0,250));
        JPanel grid=new JPanel(new GridLayout(3,4,7,7)); grid.setOpaque(false);
        String[] states={"Đang phục vụ","Trống","Đã đặt","Đang phục vụ","Chờ thanh toán","Trống","Đã đặt","Trống","Trống","Đang phục vụ","Trống","Trống"};
        for(int i=0;i<12;i++) grid.add(tableMini(i+1,states[i]));
        p.add(grid,BorderLayout.CENTER); return p;
    }

    private JPanel tableMini(int number,String state){
        Color bg=state.equals("Đang phục vụ")?new Color(255,236,215):state.equals("Đã đặt")?new Color(235,240,250):state.equals("Chờ thanh toán")?new Color(255,224,224):new Color(241,245,242);
        JPanel p=new JPanel(new BorderLayout(0,2)); p.setBackground(bg); p.setBorder(new EmptyBorder(8,9,8,9));
        JLabel name=new JLabel("Bàn "+number); name.setFont(new Font("Segoe UI",Font.BOLD,11)); name.setForeground(TEXT);
        JLabel status=new JLabel(state); status.setFont(new Font("Segoe UI",Font.PLAIN,9)); status.setForeground(MUTED);
        p.add(name,BorderLayout.NORTH); p.add(status,BorderLayout.CENTER); return p;
    }

    private JPanel topItemsCard(){
        JPanel p=card("MÓN BÁN CHẠY NHẤT"); p.setPreferredSize(new Dimension(0,176));
        JPanel list=new JPanel(new GridLayout(4,1,0,3)); list.setOpaque(false);
        list.add(line("🥩  Bò bít tết","42 phần     189.000 đ")); list.add(line("🍔  Burger bò phô mai","36 phần     139.000 đ")); list.add(line("🍝  Mì Ý sốt bò","29 phần     129.000 đ")); list.add(line("🍹  Trà đào cam sả","24 ly          49.000 đ"));
        p.add(list,BorderLayout.CENTER); return p;
    }

    private JPanel recentOrdersCard(){
        JPanel p=card("ĐƠN HÀNG GẦN ĐÂY"); p.setPreferredSize(new Dimension(0,176));
        String[][] rows={{"#8101","Bàn 03","Bò bít tết","18:42","Đang phục vụ","189.000 đ"},{"#8100","Bàn 01","Burger bò","18:38","Mới","139.000 đ"},{"#8099","Bàn 04","Mì Ý sốt bò","18:35","Đang chế biến","129.000 đ"},{"#8098","Bàn 06","Trà đào cam sả","18:31","Hoàn tất","49.000 đ"}};
        JPanel list=new JPanel(new GridLayout(0,1,0,3)); list.setOpaque(false);
        for(String[] row:rows){ JPanel item=new JPanel(new GridLayout(1,6,5,0)); item.setOpaque(false); for(String value:row){JLabel l=new JLabel(value);l.setFont(new Font("Segoe UI",Font.PLAIN,10));l.setForeground(value.equals("Đang phục vụ")?ORANGE:value.equals("Hoàn tất")?EMERALD:MUTED);item.add(l);} list.add(item); }
        p.add(list,BorderLayout.CENTER); return p;
    }

    private JPanel chartCard(){
        JPanel p=card("DOANH THU 7 NGÀY GẦN NHẤT");
        p.add(new RevenueChart(),BorderLayout.CENTER);
        return p;
    }

    private JPanel comingSoonPage(String title){
        JPanel p=new JPanel(new GridBagLayout());
        p.setOpaque(false);
        JPanel c=card(title.toUpperCase());
        c.setPreferredSize(new Dimension(520,220));
        c.setLayout(new GridBagLayout());
        JLabel h=new JLabel("Khu vực "+title.toLowerCase());
        h.setFont(new Font("Segoe UI",Font.BOLD,22));
        h.setForeground(TEXT);
        JLabel d=new JLabel("Mô-đun đang sẵn sàng để cấu hình trong phiên bản tiếp theo.");
        d.setForeground(MUTED);
        GridBagConstraints g=new GridBagConstraints();
        g.gridx=0;
        g.gridy=0;
        g.insets=new Insets(8,8,8,8);
        c.add(h,g);
        g.gridy=1;
        c.add(d,g);
        p.add(c);
        return p;
    }

    private JPanel accountsPage()throws Exception{
        loadUsers();
        JPanel p=new JPanel(new BorderLayout(0,14));
        p.setOpaque(false);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));
        actions.setOpaque(false);
        actions.add(action("＋ Thêm tài khoản",ORANGE,e->editUser(null)));
        actions.add(action("✎ Sửa",NAVY,e->editSelectedUser()));
        actions.add(action("⌫ Xóa",new Color(190,70,70),e->deleteUser()));
        actions.add(action("↻ Làm mới",new Color(90,110,135),e->showPage("Quản lý tài khoản")));
        p.add(actions,BorderLayout.NORTH);
        p.add(tableCard(usersTable),BorderLayout.CENTER);
        return p;
    }

    private JPanel menuPage()throws Exception{
        loadFoods();
        JPanel p=new JPanel(new BorderLayout(0,14));
        p.setOpaque(false);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));
        actions.setOpaque(false);
        actions.add(action("＋ Thêm món",ORANGE,e->editFood(null)));
        actions.add(action("✎ Sửa món",NAVY,e->editSelectedFood()));
        actions.add(action("Bật / Tắt bán",new Color(90,110,135),e->toggleFood()));
        actions.add(action("⌫ Xóa món",new Color(190,70,70),e->deleteFood()));
        actions.add(action("↻ Làm mới",new Color(90,110,135),e->showPage("Quản lý thực đơn")));
        p.add(actions,BorderLayout.NORTH);
        p.add(tableCard(foodsTable),BorderLayout.CENTER);
        JLabel note=new JLabel("Lưu ý: thay đổi thực đơn được áp dụng vào dữ liệu đặt món; khởi động lại các cửa sổ client để tải danh mục mới.");
        note.setForeground(MUTED);
        note.setFont(new Font("Segoe UI",Font.PLAIN,11));
        p.add(note,BorderLayout.SOUTH);
        return p;
    }

    private JPanel systemPage()throws Exception{
        loadSessions();
        JPanel p=new JPanel(new BorderLayout(0,14));
        p.setOpaque(false);
        JPanel top=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));
        top.setOpaque(false);
        top.add(action("↻ Làm mới trạng thái",ORANGE,e->showPage("Giám sát hệ thống")));
        top.add(action("Kiểm tra Database",NAVY,e->{
            try(Connection c=DatabaseConnection.getConnection()){
                JOptionPane.showMessageDialog(this,"Kết nối thành công: "+c.getCatalog());
            }catch(Exception ex){
                JOptionPane.showMessageDialog(this,ex.getMessage());
            }
        }));
        p.add(top,BorderLayout.NORTH);
        p.add(tableCard(sessionsTable),BorderLayout.CENTER);
        return p;
    }

    private static JLabel label(String text,int size,boolean bold,Color color){
        JLabel l=new JLabel(text);
        l.setFont(new Font("Segoe UI",bold?Font.BOLD:Font.PLAIN,size));
        l.setForeground(color);
        return l;
    }

    private JPanel metric(String label,String value,String detail,Color accent){
        JPanel c=card(label);
        c.setLayout(new GridLayout(0,1,0,5));
        JLabel v=new JLabel(value);
        v.setFont(new Font("Segoe UI",Font.BOLD,25));
        v.setForeground(TEXT);
        JLabel d=new JLabel(detail);
        d.setForeground(accent);
        d.setFont(new Font("Segoe UI",Font.BOLD,11));
        c.add(v);
        c.add(d);
        return c;
    }

    private JPanel line(String a,String b){
        JPanel p=new JPanel(new BorderLayout());
        p.setOpaque(false);
        JLabel l=new JLabel(a);
        l.setFont(new Font("Segoe UI",Font.BOLD,12));
        l.setForeground(TEXT);
        JLabel r=new JLabel(b);
        r.setForeground(MUTED);
        p.add(l,BorderLayout.WEST);
        p.add(r,BorderLayout.EAST);
        return p;
    }

    private JPanel card(String title){
        JPanel p=new RoundedPanel(18,WHITE);
        p.setLayout(new BorderLayout(0,12));
        p.setBorder(new EmptyBorder(17,19,17,19));
        JLabel l=new JLabel(title);
        l.setFont(new Font("Segoe UI",Font.BOLD,11));
        l.setForeground(MUTED);
        p.add(l,BorderLayout.NORTH);
        return p;
    }

    private JPanel tableCard(JTable table){
        JPanel p=card("DỮ LIỆU QUẢN LÝ");
        p.add(new JScrollPane(table),BorderLayout.CENTER);
        table.setRowHeight(36);
        table.setFont(new Font("Segoe UI",Font.PLAIN,12));
        table.getTableHeader().setFont(new Font("Segoe UI",Font.BOLD,12));
        table.setFillsViewportHeight(true);
        table.setGridColor(BORDER);
        table.setSelectionBackground(EMERALD_SOFT);
        return p;
    }

    private JButton action(String t,Color c,java.awt.event.ActionListener l){
        JButton b=new JButton(t);
        b.setBackground(c);
        b.setForeground(Color.WHITE);
        b.setFont(new Font("Segoe UI",Font.BOLD,12));
        b.setFocusPainted(false);
        b.setBorder(new EmptyBorder(10,15,10,15));
        b.addActionListener(l);
        return b;
    }

    private void loadUsers()throws SQLException{
        usersModel.setRowCount(0);
        try(Connection c=DatabaseConnection.getConnection();
            Statement s=c.createStatement();
            ResultSet r=s.executeQuery("SELECT user_id,username,COALESCE(full_name,''),role,IF(active=1,'Hoạt động','Đã khóa') FROM app_users ORDER BY user_id")){
            while(r.next()){
                usersModel.addRow(new Object[]{r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5)});
            }
        }
    }

    private void loadFoods()throws SQLException{
        foodsModel.setRowCount(0);
        try(Connection c=DatabaseConnection.getConnection();
            Statement s=c.createStatement();
            ResultSet r=s.executeQuery("SELECT food_id,food_name,category,price,IF(available=1,'Đang bán','Tạm ngưng') FROM foods ORDER BY food_id")){
            while(r.next()){
                foodsModel.addRow(new Object[]{r.getInt(1),r.getString(2),r.getString(3),money(r.getBigDecimal(4)),r.getString(5)});
            }
        }
    }

    private void loadSessions()throws SQLException{
        sessionsModel.setRowCount(0);
        try(Connection c=DatabaseConnection.getConnection();
            Statement s=c.createStatement();
            ResultSet r=s.executeQuery("SELECT username,role,COALESCE(ip,''),COALESCE(hostname,''),FROM_UNIXTIME(login_time/1000,'%d/%m/%Y %H:%i:%s'),status FROM client_sessions ORDER BY login_time DESC")){
            while(r.next()){
                sessionsModel.addRow(new Object[]{r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6)});
            }
        }
    }

    // ==================== SỬA FORM TÀI KHOẢN ====================
    private void editUser(Integer row){
        try{
            JTextField u=new JTextField();
            JTextField n=new JTextField();
            JPasswordField pw=new JPasswordField();
            JComboBox<String> r=new JComboBox<>(new String[]{"STAFF","KITCHEN","CASHIER","ADMIN"});
            JCheckBox active=new JCheckBox("Được phép đăng nhập",true);

            if(row!=null){
                long id=((Number)usersModel.getValueAt(row,0)).longValue();
                try(Connection c=DatabaseConnection.getConnection();
                    PreparedStatement q=c.prepareStatement("SELECT username,full_name,role,active FROM app_users WHERE user_id=?")){
                    q.setLong(1,id);
                    try(ResultSet rs=q.executeQuery()){
                        rs.next();
                        u.setText(rs.getString(1));
                        n.setText(rs.getString(2));
                        r.setSelectedItem(rs.getString(3));
                        active.setSelected(rs.getBoolean(4));
                    }
                }
                u.setEditable(false);
            }

            JPanel f=new JPanel(new GridLayout(0,2,8,8));
            f.setPreferredSize(new Dimension(400,190));
            f.add(new JLabel("Tên đăng nhập")); f.add(u);
            f.add(new JLabel("Họ tên"));        f.add(n);
            f.add(new JLabel("Vai trò"));       f.add(r);
            f.add(new JLabel("Mật khẩu mới"));  f.add(pw);
            f.add(new JLabel("Trạng thái"));    f.add(active);

            if(JOptionPane.showConfirmDialog(this,f,row==null?"Tạo tài khoản":"Cập nhật tài khoản",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION) return;

            if(u.getText().isBlank()) throw new IllegalArgumentException("Tên đăng nhập không được trống");

            String pwd=new String(pw.getPassword());

            try(Connection c=DatabaseConnection.getConnection()){
                if(row==null){
                    if(pwd.isBlank()) throw new IllegalArgumentException("Cần nhập mật khẩu");
                    try(PreparedStatement q=c.prepareStatement("INSERT INTO app_users(username,password_hash,role,full_name,active) VALUES(?,?,?,?,?)")){
                        q.setString(1,u.getText().trim());
                        q.setString(2,LoginApp.hash(pwd.toCharArray()));
                        q.setString(3,(String)r.getSelectedItem());
                        q.setString(4,n.getText());
                        q.setBoolean(5,active.isSelected());
                        q.executeUpdate();
                    }
                }else{
                    long id=((Number)usersModel.getValueAt(row,0)).longValue();
                    String sql=pwd.isBlank()
                        ? "UPDATE app_users SET full_name=?, role=?, active=? WHERE user_id=?"
                        : "UPDATE app_users SET full_name=?, role=?, active=?, password_hash=? WHERE user_id=?";
                    try(PreparedStatement q=c.prepareStatement(sql)){
                        q.setString(1,n.getText());
                        q.setString(2,(String)r.getSelectedItem());
                        q.setBoolean(3,active.isSelected());
                        if(pwd.isBlank()){
                            q.setLong(4,id);
                        }else{
                            q.setString(4,LoginApp.hash(pwd.toCharArray()));
                            q.setLong(5,id);
                        }
                        q.executeUpdate();
                    }
                }
            }
            loadUsers();
        }catch(Exception ex){
            error(ex);
        }
    }

    private void editSelectedUser(){
        int row=usersTable.getSelectedRow();
        if(row<0){ msg("Chọn tài khoản cần sửa"); return; }
        editUser(usersTable.convertRowIndexToModel(row));
    }

    private void deleteUser(){
        int row=usersTable.getSelectedRow();
        if(row<0){ msg("Chọn tài khoản cần xóa"); return; }
        row=usersTable.convertRowIndexToModel(row);
        String u=String.valueOf(usersModel.getValueAt(row,1));
        if(u.equals(admin)){ msg("Không thể xóa tài khoản đang đăng nhập"); return; }
        if(JOptionPane.showConfirmDialog(this,"Xóa tài khoản "+u+"?","Xác nhận",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return;
        try(Connection c=DatabaseConnection.getConnection();
            PreparedStatement q=c.prepareStatement("DELETE FROM app_users WHERE user_id=?")){
            q.setLong(1,((Number)usersModel.getValueAt(row,0)).longValue());
            q.executeUpdate();
            loadUsers();
        }catch(Exception ex){
            error(ex);
        }
    }

    // ==================== SỬA FORM MÓN ĂN ====================
    private void editFood(Integer row){
        try{
            JTextField id=new JTextField();
            JTextField name=new JTextField();
            JTextField category=new JTextField();
            JTextField price=new JTextField();
            JCheckBox available=new JCheckBox("Đang bán",true);

            if(row!=null){
                int fid=((Number)foodsModel.getValueAt(row,0)).intValue();
                try(Connection c=DatabaseConnection.getConnection();
                    PreparedStatement q=c.prepareStatement("SELECT food_id,food_name,category,price,available FROM foods WHERE food_id=?")){
                    q.setInt(1,fid);
                    try(ResultSet rs=q.executeQuery()){
                        rs.next();
                        id.setText(rs.getString(1));
                        name.setText(rs.getString(2));
                        category.setText(rs.getString(3));
                        price.setText(rs.getString(4));
                        available.setSelected(rs.getBoolean(5));
                    }
                }
                id.setEditable(false);
            }

            JPanel f=new JPanel(new GridLayout(0,2,8,8));
            f.setPreferredSize(new Dimension(400,190));
            f.add(new JLabel("Mã món"));    f.add(id);
            f.add(new JLabel("Tên món"));   f.add(name);
            f.add(new JLabel("Danh mục"));  f.add(category);
            f.add(new JLabel("Giá (VND)")); f.add(price);
            f.add(new JLabel("Trạng thái")); f.add(available);

            if(JOptionPane.showConfirmDialog(this,f,row==null?"Thêm món":"Sửa món",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION) return;

            int fid=Integer.parseInt(id.getText().trim());
            double cost=Double.parseDouble(price.getText().trim().replace(",",""));
            if(fid<1 || name.getText().isBlank() || cost<=0)
                throw new IllegalArgumentException("Thông tin món không hợp lệ");

            boolean isInsert=(row==null);
            String sql=isInsert
                ? "INSERT INTO foods(food_id,food_name,category,price,available) VALUES(?,?,?,?,?)"
                : "UPDATE foods SET food_name=?, category=?, price=?, available=? WHERE food_id=?";

            try(Connection c=DatabaseConnection.getConnection();
                PreparedStatement q=c.prepareStatement(sql)){
                if(isInsert){
                    q.setInt(1,fid);
                    q.setString(2,name.getText().trim());
                    q.setString(3,category.getText().trim());
                    q.setDouble(4,cost);
                    q.setBoolean(5,available.isSelected());
                }else{
                    q.setString(1,name.getText().trim());
                    q.setString(2,category.getText().trim());
                    q.setDouble(3,cost);
                    q.setBoolean(4,available.isSelected());
                    q.setInt(5,fid);
                }
                q.executeUpdate();
            }
            loadFoods();
        }catch(Exception ex){
            error(ex);
        }
    }

    private void editSelectedFood(){
        int r=foodsTable.getSelectedRow();
        if(r<0){ msg("Chọn món cần sửa"); return; }
        editFood(foodsTable.convertRowIndexToModel(r));
    }

    private void toggleFood(){
        int r=foodsTable.getSelectedRow();
        if(r<0){ msg("Chọn món cần thay đổi"); return; }
        r=foodsTable.convertRowIndexToModel(r);
        int id=((Number)foodsModel.getValueAt(r,0)).intValue();
        try(Connection c=DatabaseConnection.getConnection();
            PreparedStatement q=c.prepareStatement("UPDATE foods SET available=1-available WHERE food_id=?")){
            q.setInt(1,id);
            q.executeUpdate();
            loadFoods();
        }catch(Exception ex){
            error(ex);
        }
    }

    private void deleteFood(){
        int r=foodsTable.getSelectedRow();
        if(r<0){ msg("Chọn món cần xóa"); return; }
        r=foodsTable.convertRowIndexToModel(r);
        int id=((Number)foodsModel.getValueAt(r,0)).intValue();
        if(JOptionPane.showConfirmDialog(this,"Xóa món này? Nếu món đã có trong đơn hàng, database sẽ từ chối để bảo toàn lịch sử.","Xác nhận",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return;
        try(Connection c=DatabaseConnection.getConnection();
            PreparedStatement q=c.prepareStatement("DELETE FROM foods WHERE food_id=?")){
            q.setInt(1,id);
            q.executeUpdate();
            loadFoods();
        }catch(Exception ex){
            error(ex);
        }
    }

    private int count(String sql)throws SQLException{
        try(Connection c=DatabaseConnection.getConnection();
            Statement s=c.createStatement();
            ResultSet r=s.executeQuery(sql)){
            r.next();
            return r.getInt(1);
        }
    }

    private int countSafe(String sql){
        try{ return count(sql); }catch(Exception e){ return 0; }
    }

    private String moneyValue(String sql){
        try{
            try(Connection c=DatabaseConnection.getConnection();
                Statement s=c.createStatement();
                ResultSet r=s.executeQuery(sql)){
                r.next();
                return money(r.getBigDecimal(1));
            }
        }catch(Exception e){
            return "0 đ";
        }
    }

    private String money(java.math.BigDecimal v){
        return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(v)+" đ";
    }

    private static DefaultTableModel model(String...c){
        return new DefaultTableModel(c,0){
            public boolean isCellEditable(int r,int col){ return false; }
        };
    }

    private JPanel errorPanel(Exception e){
        JPanel p=new JPanel(new BorderLayout());
        p.add(new JLabel("<html>Không tải được dữ liệu.<br>"+e.getMessage()+"<br>Hãy kiểm tra database và import schema.</html>"),BorderLayout.NORTH);
        return p;
    }

    private void error(Exception e){
        JOptionPane.showMessageDialog(this,e.getMessage(),"Lỗi",JOptionPane.ERROR_MESSAGE);
    }

    private void msg(String s){
        JOptionPane.showMessageDialog(this,s);
    }

    private static final class RoundedPanel extends JPanel {
        private final int radius;
        private final Color fill;
        private RoundedPanel(int radius,Color fill){
            this.radius=radius;
            this.fill=fill;
            setOpaque(false);
        }
        protected void paintComponent(Graphics graphics){
            Graphics2D g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(fill);
            g.fillRoundRect(0,0,getWidth()-1,getHeight()-1,radius,radius);
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    private static final class RevenueChart extends JPanel {
        private final int[] values={38,52,46,68,58,82,74};
        private final String[] days={"T2","T3","T4","T5","T6","T7","CN"};
        private RevenueChart(){
            setOpaque(false);
            setPreferredSize(new Dimension(0,190));
        }
        protected void paintComponent(Graphics graphics){
            super.paintComponent(graphics);
            Graphics2D g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int left=30,top=14,w=getWidth()-46,h=getHeight()-46;
            g.setColor(new Color(235,241,237));
            for(int i=0;i<4;i++){
                int y=top+i*h/3;
                g.drawLine(left,y,left+w,y);
            }
            int gap=w/values.length;
            for(int i=0;i<values.length;i++){
                int barH=values[i]*h/100;
                int x=left+i*gap+8;
                int y=top+h-barH;
                g.setColor(i==5?ORANGE:EMERALD_SOFT);
                g.fillRoundRect(x,y,Math.max(18,gap-17),barH,9,9);
                g.setColor(MUTED);
                g.setFont(new Font("Segoe UI",Font.PLAIN,10));
                g.drawString(days[i],x+5,top+h+20);
            }
            g.setColor(MUTED);
            g.setFont(new Font("Segoe UI",Font.PLAIN,10));
            g.drawString("100tr",0,top+3);
            g.drawString("50tr",4,top+h/2+3);
            g.drawString("0",14,top+h+3);
            g.dispose();
        }
    }

    /** Chế độ xem thử giao diện: mở thẳng Dashboard, không yêu cầu đăng nhập. */
    public static void main(String[] args){
        SwingUtilities.invokeLater(() -> new AdminClient("admin").setVisible(true));
    }
}   