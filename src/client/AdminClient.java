package client;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import model.Message;
import model.Protocol;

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
    private final DefaultTableModel categoriesModel=model("ID","Tên danh mục","Trạng thái");
    private final DefaultTableModel tablesModel=model("ID","Tên bàn","Trạng thái");
    private final DefaultTableModel auditModel=model("ID","Node","Thao tác","Dữ liệu","Thời gian");
    private final DefaultTableModel settingsModel=model("Khóa","Giá trị");
    private final JTable usersTable=new JTable(usersModel), foodsTable=new JTable(foodsModel), sessionsTable=new JTable(sessionsModel);
    private final JTable categoriesTable=new JTable(categoriesModel), tablesTable=new JTable(tablesModel), auditTable=new JTable(auditModel), settingsTable=new JTable(settingsModel);
    private final Map<String,String> dashboardData=new LinkedHashMap<>();
    private final List<String[]> topItems=new ArrayList<>(), recentOrders=new ArrayList<>(), revenuePoints=new ArrayList<>();
    private final List<String[]> dashboardTables=new ArrayList<>();
    private boolean dashboardLoaded;
    private NetworkClient net;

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
        initNetwork();
        Timer firstLoad=new Timer(1500,e->adminRequest("DASHBOARD"));firstLoad.setRepeats(false);firstLoad.start();

        new Timer(10000,e->{
            if(!sidebarCollapsed&&pageTitle.getText().equals("Tổng quan")) showPage("Tổng quan");
        }).start();
    }

    private void initNetwork(){
        net=new NetworkClient("ADMIN",message->SwingUtilities.invokeLater(()->receive(message)),state->SwingUtilities.invokeLater(()->{
            liveStatus.setText(state.startsWith("Đã")?"●  Online":"●  Reconnecting");
            liveStatus.setForeground(state.startsWith("Đã")?EMERALD:ORANGE);
            if(state.startsWith("Đã"))adminRequest("DASHBOARD");
        }));
        net.setUsername(admin);
        try{net.connect(System.getProperty("restaurant.host","localhost"),Integer.parseInt(System.getProperty("restaurant.port","1099")));}
        catch(NumberFormatException e){liveStatus.setText("●  Offline");liveStatus.setForeground(new Color(190,70,70));}
    }

    private void adminRequest(String command,String... args){
        StringBuilder b=new StringBuilder(command);
        for(String arg:args)b.append('\t').append(arg==null?"":arg);
        if(net!=null)net.send(new Message(Message.Type.ADMIN_REQUEST,"ADMIN",0,b.toString()));
    }

    private void receive(Message message){
        if(message.getType()==Message.Type.ADMIN_RESPONSE){applyAdminResponse(message.getContent());return;}
        if(message.getType()==Message.Type.ERROR)error(new IllegalArgumentException(message.getContent()));
    }

    private void applyAdminResponse(String content){
        String[] lines=content.split("\\n",-1);if(lines.length==0)return;
        switch(lines[0]){
            case "USERS"-> {usersModel.setRowCount(0);for(int i=1;i<lines.length;i++){String[] p=lines[i].split("\\t",-1);if(p.length>=6&&p[0].equals("USER"))usersModel.addRow(new Object[]{p[1],decode(p[2]),decode(p[3]),p[4],Boolean.parseBoolean(p[5])?"Hoạt động":"Đã khóa"});}}
            case "FOODS"-> {foodsModel.setRowCount(0);for(int i=1;i<lines.length;i++){String[] p=lines[i].split("\\t",-1);if(p.length>=6&&p[0].equals("FOOD"))foodsModel.addRow(new Object[]{p[1],decode(p[2]),decode(p[3]),money(new java.math.BigDecimal(p[4])),Boolean.parseBoolean(p[5])?"Đang bán":"Tạm ngưng"});}}
            case "SESSIONS"-> {sessionsModel.setRowCount(0);for(int i=1;i<lines.length;i++){String[] p=lines[i].split("\\t",-1);if(p.length>=7&&p[0].equals("SESSION"))sessionsModel.addRow(new Object[]{decode(p[1]),p[2],decode(p[3]),decode(p[4]),new java.util.Date(Long.parseLong(p[5])),p[6]});}}
            case "CATEGORIES"-> {categoriesModel.setRowCount(0);for(int i=1;i<lines.length;i++){String[] p=lines[i].split("\\t",-1);if(p.length>=4&&p[0].equals("CATEGORY"))categoriesModel.addRow(new Object[]{p[1],decode(p[2]),Boolean.parseBoolean(p[3])?"Hoạt động":"Tắt"});}}
            case "TABLES"-> {tablesModel.setRowCount(0);for(int i=1;i<lines.length;i++){String[] p=lines[i].split("\\t",-1);if(p.length>=4&&p[0].equals("TABLE"))tablesModel.addRow(new Object[]{p[1],decode(p[2]),p[3]});}}
            case "AUDIT"-> {auditModel.setRowCount(0);for(int i=1;i<lines.length;i++){String[] p=lines[i].split("\\t",-1);if(p.length>=6&&p[0].equals("EVENT"))auditModel.addRow(new Object[]{p[1],decode(p[2]),p[3],decode(p[4]),decode(p[5])});}}
            case "SETTINGS"-> {settingsModel.setRowCount(0);for(int i=1;i<lines.length;i++){String[] p=lines[i].split("\\t",-1);if(p.length>=3&&p[0].equals("SETTING"))settingsModel.addRow(new Object[]{decode(p[1]),decode(p[2])});}}
            case "DB_OK"-> JOptionPane.showMessageDialog(this,"Server kết nối Database thành công.","Database",JOptionPane.INFORMATION_MESSAGE);
            case "DASHBOARD"-> {topItems.clear();recentOrders.clear();revenuePoints.clear();dashboardTables.clear();for(int i=1;i<lines.length;i++){String[] p=lines[i].split("\\t",-1);if(p.length>=3&&p[0].equals("METRIC"))dashboardData.put(p[1],p[2]);else if(p.length>=4&&p[0].equals("TOP"))topItems.add(new String[]{decode(p[1]),p[2],p[3]});else if(p.length>=3&&p[0].equals("REVENUE"))revenuePoints.add(new String[]{p[1],p[2]});else if(p.length>=4&&p[0].equals("TABLE"))dashboardTables.add(new String[]{p[1],decode(p[2]),p[3]});else if(p.length>=6&&p[0].equals("RECENT"))recentOrders.add(new String[]{p[1],decode(p[2]),decode(p[3]),p[4],p[5]});}dashboardLoaded=true;if(pageTitle.getText().equals("Tổng quan"))showPage("Tổng quan");}
        }
    }

    private static String decode(String value){return Protocol.decode(value);}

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
            {"◉  Giám sát hệ thống","Giám sát hệ thống"},
            {"⚙  Cài đặt","Cài đặt"},
            {"☰  Nhật ký hoạt động","Nhật ký hoạt động"}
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
                case "Danh mục"->body.add(categoriesPage());
                case "Bàn ăn"->body.add(tablesPage());
                case "Báo cáo"->body.add(reportsPage());
                case "Cài đặt"->body.add(settingsPage());
                case "Nhật ký hoạt động"->body.add(auditPage());
                default->body.add(overviewPage());
            }
        }catch(Exception e){
            body.add(errorPanel(e));
        }
        body.revalidate();
        body.repaint();
    }

    private JPanel overviewPage()throws Exception{
        if(!dashboardLoaded)adminRequest("DASHBOARD");
        String revenue=dashboardData.getOrDefault("REVENUE_TODAY","0"), orders=dashboardData.getOrDefault("ORDERS_TODAY","0"), avg=dashboardData.getOrDefault("AVG_ORDER","0"), served=dashboardData.getOrDefault("SERVED_TODAY","0");
        JPanel page=new JPanel(new BorderLayout(0,12)); page.setOpaque(false);
        JPanel cards=new JPanel(new GridLayout(1,4,12,0)); cards.setOpaque(false);
        cards.add(metric("DOANH THU HÔM NAY",money(new java.math.BigDecimal(revenue)),growth("REVENUE_TODAY","REVENUE_YESTERDAY"),ORANGE));
        cards.add(metric("TỔNG ĐƠN HÀNG",orders,growth("ORDERS_TODAY","ORDERS_YESTERDAY"),EMERALD));
        cards.add(metric("GIÁ TRỊ TRUNG BÌNH",money(new java.math.BigDecimal(avg)),"Theo dữ liệu đơn đã thanh toán",new Color(73,117,181)));
        cards.add(metric("KHÁCH ĐÃ PHỤC VỤ",served,"Theo dữ liệu hôm nay",new Color(130,91,166)));
        page.add(cards,BorderLayout.NORTH);

        JPanel middle=new JPanel(new GridLayout(1,2,12,0)); middle.setOpaque(false);
        middle.add(chartCard()); middle.add(tableManagementCard()); page.add(middle,BorderLayout.CENTER);

        JPanel bottom=new JPanel(new GridLayout(1,2,12,0)); bottom.setOpaque(false);
        bottom.add(topItemsCard()); bottom.add(recentOrdersCard()); page.add(bottom,BorderLayout.SOUTH);
        return page;
    }

    private String growth(String currentKey,String previousKey){try{double c=Double.parseDouble(dashboardData.getOrDefault(currentKey,"0")),p=Double.parseDouble(dashboardData.getOrDefault(previousKey,"0"));if(p==0)return "Chưa đủ dữ liệu so sánh";return String.format(Locale.US,"%+.1f%% so với kỳ trước",(c-p)*100/p);}catch(Exception e){return "Chưa có dữ liệu";}}

    private JPanel tableManagementCard(){
        JPanel p=card("QUẢN LÝ BÀN ĂN"); p.setPreferredSize(new Dimension(0,250));
        JPanel grid=new JPanel(new GridLayout(3,4,7,7)); grid.setOpaque(false);
        if(dashboardTables.isEmpty())grid.add(new JLabel("Chưa có dữ liệu bàn từ Server"));else for(String[] table:dashboardTables)grid.add(tableMini(Integer.parseInt(table[0]),table[2]));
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
        if(topItems.isEmpty())list.add(new JLabel("Chưa có dữ liệu giao dịch"));else for(String[] item:topItems)list.add(line(item[0],item[1]+" phần     "+money(new java.math.BigDecimal(item[2]))));
        p.add(list,BorderLayout.CENTER); return p;
    }

    private JPanel recentOrdersCard(){
        JPanel p=card("ĐƠN HÀNG GẦN ĐÂY"); p.setPreferredSize(new Dimension(0,176));
        JPanel list=new JPanel(new GridLayout(0,1,0,3)); list.setOpaque(false);
        if(recentOrders.isEmpty())list.add(new JLabel("Chưa có dữ liệu đơn hàng"));else for(String[] row:recentOrders){ JPanel item=new JPanel(new GridLayout(1,5,5,0)); item.setOpaque(false); for(String value:row){JLabel l=new JLabel(value);l.setFont(new Font("Segoe UI",Font.PLAIN,10));l.setForeground(value.equals("Đang phục vụ")?ORANGE:value.equals("Hoàn tất")?EMERALD:MUTED);item.add(l);} list.add(item); }
        p.add(list,BorderLayout.CENTER); return p;
    }

    private JPanel chartCard(){
        JPanel p=card("DOANH THU 7 NGÀY GẦN NHẤT");
        p.add(new RevenueChart(revenuePoints),BorderLayout.CENTER);
        return p;
    }

    private JPanel categoriesPage(){
        adminRequest("CATEGORIES");
        JPanel p=new JPanel(new BorderLayout(0,14));p.setOpaque(false);JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));actions.setOpaque(false);
        actions.add(action("＋ Thêm danh mục",ORANGE,e->editCategory(null)));actions.add(action("✎ Sửa",NAVY,e->editCategory(categoriesTable.getSelectedRow())));actions.add(action("⌫ Xóa",new Color(190,70,70),e->deleteCategory()));actions.add(action("↻ Làm mới",new Color(90,110,135),e->showPage("Danh mục")));addSearch(actions,categoriesTable);
        p.add(actions,BorderLayout.NORTH);p.add(tableCard(categoriesTable),BorderLayout.CENTER);return p;
    }

    private void editCategory(Integer row){
        if(row!=null&&row>=0)row=categoriesTable.convertRowIndexToModel(row);if(row==null||row<0)row=null;JTextField name=new JTextField(row==null?"":String.valueOf(categoriesModel.getValueAt(row,1)));JCheckBox active=new JCheckBox("Đang hoạt động",row==null||"Hoạt động".equals(categoriesModel.getValueAt(row,2)));JPanel f=new JPanel(new GridLayout(0,1,8,8));f.add(name);f.add(active);
        if(JOptionPane.showConfirmDialog(this,f,row==null?"Thêm danh mục":"Sửa danh mục",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;if(name.getText().isBlank()){msg("Tên danh mục không được trống");return;}adminRequest("CATEGORY_SAVE",Protocol.encode(name.getText().trim()),String.valueOf(active.isSelected()));
    }

    private void deleteCategory(){int r=categoriesTable.getSelectedRow();if(r<0){msg("Chọn danh mục cần xóa");return;}r=categoriesTable.convertRowIndexToModel(r);if(JOptionPane.showConfirmDialog(this,"Xóa danh mục này?","Xác nhận",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION)adminRequest("CATEGORY_DELETE",String.valueOf(categoriesModel.getValueAt(r,0)));}

    private JPanel tablesPage(){
        adminRequest("TABLES");JPanel p=new JPanel(new BorderLayout(0,14));p.setOpaque(false);JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));actions.setOpaque(false);
        actions.add(action("＋ Thêm / đặt bàn",ORANGE,e->editTable(null)));actions.add(action("✎ Sửa trạng thái",NAVY,e->editTable(tablesTable.getSelectedRow())));actions.add(action("⌫ Xóa",new Color(190,70,70),e->deleteTable()));actions.add(action("↻ Làm mới",new Color(90,110,135),e->showPage("Bàn ăn")));
        p.add(actions,BorderLayout.NORTH);p.add(tableCard(tablesTable),BorderLayout.CENTER);return p;
    }

    private void editTable(Integer row){
        if(row!=null&&row>=0)row=tablesTable.convertRowIndexToModel(row);JTextField id=new JTextField(row==null?"":String.valueOf(tablesModel.getValueAt(row,0)));JTextField name=new JTextField(row==null?"":String.valueOf(tablesModel.getValueAt(row,1)));JComboBox<String> status=new JComboBox<>(new String[]{"AVAILABLE","OCCUPIED","RESERVED","WAIT_PAYMENT"});if(row!=null)status.setSelectedItem(String.valueOf(tablesModel.getValueAt(row,2)));
        JPanel f=new JPanel(new GridLayout(0,2,8,8));f.add(new JLabel("Mã bàn"));f.add(id);f.add(new JLabel("Tên bàn"));f.add(name);f.add(new JLabel("Trạng thái"));f.add(status);
        if(JOptionPane.showConfirmDialog(this,f,row==null?"Thêm bàn":"Cập nhật bàn",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;try{int n=Integer.parseInt(id.getText().trim());if(name.getText().isBlank())throw new IllegalArgumentException("Tên bàn không được trống");adminRequest("TABLE_SAVE",String.valueOf(n),Protocol.encode(name.getText().trim()),String.valueOf(status.getSelectedItem()));}catch(Exception e){error(e);}
    }

    private void deleteTable(){int r=tablesTable.getSelectedRow();if(r<0){msg("Chọn bàn cần xóa");return;}r=tablesTable.convertRowIndexToModel(r);if(JOptionPane.showConfirmDialog(this,"Xóa bàn này?","Xác nhận",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION)adminRequest("TABLE_DELETE",String.valueOf(tablesModel.getValueAt(r,0)));}

    private JPanel reportsPage(){
        if(!dashboardLoaded)adminRequest("DASHBOARD");JPanel p=new JPanel(new BorderLayout(0,14));p.setOpaque(false);JPanel cards=new JPanel(new GridLayout(1,3,12,0));cards.setOpaque(false);cards.add(metric("DOANH THU HÔM NAY",money(new java.math.BigDecimal(dashboardData.getOrDefault("REVENUE_TODAY","0"))),growth("REVENUE_TODAY","REVENUE_YESTERDAY"),ORANGE));cards.add(metric("ĐƠN HÔM NAY",dashboardData.getOrDefault("ORDERS_TODAY","0"),growth("ORDERS_TODAY","ORDERS_YESTERDAY"),EMERALD));cards.add(metric("GIÁ TRỊ TRUNG BÌNH",money(new java.math.BigDecimal(dashboardData.getOrDefault("AVG_ORDER","0"))),"Từ giao dịch đã thanh toán",new Color(73,117,181)));p.add(cards,BorderLayout.NORTH);p.add(new RevenueChart(revenuePoints),BorderLayout.CENTER);return p;
    }

    private JPanel settingsPage(){adminRequest("SETTINGS");JPanel p=new JPanel(new BorderLayout(0,14));p.setOpaque(false);JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));actions.setOpaque(false);actions.add(action("＋ Lưu cài đặt",ORANGE,e->editSetting()));actions.add(action("↻ Làm mới",new Color(90,110,135),e->showPage("Cài đặt")));p.add(actions,BorderLayout.NORTH);p.add(tableCard(settingsTable),BorderLayout.CENTER);return p;}
    private void editSetting(){JTextField key=new JTextField(),value=new JTextField();JPanel f=new JPanel(new GridLayout(0,2,8,8));f.add(new JLabel("Khóa"));f.add(key);f.add(new JLabel("Giá trị"));f.add(value);if(JOptionPane.showConfirmDialog(this,f,"Lưu cài đặt",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION&&!key.getText().isBlank())adminRequest("SETTING_SAVE",Protocol.encode(key.getText().trim()),Protocol.encode(value.getText()));}
    private JPanel auditPage(){adminRequest("AUDIT");JPanel p=new JPanel(new BorderLayout(0,14));p.setOpaque(false);JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));actions.setOpaque(false);actions.add(action("↻ Làm mới nhật ký",ORANGE,e->showPage("Nhật ký hoạt động")));p.add(actions,BorderLayout.NORTH);p.add(tableCard(auditTable),BorderLayout.CENTER);return p;}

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
        addSearch(actions,usersTable);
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
        addSearch(actions,foodsTable);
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
            adminRequest("DB_CHECK");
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

    private void addSearch(JPanel actions,JTable table){
        JTextField search=new JTextField(14);search.setToolTipText("Tìm kiếm");TableRowSorter<DefaultTableModel> sorter=new TableRowSorter<>((DefaultTableModel)table.getModel());table.setRowSorter(sorter);search.getDocument().addDocumentListener(new DocumentListener(){private void filter(){String q=search.getText().trim();sorter.setRowFilter(q.isEmpty()?null:RowFilter.regexFilter("(?i)"+Pattern.quote(q)));}public void insertUpdate(DocumentEvent e){filter();}public void removeUpdate(DocumentEvent e){filter();}public void changedUpdate(DocumentEvent e){filter();}});actions.add(new JLabel("Tìm:"));actions.add(search);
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

    private void loadUsers(){adminRequest("USERS");}

    private void loadFoods(){adminRequest("FOODS");}

    private void loadSessions(){adminRequest("SESSIONS");}

    // ==================== SỬA FORM TÀI KHOẢN ====================
    private void editUser(Integer row){
        try{
            JTextField u=new JTextField();
            JTextField n=new JTextField();
            JPasswordField pw=new JPasswordField();
            JComboBox<String> r=new JComboBox<>(new String[]{"STAFF","KITCHEN","CASHIER","ADMIN"});
            JCheckBox active=new JCheckBox("Được phép đăng nhập",true);

            if(row!=null){
                u.setText(String.valueOf(usersModel.getValueAt(row,1)));
                n.setText(String.valueOf(usersModel.getValueAt(row,2)));
                r.setSelectedItem(String.valueOf(usersModel.getValueAt(row,3)));
                active.setSelected("Hoạt động".equals(usersModel.getValueAt(row,4)));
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

            String id=row==null?"0":String.valueOf(usersModel.getValueAt(row,0));
            adminRequest("USER_SAVE",id,Protocol.encode(u.getText().trim()),Protocol.encode(n.getText()),String.valueOf(r.getSelectedItem()),String.valueOf(active.isSelected()),pwd);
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
        adminRequest("USER_DELETE",String.valueOf(usersModel.getValueAt(row,0)));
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
                id.setText(String.valueOf(foodsModel.getValueAt(row,0)));
                name.setText(String.valueOf(foodsModel.getValueAt(row,1)));
                category.setText(String.valueOf(foodsModel.getValueAt(row,2)));
                price.setText(String.valueOf(foodsModel.getValueAt(row,3)).replace(" đ","").replace(".",""));
                available.setSelected("Đang bán".equals(foodsModel.getValueAt(row,4)));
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

            adminRequest("FOOD_SAVE",row==null?"0":String.valueOf(fid),Protocol.encode(name.getText().trim()),Protocol.encode(category.getText().trim()),String.valueOf(cost),String.valueOf(available.isSelected()));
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
        adminRequest("FOOD_TOGGLE",String.valueOf(id));
    }

    private void deleteFood(){
        int r=foodsTable.getSelectedRow();
        if(r<0){ msg("Chọn món cần xóa"); return; }
        r=foodsTable.convertRowIndexToModel(r);
        int id=((Number)foodsModel.getValueAt(r,0)).intValue();
        if(JOptionPane.showConfirmDialog(this,"Xóa món này? Nếu món đã có trong đơn hàng, database sẽ từ chối để bảo toàn lịch sử.","Xác nhận",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return;
        adminRequest("FOOD_DELETE",String.valueOf(id));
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
        private final List<String[]> points;
        private RevenueChart(List<String[]> points){
            this.points=points;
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
            if(points.isEmpty()){
                g.setColor(MUTED);g.setFont(new Font("Segoe UI",Font.PLAIN,12));g.drawString("Chưa có dữ liệu doanh thu",left,top+h/2);g.dispose();return;
            }
            int count=points.size(), gap=Math.max(1,w/count);
            double max=1;for(String[] point:points)try{max=Math.max(max,Double.parseDouble(point[1]));}catch(Exception ignored){}
            for(int i=0;i<count;i++){
                int value=safeNumber(points.get(i)[1]);
                int barH=(int)(value*h/max);
                int x=left+i*gap+8;
                int y=top+h-barH;
                g.setColor(i==count-1?ORANGE:EMERALD_SOFT);
                g.fillRoundRect(x,y,Math.max(18,gap-17),barH,9,9);
                g.setColor(MUTED);
                g.setFont(new Font("Segoe UI",Font.PLAIN,10));
                g.drawString(points.get(i)[0],x+5,top+h+20);
            }
            g.setColor(MUTED);
            g.setFont(new Font("Segoe UI",Font.PLAIN,10));
            g.drawString("100tr",0,top+3);
            g.drawString("50tr",4,top+h/2+3);
            g.drawString("0",14,top+h+3);
            g.dispose();
        }
        private static int safeNumber(String value){try{return (int)Double.parseDouble(value);}catch(Exception e){return 0;}}
    }

    /** Chế độ xem thử giao diện: mở thẳng Dashboard, không yêu cầu đăng nhập. */
    public static void main(String[] args){
        SwingUtilities.invokeLater(() -> new AdminClient("admin").setVisible(true));
    }
}   
