package dao;

import database.DatabaseConnection;
import model.Protocol;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.sql.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Server-side administration queries. Admin clients never receive a database connection. */
public final class AdminDAO {
    public String changePassword(String username, String oldPassword, String newPassword) throws Exception {
        if (newPassword == null || newPassword.length() < 6) throw new IllegalArgumentException("Mật khẩu mới phải có ít nhất 6 ký tự");
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement q = c.prepareStatement("SELECT password_hash FROM app_users WHERE username=? AND active=1")) {
            q.setString(1, username);
            try (ResultSet r = q.executeQuery()) {
                if (!r.next() || !verify(oldPassword.toCharArray(), r.getString(1))) throw new IllegalArgumentException("Mật khẩu hiện tại không đúng");
            }
        }
        String hash = hash(newPassword.toCharArray());
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement q = c.prepareStatement("UPDATE app_users SET password_hash=? WHERE username=?")) { q.setString(1, hash); q.setString(2, username); q.executeUpdate(); }
        audit(username, "PASSWORD_CHANGE", username); return "Đổi mật khẩu thành công";
    }
    public String handle(String request, String actor) throws Exception {
        String[] p = request == null ? new String[0] : request.split("\\t", -1);
        if (p.length == 0) throw new IllegalArgumentException("Thiếu lệnh quản trị");
        return switch (p[0]) {
            case "DASHBOARD" -> dashboard();
            case "DB_CHECK" -> "DB_OK\n";
            case "USERS" -> users();
            case "USER_SAVE" -> userSave(p, actor);
            case "USER_DELETE" -> userDelete(p, actor);
            case "FOODS" -> foods();
            case "FOOD_SAVE" -> foodSave(p, actor);
            case "FOOD_TOGGLE" -> foodToggle(p, actor);
            case "FOOD_DELETE" -> foodDelete(p, actor);
            case "CATEGORIES" -> categories();
            case "CATEGORY_SAVE" -> categorySave(p, actor);
            case "CATEGORY_DELETE" -> categoryDelete(p, actor);
            case "TABLES" -> tables();
            case "TABLE_SAVE" -> tableSave(p, actor);
            case "TABLE_DELETE" -> tableDelete(p, actor);
            case "SESSIONS" -> sessions();
            case "AUDIT" -> audit();
            case "SETTINGS" -> settings();
            case "SETTING_SAVE" -> settingSave(p, actor);
            default -> throw new IllegalArgumentException("Lệnh quản trị không được hỗ trợ: " + p[0]);
        };
    }

    private String dashboard() throws SQLException {
        StringBuilder out = new StringBuilder("DASHBOARD\n");
        try (Connection c = DatabaseConnection.getConnection()) {
            metric(out, "REVENUE_TODAY", scalar(c, "SELECT COALESCE(SUM(amount),0) FROM payments WHERE DATE(paid_at)=CURRENT_DATE"));
            metric(out, "REVENUE_YESTERDAY", scalar(c, "SELECT COALESCE(SUM(amount),0) FROM payments WHERE DATE(paid_at)=CURRENT_DATE-INTERVAL 1 DAY"));
            metric(out, "ORDERS_TODAY", scalar(c, "SELECT COUNT(*) FROM orders WHERE DATE(created_at)=CURRENT_DATE"));
            metric(out, "ORDERS_YESTERDAY", scalar(c, "SELECT COUNT(*) FROM orders WHERE DATE(created_at)=CURRENT_DATE-INTERVAL 1 DAY"));
            metric(out, "AVG_ORDER", scalar(c, "SELECT COALESCE(AVG(x.amount),0) FROM (SELECT o.order_id,SUM(i.quantity*i.unit_price) amount FROM orders o JOIN order_items i ON i.order_id=o.order_id WHERE o.status='PAID' GROUP BY o.order_id) x"));
            metric(out, "SERVED_TODAY", scalar(c, "SELECT COUNT(DISTINCT table_id) FROM orders WHERE DATE(created_at)=CURRENT_DATE"));
            try (PreparedStatement q = c.prepareStatement("SELECT DATE(paid_at),COALESCE(SUM(amount),0) FROM payments WHERE paid_at>=CURRENT_DATE-INTERVAL 6 DAY GROUP BY DATE(paid_at) ORDER BY DATE(paid_at)" ); ResultSet r = q.executeQuery()) {
                while (r.next()) out.append("REVENUE\t").append(r.getDate(1)).append('\t').append(r.getBigDecimal(2)).append('\n');
            }
            try (PreparedStatement q = c.prepareStatement("SELECT f.food_name,SUM(i.quantity) qty,SUM(i.quantity*i.unit_price) amount FROM payments p JOIN order_items i ON i.order_id=p.order_id JOIN foods f ON f.food_id=i.food_id GROUP BY f.food_id,f.food_name ORDER BY qty DESC LIMIT 5"); ResultSet r=q.executeQuery()) {
                while (r.next()) out.append("TOP\t").append(enc(r.getString(1))).append('\t').append(r.getInt(2)).append('\t').append(r.getBigDecimal(3)).append('\n');
            }
            try (PreparedStatement q=c.prepareStatement("SELECT table_id,table_name,status FROM restaurant_tables ORDER BY table_id"); ResultSet r=q.executeQuery()) {
                while (r.next()) out.append("TABLE\t").append(r.getInt(1)).append('\t').append(enc(r.getString(2))).append('\t').append(r.getString(3)).append('\n');
            }
            try (PreparedStatement q=c.prepareStatement("SELECT o.order_id,o.table_id,COALESCE(MAX(f.food_name),''),o.status,COALESCE(SUM(i.quantity*i.unit_price),0) amount FROM orders o JOIN order_items i ON i.order_id=o.order_id JOIN foods f ON f.food_id=i.food_id GROUP BY o.order_id,o.table_id,o.status ORDER BY o.created_at DESC LIMIT 4"); ResultSet r=q.executeQuery()) {
                while (r.next()) out.append("RECENT\t#").append(r.getLong(1)).append('\t').append(enc("Bàn "+String.format("%02d",r.getInt(2)))).append('\t').append(enc(r.getString(3))).append('\t').append(r.getString(4)).append('\t').append(r.getBigDecimal(5)).append('\n');
            }
        }
        return out.toString();
    }

    private String users() throws SQLException {
        StringBuilder out=new StringBuilder("USERS\n");
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("SELECT user_id,username,COALESCE(full_name,''),role,active FROM app_users ORDER BY user_id");ResultSet r=q.executeQuery()){
            while(r.next())out.append("USER\t").append(r.getLong(1)).append('\t').append(enc(r.getString(2))).append('\t').append(enc(r.getString(3))).append('\t').append(r.getString(4)).append('\t').append(r.getBoolean(5)).append('\n');
        } return out.toString();
    }

    private String userSave(String[] p,String actor)throws Exception { require(p,6); try(Connection c=DatabaseConnection.getConnection()){
        if(!Set.of("STAFF","KITCHEN","CASHIER","ADMIN").contains(p[4]))throw new IllegalArgumentException("Vai trò không hợp lệ");
        boolean insert="0".equals(p[1]); String hash=p.length>6&&!p[6].isBlank()?hash(p[6].toCharArray()):null;
        if(insert){if(hash==null)throw new IllegalArgumentException("Cần nhập mật khẩu");try(PreparedStatement q=c.prepareStatement("INSERT INTO app_users(username,password_hash,role,full_name,active) VALUES(?,?,?,?,?)")){q.setString(1,dec(p[2]));q.setString(2,hash);q.setString(3,p[4]);q.setString(4,dec(p[3]));q.setBoolean(5,Boolean.parseBoolean(p[5]));q.executeUpdate();}}
        else {String sql=hash==null?"UPDATE app_users SET full_name=?,role=?,active=? WHERE user_id=?":"UPDATE app_users SET full_name=?,role=?,active=?,password_hash=? WHERE user_id=?";try(PreparedStatement q=c.prepareStatement(sql)){q.setString(1,dec(p[3]));q.setString(2,p[4]);q.setBoolean(3,Boolean.parseBoolean(p[5]));int i=4;if(hash!=null)q.setString(i++,hash);q.setLong(i,Long.parseLong(p[1]));q.executeUpdate();}}
    } audit(actor,"USER_SAVE",p[1]);return users(); }

    private String userDelete(String[] p,String actor)throws Exception {require(p,2);try(Connection c=DatabaseConnection.getConnection();PreparedStatement check=c.prepareStatement("SELECT username FROM app_users WHERE user_id=?")){check.setLong(1,Long.parseLong(p[1]));try(ResultSet r=check.executeQuery()){if(r.next()&&actor.equals(r.getString(1)))throw new IllegalArgumentException("Không thể xóa tài khoản đang đăng nhập");}}try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("DELETE FROM app_users WHERE user_id=?")){q.setLong(1,Long.parseLong(p[1]));q.executeUpdate();}audit(actor,"USER_DELETE",p[1]);return users();}

    private String foods()throws SQLException {StringBuilder out=new StringBuilder("FOODS\n");try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("SELECT food_id,food_name,COALESCE(category,''),price,available FROM foods ORDER BY food_id");ResultSet r=q.executeQuery()){while(r.next())out.append("FOOD\t").append(r.getInt(1)).append('\t').append(enc(r.getString(2))).append('\t').append(enc(r.getString(3))).append('\t').append(r.getBigDecimal(4)).append('\t').append(r.getBoolean(5)).append('\n');}return out.toString();}

    private String foodSave(String[] p,String actor)throws Exception {require(p,6);try(Connection c=DatabaseConnection.getConnection()){boolean insert="0".equals(p[1]);String sql=insert?"INSERT INTO foods(food_name,category,price,available) VALUES(?,?,?,?)":"UPDATE foods SET food_name=?,category=?,price=?,available=? WHERE food_id=?";try(PreparedStatement q=c.prepareStatement(sql)){q.setString(1,dec(p[2]));q.setString(2,dec(p[3]));q.setBigDecimal(3,new BigDecimal(p[4]));q.setBoolean(4,Boolean.parseBoolean(p[5]));if(!insert)q.setInt(5,Integer.parseInt(p[1]));q.executeUpdate();}}audit(actor,"FOOD_SAVE",p[1]);return foods();}

    private String foodToggle(String[] p,String actor)throws Exception {require(p,2);try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("UPDATE foods SET available=1-available WHERE food_id=?")){q.setInt(1,Integer.parseInt(p[1]));q.executeUpdate();}audit(actor,"FOOD_TOGGLE",p[1]);return foods();}
    private String foodDelete(String[] p,String actor)throws Exception {require(p,2);try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("DELETE FROM foods WHERE food_id=?")){q.setInt(1,Integer.parseInt(p[1]));q.executeUpdate();}audit(actor,"FOOD_DELETE",p[1]);return foods();}

    private String categories()throws SQLException {StringBuilder out=new StringBuilder("CATEGORIES\n");try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("SELECT category_id,name,active FROM menu_categories ORDER BY name");ResultSet r=q.executeQuery()){while(r.next())out.append("CATEGORY\t").append(r.getLong(1)).append('\t').append(enc(r.getString(2))).append('\t').append(r.getBoolean(3)).append('\n');}return out.toString();}
    private String categorySave(String[] p,String actor)throws Exception {require(p,3);try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("INSERT INTO menu_categories(name,active) VALUES(?,?) ON DUPLICATE KEY UPDATE active=VALUES(active)")){q.setString(1,dec(p[1]));q.setBoolean(2,Boolean.parseBoolean(p[2]));q.executeUpdate();}audit(actor,"CATEGORY_SAVE",p[1]);return categories();}
    private String categoryDelete(String[] p,String actor)throws Exception {require(p,2);try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("DELETE FROM menu_categories WHERE category_id=?")){q.setLong(1,Long.parseLong(p[1]));q.executeUpdate();}audit(actor,"CATEGORY_DELETE",p[1]);return categories();}

    private String tables()throws SQLException {StringBuilder out=new StringBuilder("TABLES\n");try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("SELECT table_id,table_name,status FROM restaurant_tables ORDER BY table_id");ResultSet r=q.executeQuery()){while(r.next())out.append("TABLE\t").append(r.getInt(1)).append('\t').append(enc(r.getString(2))).append('\t').append(r.getString(3)).append('\n');}return out.toString();}
    private String tableSave(String[] p,String actor)throws Exception {require(p,4);try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("INSERT INTO restaurant_tables(table_id,table_name,status) VALUES(?,?,?) ON DUPLICATE KEY UPDATE table_name=VALUES(table_name),status=VALUES(status)")){q.setInt(1,Integer.parseInt(p[1]));q.setString(2,dec(p[2]));q.setString(3,p[3]);q.executeUpdate();}audit(actor,"TABLE_SAVE",p[1]);return tables();}
    private String tableDelete(String[] p,String actor)throws Exception {require(p,2);try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("DELETE FROM restaurant_tables WHERE table_id=?")){q.setInt(1,Integer.parseInt(p[1]));q.executeUpdate();}audit(actor,"TABLE_DELETE",p[1]);return tables();}

    private String sessions()throws SQLException {StringBuilder out=new StringBuilder("SESSIONS\n");try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("SELECT username,role,COALESCE(ip,''),COALESCE(hostname,''),login_time,status FROM client_sessions ORDER BY login_time DESC");ResultSet r=q.executeQuery()){while(r.next())out.append("SESSION\t").append(enc(r.getString(1))).append('\t').append(r.getString(2)).append('\t').append(enc(r.getString(3))).append('\t').append(enc(r.getString(4))).append('\t').append(r.getLong(5)).append('\t').append(r.getString(6)).append('\n');}return out.toString();}
    private String audit()throws SQLException {StringBuilder out=new StringBuilder("AUDIT\n");try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("SELECT event_id,node_id,event_type,event_data,created_at FROM sync_events ORDER BY event_id DESC LIMIT 200");ResultSet r=q.executeQuery()){while(r.next())out.append("EVENT\t").append(r.getLong(1)).append('\t').append(enc(r.getString(2))).append('\t').append(r.getString(3)).append('\t').append(enc(r.getString(4))).append('\t').append(enc(String.valueOf(r.getTimestamp(5)))).append('\n');}return out.toString();}
    private String settings()throws SQLException {StringBuilder out=new StringBuilder("SETTINGS\n");try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("SELECT setting_key,setting_value FROM app_settings ORDER BY setting_key");ResultSet r=q.executeQuery()){while(r.next())out.append("SETTING\t").append(enc(r.getString(1))).append('\t').append(enc(r.getString(2))).append('\n');}return out.toString();}
    private String settingSave(String[] p,String actor)throws Exception {require(p,3);try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("INSERT INTO app_settings(setting_key,setting_value) VALUES(?,?) ON DUPLICATE KEY UPDATE setting_value=VALUES(setting_value)")){q.setString(1,dec(p[1]));q.setString(2,dec(p[2]));q.executeUpdate();}audit(actor,"SETTING_SAVE",p[1]);return settings();}

    private static void metric(StringBuilder b,String key,Object value){b.append("METRIC\t").append(key).append('\t').append(value).append('\n');}
    private static Object scalar(Connection c,String sql)throws SQLException{try(Statement s=c.createStatement();ResultSet r=s.executeQuery(sql)){r.next();return r.getObject(1);}}
    private static void require(String[] p,int n){if(p.length<n)throw new IllegalArgumentException("Thiếu tham số quản trị");}
    private static String enc(String s){return Protocol.encode(s==null?"":s);}
    private static String dec(String s){return Protocol.decode(s==null?"":s);}
    private static void audit(String actor,String type,String data)throws SQLException{try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("INSERT INTO sync_events(node_id,event_type,event_data) VALUES(?,?,?)")){q.setString(1,"ADMIN:"+actor);q.setString(2,type);q.setString(3,data);q.executeUpdate();}}
    private static String hash(char[] password)throws Exception{byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);KeySpec spec=new PBEKeySpec(password,salt,120000,256);byte[] key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();return "PBKDF2$120000$"+Base64.getEncoder().encodeToString(salt)+"$"+Base64.getEncoder().encodeToString(key);}
    private static boolean verify(char[] password,String stored)throws Exception{String[] p=stored.split("\\$",-1);if(p.length!=4||!"PBKDF2".equals(p[0]))return false;byte[] salt=Base64.getDecoder().decode(p[2]);byte[] expected=Base64.getDecoder().decode(p[3]);KeySpec spec=new PBEKeySpec(password,salt,Integer.parseInt(p[1]),expected.length*8);byte[] actual=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();return java.security.MessageDigest.isEqual(expected,actual);}
}
