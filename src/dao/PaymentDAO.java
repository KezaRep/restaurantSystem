package dao;
import database.DatabaseConnection;
import java.sql.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
public class PaymentDAO {
 public record Bill(String details,BigDecimal subtotal,BigDecimal discount,BigDecimal tax,BigDecimal total,String invoiceId) {}
 private BigDecimal taxRate(Connection c) {
  try(PreparedStatement s=c.prepareStatement("SELECT setting_value FROM app_settings WHERE setting_key='tax_rate'" );ResultSet r=s.executeQuery()){
   if(r.next())return new BigDecimal(r.getString(1)).max(BigDecimal.ZERO).min(new BigDecimal("100"));
  }catch(Exception ignored){}
  return BigDecimal.ZERO;
 }
 private Bill bill(Connection c,int table,BigDecimal discount) throws SQLException {
  StringBuilder b=new StringBuilder();BigDecimal subtotal=BigDecimal.ZERO;long minOrder=Long.MAX_VALUE,maxOrder=0;
  String q="SELECT o.order_id,f.food_name,i.quantity,i.unit_price FROM order_items i JOIN foods f ON f.food_id=i.food_id JOIN orders o ON o.order_id=i.order_id WHERE o.table_id=? AND o.status<>'PAID'";
  try(PreparedStatement s=c.prepareStatement(q)){s.setInt(1,table);try(ResultSet r=s.executeQuery()){
   while(r.next()){minOrder=Math.min(minOrder,r.getLong(1));maxOrder=Math.max(maxOrder,r.getLong(1));BigDecimal line=r.getBigDecimal(4).multiply(BigDecimal.valueOf(r.getInt(3)));subtotal=subtotal.add(line);b.append(r.getString(2).replace("\t"," ").replace("\n"," ")).append("\t").append(r.getInt(3)).append("\t").append(r.getBigDecimal(4).toPlainString()).append("\t").append(line.toPlainString()).append("\n");}
  }}
  if(subtotal.signum()==0)return new Bill(b.toString(),subtotal,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,"INV-"+table+"-EMPTY");
  BigDecimal safeDiscount=(discount==null?BigDecimal.ZERO:discount).max(BigDecimal.ZERO).min(subtotal);
  BigDecimal taxable=subtotal.subtract(safeDiscount); BigDecimal tax=taxable.multiply(taxRate(c)).divide(new BigDecimal("100"),2,RoundingMode.HALF_UP); BigDecimal total=taxable.add(tax);
  String invoice="INV-"+table+"-"+minOrder+"-"+maxOrder;
  return new Bill(b.toString(),subtotal,safeDiscount,tax,total,invoice);
 }
 public Bill bill(int table) throws SQLException {try(Connection c=DatabaseConnection.getConnection()){return bill(c,table,BigDecimal.ZERO);}}
 public Bill bill(int table,BigDecimal discount) throws SQLException {try(Connection c=DatabaseConnection.getConnection()){return bill(c,table,discount);}}
 public Bill pay(int table) throws SQLException { return pay(table, "CASH"); }
 public Bill pay(int table,String method) throws SQLException { return pay(table,method,BigDecimal.ZERO,BigDecimal.ZERO); }
 public Bill pay(int table,String method,BigDecimal paid,BigDecimal discount) throws SQLException {
  return pay(table, method, paid, discount, java.util.UUID.randomUUID().toString());
 }
 public Bill pay(int table,String method,BigDecimal paid,BigDecimal discount,String requestId) throws SQLException {
  if (!java.util.Set.of("CASH", "CARD", "TRANSFER").contains(method)) throw new IllegalArgumentException("Phương thức thanh toán không hợp lệ");
  if (requestId == null || requestId.isBlank()) throw new IllegalArgumentException("Thiếu requestId thanh toán");
  try(Connection c=DatabaseConnection.getConnection()){
   c.setAutoCommit(false);
   try {
    Bill previous = existingCheckout(c, requestId);
    if (previous != null) { c.commit(); return previous; }
    try(PreparedStatement s=c.prepareStatement("SELECT table_id FROM restaurant_tables WHERE table_id=? FOR UPDATE")){s.setInt(1,table);try(ResultSet r=s.executeQuery()){if(!r.next())throw new IllegalArgumentException("Bàn không tồn tại");}}
    Bill bill=bill(c,table,discount);if(bill.total().signum()==0)throw new IllegalArgumentException("Bàn không có đơn chưa thanh toán");
    if(paid==null||paid.compareTo(bill.total())<0)throw new IllegalArgumentException("Số tiền khách thanh toán chưa đủ");
    try(PreparedStatement s=c.prepareStatement("SELECT COUNT(*) FROM order_items i JOIN orders o ON o.order_id=i.order_id WHERE o.table_id=? AND o.status<>'PAID' AND i.status NOT IN ('READY','SERVED')")){s.setInt(1,table);try(ResultSet r=s.executeQuery()){r.next();if(r.getLong(1)>0)throw new IllegalArgumentException("Vẫn còn món chưa hoàn thành");}}
    // payments.order_id UNIQUE: one payment row per order; prices are stored at ordering time.
    String checkoutId=requestId;
    String q="SELECT o.order_id,SUM(i.quantity*i.unit_price) amount FROM orders o JOIN order_items i ON i.order_id=o.order_id WHERE o.table_id=? AND o.status<>'PAID' GROUP BY o.order_id ORDER BY o.order_id";
    try(PreparedStatement s=c.prepareStatement(q)){s.setInt(1,table);try(ResultSet r=s.executeQuery()){
     List<long[]> ids=new java.util.ArrayList<>(); List<BigDecimal> raw=new java.util.ArrayList<>(); BigDecimal rawTotal=BigDecimal.ZERO;
     while(r.next()){ids.add(new long[]{r.getLong(1)});raw.add(r.getBigDecimal(2));rawTotal=rawTotal.add(r.getBigDecimal(2));}
     try(PreparedStatement ins=c.prepareStatement("INSERT INTO payments(order_id,amount,payment_method,checkout_id) VALUES(?,?,?,?)")){
      BigDecimal allocated=BigDecimal.ZERO;
      for(int i=0;i<ids.size();i++){BigDecimal amount=i==ids.size()-1?bill.total().subtract(allocated):bill.total().multiply(raw.get(i)).divide(rawTotal,2,RoundingMode.HALF_UP);allocated=allocated.add(amount);ins.setLong(1,ids.get(i)[0]);ins.setBigDecimal(2,amount);ins.setString(3,method);ins.setString(4,checkoutId);ins.executeUpdate();}
     }
    }}
    try(PreparedStatement s=c.prepareStatement("UPDATE orders SET status='PAID' WHERE table_id=? AND status<>'PAID'")){s.setInt(1,table);s.executeUpdate();}
    try(PreparedStatement s=c.prepareStatement("UPDATE restaurant_tables SET status='AVAILABLE' WHERE table_id=?")){s.setInt(1,table);s.executeUpdate();}
    c.commit();return bill;
   }catch(Exception e){c.rollback();if(e instanceof SQLException x)throw x;if(e instanceof RuntimeException x)throw x;throw new SQLException(e);}finally{c.setAutoCommit(true);}
 }
 }
 private Bill existingCheckout(Connection c,String requestId) throws SQLException {
  try(PreparedStatement s=c.prepareStatement("SELECT COALESCE(SUM(amount),0) total FROM payments WHERE checkout_id=?")){
   s.setString(1, requestId);
   try(ResultSet r=s.executeQuery()){
    if(!r.next() || r.getBigDecimal(1).signum()==0) return null;
    return new Bill("", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
      r.getBigDecimal(1), "CHECKOUT-" + requestId);
   }
  }
 }
 public String history() throws SQLException {
  // One checkout = one row even when the table had multiple orders.
  // Wire: H\tcheckoutId(base64)\ttable\tamount\tpaidAt(epoch milliseconds)\tmethod(base64)
  //       I\tname(base64)\tquantity\tunitPrice\tlineTotal
  //       E
  StringBuilder out=new StringBuilder();
  String q="SELECT COALESCE(checkout_id,CONCAT('legacy-',payment_id)) checkout_id, " +
    "MIN(o.table_id) table_id,SUM(p.amount) amount,MAX(p.paid_at) paid_at, " +
    "MAX(p.payment_method) method FROM payments p JOIN orders o ON o.order_id=p.order_id " +
    "GROUP BY COALESCE(checkout_id,CONCAT('legacy-',payment_id)) ORDER BY paid_at DESC LIMIT 100";
  try(Connection c=DatabaseConnection.getConnection();PreparedStatement ps=c.prepareStatement(q);ResultSet rs=ps.executeQuery()){
   String iq="SELECT f.food_name,i.quantity,i.unit_price FROM payments p " +
      "JOIN order_items i ON i.order_id=p.order_id JOIN foods f ON f.food_id=i.food_id " +
      "WHERE COALESCE(p.checkout_id,CONCAT('legacy-',p.payment_id))=? ORDER BY i.item_id";
   try(PreparedStatement items=c.prepareStatement(iq)){
    while(rs.next()){
     String id=rs.getString(1);Timestamp ts=rs.getTimestamp(4);
     out.append("H\t").append(model.Protocol.encode(id)).append("\t").append(rs.getInt(2)).append("\t")
       .append(rs.getBigDecimal(3).toPlainString()).append("\t").append(ts==null?0:ts.getTime())
       .append("\t").append(model.Protocol.encode(rs.getString(5))).append("\n");
     items.setString(1,id);
     try(ResultSet ir=items.executeQuery()){
      while(ir.next()){
       BigDecimal price=ir.getBigDecimal(3);int qty=ir.getInt(2);
       out.append("I\t").append(model.Protocol.encode(ir.getString(1))).append("\t").append(qty)
         .append("\t").append(price.toPlainString()).append("\t")
         .append(price.multiply(BigDecimal.valueOf(qty)).toPlainString()).append("\n");
      }
     }
     out.append("E\n");
    }
   }
  }
  return out.toString();
 }
}
