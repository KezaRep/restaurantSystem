package client;

import database.DatabaseConnection;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.security.*;
import java.sql.*;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Unified sign-in screen for Admin, Service, Kitchen and Cashier. */
public class LoginApp extends JFrame {
    private final JTextField username = new JTextField("admin", 18);
    private final JPasswordField password = new JPasswordField("admin123", 18);
    private final JComboBox<String> role = new JComboBox<>(new String[]{"ADMIN", "STAFF", "KITCHEN", "CASHIER"});
    private final JTextField host = new JTextField("localhost", 12);
    private final JTextField port = new JTextField("1099", 6);
    private static final Color NAVY = new Color(25, 39, 62), ORANGE = new Color(232,122,65);
    public LoginApp() {
        super("SAVORY • Đăng nhập hệ thống");
        setDefaultCloseOperation(EXIT_ON_CLOSE); setSize(850,570); setMinimumSize(new Dimension(760,520)); setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(247,245,240)); setLayout(new GridLayout(1,2));
        JPanel brand=new JPanel(new BorderLayout()); brand.setBackground(NAVY); brand.setBorder(new EmptyBorder(45,42,40,36));
        JLabel logo=new JLabel("SAVORY"); logo.setForeground(Color.WHITE); logo.setFont(new Font("Segoe UI",Font.BOLD,34));
        JLabel sub=new JLabel("<html><div style='width:260px'>RESTAURANT<br>MANAGEMENT SYSTEM</div></html>"); sub.setForeground(new Color(202,213,229)); sub.setFont(new Font("Segoe UI",Font.PLAIN,17));
        JLabel desc=new JLabel("<html><div style='width:270px;line-height:1.6'>Nền tảng quản lý nhà hàng tập trung. Kết nối nhân viên, bếp, thu ngân và quản trị viên trên cùng hệ thống.</div></html>"); desc.setForeground(new Color(190,201,218)); desc.setFont(new Font("Segoe UI",Font.PLAIN,14));
        JPanel brandTop=new JPanel(new GridLayout(0,1,0,14)); brandTop.setOpaque(false); brandTop.add(logo);brandTop.add(sub);brand.add(brandTop,BorderLayout.NORTH);brand.add(desc,BorderLayout.CENTER);
        JLabel foot=new JLabel("JAVA RMI  •  REAL-TIME OPERATIONS");foot.setForeground(new Color(150,166,188));foot.setFont(new Font("Segoe UI",Font.BOLD,10));brand.add(foot,BorderLayout.SOUTH);add(brand);
        JPanel form=new JPanel();form.setBackground(new Color(247,245,240));form.setBorder(new EmptyBorder(48,42,38,42));form.setLayout(new BoxLayout(form,BoxLayout.Y_AXIS));
        JLabel title=new JLabel("Chào mừng trở lại");title.setFont(new Font("Segoe UI",Font.BOLD,25));title.setForeground(NAVY);
        JLabel hint=new JLabel("Đăng nhập để tiếp tục");hint.setForeground(new Color(130,140,155));hint.setBorder(new EmptyBorder(7,0,25,0));
        form.add(title);form.add(hint);addField(form,"VAI TRÒ",role);addField(form,"TÊN ĐĂNG NHẬP",username);addField(form,"MẬT KHẨU",password);
        JLabel server=new JLabel("KẾT NỐI MÁY CHỦ RMI");server.setFont(new Font("Segoe UI",Font.BOLD,10));server.setForeground(new Color(125,135,150));server.setBorder(new EmptyBorder(16,0,7,0));form.add(server);
        JPanel conn=new JPanel(new GridLayout(1,2,8,0));conn.setOpaque(false);conn.add(host);conn.add(port);styleInput(host);styleInput(port);form.add(conn);
        JButton login=new JButton("ĐĂNG NHẬP  →");login.setBackground(ORANGE);login.setForeground(Color.WHITE);login.setFont(new Font("Segoe UI",Font.BOLD,14));login.setFocusPainted(false);login.setBorder(new EmptyBorder(13,16,13,16));login.setAlignmentX(Component.LEFT_ALIGNMENT);login.setMaximumSize(new Dimension(Integer.MAX_VALUE,48));login.addActionListener(e->signIn());form.add(Box.createVerticalStrut(22));form.add(login);
        JLabel demo=new JLabel("<html><b>Tài khoản demo mặc định</b><br>Admin: admin / admin123<br>Nhân viên: staff / 123456<br>Bếp: kitchen / 123456<br>Thu ngân: cashier / 123456</html>");demo.setForeground(new Color(120,130,145));demo.setFont(new Font("Segoe UI",Font.PLAIN,11));demo.setBorder(new EmptyBorder(22,0,0,0));form.add(demo);add(form);
        role.addActionListener(e->{boolean admin="ADMIN".equals(role.getSelectedItem());username.setText(admin?"admin":switch((String)role.getSelectedItem()){case "STAFF"->"staff";case "KITCHEN"->"kitchen";default->"cashier";});password.setText(admin?"admin123":"123456");});
    }
    private void addField(JPanel p,String label,JComponent c){JLabel l=new JLabel(label);l.setFont(new Font("Segoe UI",Font.BOLD,10));l.setForeground(new Color(125,135,150));l.setBorder(new EmptyBorder(10,0,6,0));l.setAlignmentX(Component.LEFT_ALIGNMENT);p.add(l);styleInput(c);c.setMaximumSize(new Dimension(Integer.MAX_VALUE,39));c.setAlignmentX(Component.LEFT_ALIGNMENT);p.add(c);}
    private void styleInput(JComponent c){c.setFont(new Font("Segoe UI",Font.PLAIN,13));c.setBackground(Color.WHITE);c.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(225,225,220)),new EmptyBorder(8,10,8,10)));}
    private void signIn(){
        String u=username.getText().trim(), r=(String)role.getSelectedItem(); char[] pw=password.getPassword();
        if(u.isBlank()||pw.length==0){JOptionPane.showMessageDialog(this,"Vui lòng nhập tài khoản và mật khẩu.");return;}
        try{
            ensureAuthSchema();
            try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("SELECT password_hash,role,active FROM app_users WHERE username=?")){
                q.setString(1,u);try(ResultSet rs=q.executeQuery()){
                    if(!rs.next()||!rs.getBoolean("active")||!r.equals(rs.getString("role"))||!verify(pw,rs.getString("password_hash"))){JOptionPane.showMessageDialog(this,"Thông tin đăng nhập không chính xác hoặc tài khoản đã bị khóa.");return;}
                }
            }
            if("ADMIN".equals(r)){new AdminClient(u).setVisible(true);dispose();return;}
            System.setProperty("restaurant.username",u);System.setProperty("restaurant.host",host.getText().trim());System.setProperty("restaurant.port",port.getText().trim());
            switch(r){case "STAFF"->new StaffClient().setVisible(true);case "KITCHEN"->new KitchenClient().setVisible(true);case "CASHIER"->new CashierClient().setVisible(true);}
            dispose();
        }catch(Exception ex){JOptionPane.showMessageDialog(this,"Không thể đăng nhập: "+ex.getMessage()+"\nHãy kiểm tra MySQL và import database/restaurant_schema.sql.","Lỗi kết nối",JOptionPane.ERROR_MESSAGE);}
    }
    public static void ensureAuthSchema() throws Exception {
        try(Connection c=DatabaseConnection.getConnection();Statement s=c.createStatement()){
            s.executeUpdate("CREATE TABLE IF NOT EXISTS app_users(user_id BIGINT AUTO_INCREMENT PRIMARY KEY,username VARCHAR(60) NOT NULL UNIQUE,password_hash VARCHAR(255) NOT NULL,role VARCHAR(20) NOT NULL,full_name VARCHAR(120),active TINYINT(1) NOT NULL DEFAULT 1,created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS client_sessions(client_id VARCHAR(64) PRIMARY KEY,username VARCHAR(60) NOT NULL,role VARCHAR(20) NOT NULL,ip VARCHAR(64),hostname VARCHAR(255),login_time BIGINT NOT NULL,last_activity_time BIGINT NOT NULL,logout_time BIGINT NULL,status VARCHAR(16) NOT NULL,INDEX idx_client_status(status),INDEX idx_client_login(login_time))");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS sync_events(event_id BIGINT AUTO_INCREMENT PRIMARY KEY,node_id VARCHAR(80) NOT NULL,event_type VARCHAR(40) NOT NULL,event_data TEXT,created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,INDEX idx_sync_created(created_at))");
        }
        seed("admin","admin123","ADMIN","Administrator");seed("staff","123456","STAFF","Nhân viên phục vụ");seed("kitchen","123456","KITCHEN","Nhân viên bếp");seed("cashier","123456","CASHIER","Nhân viên thu ngân");
    }
    public static String hash(char[] password) throws Exception {
        byte[] salt=new byte[16];SecureRandom.getInstanceStrong().nextBytes(salt);PBEKeySpec spec=new PBEKeySpec(password,salt,120000,256);
        byte[] key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();spec.clearPassword();
        return "PBKDF2$120000$"+Base64.getEncoder().encodeToString(salt)+"$"+Base64.getEncoder().encodeToString(key);
    }
    private static boolean verify(char[] password,String stored)throws Exception{
        String[] p=stored.split("\\$");if(p.length!=4||!p[0].equals("PBKDF2"))return false;
        byte[] salt=Base64.getDecoder().decode(p[2]), expected=Base64.getDecoder().decode(p[3]);PBEKeySpec spec=new PBEKeySpec(password,salt,Integer.parseInt(p[1]),expected.length*8);
        byte[] actual=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();spec.clearPassword();return MessageDigest.isEqual(expected,actual);
    }
    private static void seed(String u,String p,String r,String n)throws Exception{
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("SELECT 1 FROM app_users WHERE username=?")){q.setString(1,u);try(ResultSet rs=q.executeQuery()){if(rs.next())return;}}
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("INSERT INTO app_users(username,password_hash,role,full_name) VALUES(?,?,?,?)")){q.setString(1,u);q.setString(2,hash(p.toCharArray()));q.setString(3,r);q.setString(4,n);q.executeUpdate();}
    }
    public static void main(String[] args){SwingUtilities.invokeLater(()->new LoginApp().setVisible(true));}
}
