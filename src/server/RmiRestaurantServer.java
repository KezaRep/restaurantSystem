package server;
import rmi.*; import model.*; import dao.*; import database.DatabaseConnection;
import java.rmi.*; import java.rmi.registry.*; import java.rmi.server.*; import java.net.*; import java.sql.*;
import java.util.*; import java.util.concurrent.*;
public class RmiRestaurantServer extends UnicastRemoteObject implements RestaurantRemote {
 private final String nodeId; private final Map<String,Session> sessions=new ConcurrentHashMap<>();
 private final OrderDAO orders=new OrderDAO(); private final PaymentDAO payments=new PaymentDAO();
 private record Session(ClientInfo info,ClientCallback callback){}
 public RmiRestaurantServer(String id)throws RemoteException{super();nodeId=id;}
 public String nodeId(){return nodeId;}
 private void ensureSchema()throws SQLException{
  try(Connection c=DatabaseConnection.getConnection();Statement s=c.createStatement()){
   s.executeUpdate("CREATE TABLE IF NOT EXISTS client_sessions(client_id VARCHAR(64) PRIMARY KEY, username VARCHAR(60), role VARCHAR(20), ip VARCHAR(64), hostname VARCHAR(255), login_time BIGINT, last_activity_time BIGINT, logout_time BIGINT NULL, status VARCHAR(16))");
   s.executeUpdate("CREATE TABLE IF NOT EXISTS sync_events(event_id BIGINT AUTO_INCREMENT PRIMARY KEY, node_id VARCHAR(80), event_type VARCHAR(40), event_data TEXT, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
  }
 }
 private void persist(ClientInfo i)throws SQLException{
  try(Connection c=DatabaseConnection.getConnection();PreparedStatement p=c.prepareStatement("INSERT INTO client_sessions(client_id,username,role,ip,hostname,login_time,last_activity_time,logout_time,status) VALUES(?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE last_activity_time=VALUES(last_activity_time),logout_time=VALUES(logout_time),status=VALUES(status)")){
   p.setString(1,i.id());p.setString(2,i.username());p.setString(3,i.role());p.setString(4,i.ip());p.setString(5,i.hostname());p.setLong(6,i.loginTime());p.setLong(7,i.lastActivityTime());if(i.logoutTime()==0)p.setNull(8,Types.BIGINT);else p.setLong(8,i.logoutTime());p.setString(9,i.status());p.executeUpdate();
  }
 }
 public String register(String username,String role,ClientCallback cb)throws RemoteException{
  if(username==null||username.isBlank()||username.length()>60||!Set.of("STAFF","KITCHEN","CASHIER").contains(role))throw new RemoteException("Thông tin Client/vai trò không hợp lệ");
  try{
   String id=UUID.randomUUID().toString(); InetAddress addr=RemoteServer.getClientHost()==null?InetAddress.getLoopbackAddress():InetAddress.getByName(RemoteServer.getClientHost());
   long now=System.currentTimeMillis();ClientInfo i=new ClientInfo(id,username.trim(),role,addr.getHostAddress(),addr.getHostName(),now,now,0,"ONLINE");
   sessions.put(id,new Session(i,cb));persist(i);log("CLIENT_LOGIN",i.display());return id;
  }catch(Exception e){throw new RemoteException("Đăng ký Client thất bại",e);}
 }
 public void heartbeat(String id)throws RemoteException{Session s=sessions.get(id);if(s==null)return;ClientInfo n=s.info.withActivity(System.currentTimeMillis());sessions.put(id,new Session(n,s.callback));try{persist(n);}catch(SQLException e){throw new RemoteException(e.getMessage(),e);}}
 public void disconnect(String id)throws RemoteException{Session s=sessions.remove(id);if(s!=null){ClientInfo n=s.info.offline(System.currentTimeMillis());try{persist(n);log("CLIENT_LOGOUT",n.display());}catch(SQLException e){throw new RemoteException(e.getMessage(),e);}}}
 public List<ClientInfo> clients()throws RemoteException{try(Connection c=DatabaseConnection.getConnection();PreparedStatement p=c.prepareStatement("SELECT client_id,username,role,ip,hostname,login_time,last_activity_time,COALESCE(logout_time,0),status FROM client_sessions ORDER BY login_time DESC");ResultSet r=p.executeQuery()){List<ClientInfo> out=new ArrayList<>();while(r.next())out.add(new ClientInfo(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getLong(6),r.getLong(7),r.getLong(8),r.getString(9)));return out;}catch(SQLException e){throw new RemoteException(e.getMessage(),e);}}
 private void log(String type,String data)throws SQLException{try(Connection c=DatabaseConnection.getConnection();PreparedStatement p=c.prepareStatement("INSERT INTO sync_events(node_id,event_type,event_data) VALUES(?,?,?)")){p.setString(1,nodeId);p.setString(2,type);p.setString(3,data);p.executeUpdate();}}
 private void send(Session s,Message m){try{s.callback.onMessage(m);}catch(Exception e){sessions.remove(s.info.id());}}
 private void broadcast(String role,Message m){for(Session s:sessions.values())if(role==null||role.equals(s.info.role()))send(s,m);}
 private String snapshot()throws SQLException{StringJoiner j=new StringJoiner("\n");for(Protocol.Order o:orders.active())j.add(o.wire());return j.toString();}
 public synchronized void send(String id,Message m)throws RemoteException{
  Session s=sessions.get(id);if(s==null)throw new RemoteException("Client session không còn hoạt động");
  try{
   ClientInfo a=s.info.withActivity(System.currentTimeMillis());sessions.put(id,new Session(a,s.callback));persist(a);
   int t=m.getTableNo();
   switch(m.getType()){
    case REQUEST_SNAPSHOT -> send(s,new Message(Message.Type.SNAPSHOT,"SERVER",0,snapshot()));
    case CREATE_ORDER,ADD_ITEM -> {if(!Set.of("STAFF","CASHIER").contains(a.role()))throw new IllegalArgumentException("Không có quyền");String[] x=m.getContent().split("\\t",3);if(x.length<2)throw new IllegalArgumentException("Thiếu mã món/số lượng");Menu.Dish d=Menu.get(x[0]);if(d==null)throw new IllegalArgumentException("Món không tồn tại");int q=Integer.parseInt(x[1]);String note=x.length>2?Protocol.decode(x[2]):"";Protocol.Order o=orders.create(t,d.id(),q,note,UUID.randomUUID().toString(),a.username());send(s,new Message(Message.Type.ORDER_ACK,"SERVER",t,"Đã gửi "+d.name()+" x"+q+" đến bếp"));broadcast("KITCHEN",new Message(Message.Type.NEW_ORDER_NOTIFY,"SERVER",t,o.wire()));broadcast(null,new Message(Message.Type.SNAPSHOT,"SERVER",0,snapshot()));log("ORDER",o.wire());}
    case UPDATE_COOK_STATUS -> {if(!"KITCHEN".equals(a.role()))throw new IllegalArgumentException("Chỉ bếp được thao tác");String[] x=m.getContent().split("\\t",2);Protocol.Order o=orders.updateItem(Long.parseLong(x[0]),t,x[1]);if("READY".equals(o.status()))broadcast("STAFF",new Message(Message.Type.SERVE_NOTIFY,"SERVER",t,o.wire()));broadcast(null,new Message(Message.Type.SNAPSHOT,"SERVER",0,snapshot()));log("ORDER_STATUS",o.wire());}
    case REQUEST_CHECKOUT -> {if(!Set.of("STAFF","CASHIER").contains(a.role()))throw new IllegalArgumentException("Không có quyền");PaymentDAO.Bill b=payments.bill(t);if(b.total().signum()==0)throw new IllegalArgumentException("Bàn chưa có món");send(s,new Message(Message.Type.BILL_INFO,"SERVER",t,b.details()+"TOTAL\t"+b.total().toPlainString()));}
    case CONFIRM_PAYMENT -> {if(!"CASHIER".equals(a.role()))throw new IllegalArgumentException("Chỉ thu ngân được thanh toán");PaymentDAO.Bill b=payments.pay(t,"MOCK");log("MOCK_PAYMENT",t+"|"+b.total()+"|"+m.getContent());broadcast(null,new Message(Message.Type.PAYMENT_DONE,"SERVER",t,"Thanh toán MOCK thành công • "+b.total()));broadcast("CASHIER",new Message(Message.Type.PAYMENT_HISTORY,"SERVER",0,payments.history()));broadcast(null,new Message(Message.Type.SNAPSHOT,"SERVER",0,snapshot()));}
    case REQUEST_PAYMENT_HISTORY -> {if(!"CASHIER".equals(a.role()))throw new IllegalArgumentException("Chỉ thu ngân");send(s,new Message(Message.Type.PAYMENT_HISTORY,"SERVER",0,payments.history()));}
    case PING -> {}
    default -> throw new IllegalArgumentException("Lệnh không hỗ trợ");
   }
  }catch(Exception e){send(s,new Message(Message.Type.ERROR,"SERVER",0,e.getMessage()==null?"Lỗi xử lý":e.getMessage()));}
 }
 public static void main(String[] args)throws Exception{
  int port=args.length>0?Integer.parseInt(args[0]):1099;String id=args.length>1?args[1]:"SERVER-"+port;
  try(Connection c=DatabaseConnection.getConnection()){System.out.println("DB local OK: "+c.getCatalog());}
  RmiRestaurantServer service=new RmiRestaurantServer(id);service.ensureSchema();
  Registry registry;try{registry=LocateRegistry.createRegistry(port);}catch(RemoteException e){registry=LocateRegistry.getRegistry(port);}
  registry.rebind("RestaurantService",service);System.out.println(id+" RMI ready on port "+port);
  final Registry activeRegistry=registry; Runtime.getRuntime().addShutdownHook(new Thread(()->{try{UnicastRemoteObject.unexportObject(service,true);UnicastRemoteObject.unexportObject(activeRegistry,true);}catch(Exception ignored){}}));
 }
}
