package client;
import model.Message; import rmi.*;
import java.net.*; import java.rmi.*; import java.rmi.registry.LocateRegistry; import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject; import java.util.concurrent.*; import java.util.function.Consumer;
public class NetworkClient {
 private volatile RestaurantRemote remote; private volatile String clientId; private volatile boolean connected; private volatile boolean manuallyClosed;
 private final String role; private volatile String username=""; private final Consumer<Message> onMessage; private final Consumer<String> onState;
 private ClientCallback callback;
 public NetworkClient(String role,Consumer<Message> onMessage,Consumer<String> onState){this.role=role;this.onMessage=onMessage;this.onState=onState;}
 private static class CallbackImpl extends UnicastRemoteObject implements ClientCallback { private final Consumer<Message> sink; CallbackImpl(Consumer<Message> s) throws RemoteException {super(0);sink=s;} public void onMessage(Message m){sink.accept(m);} }
 public void setUsername(String n){username=n;}
 public void connect(String host,int port){
	 System.out.println("DEBUG: connect() da duoc goi");
	 manuallyClosed = false;
	 connect(host,port,"localhost",port==1099?1100:1099);}
 public void connect(String primary, int primaryPort,
	         String backup, int backupPort) {
	
	System.out.println("DEBUG: connect 4 tham so da duoc goi");
	System.out.println("Primary: " + primary + ":" + primaryPort);
	System.out.println("Backup: " + backup + ":" + backupPort);
	
	// Cho phép kết nối lại sau khi close()
	manuallyClosed = false;
	connected = false;
	
	new Thread(() -> {
   while(!connected && !manuallyClosed){
    String[][] endpoints={{primary,String.valueOf(primaryPort)},{backup,String.valueOf(backupPort)}};
    for(String[] endpoint:endpoints){
     if(connected)break;
     try{
      Registry registry=LocateRegistry.getRegistry(endpoint[0],Integer.parseInt(endpoint[1]));
      RestaurantRemote candidate=(RestaurantRemote)registry.lookup("RestaurantService");
      callback=new CallbackImpl(onMessage);
      clientId=candidate.register(username,role,callback);remote=candidate;connected=true;
      onState.accept("Đã kết nối RMI • "+endpoint[0]+":"+endpoint[1]+" • "+candidate.nodeId());
      candidate.send(clientId,new Message(Message.Type.REQUEST_SNAPSHOT,role,0,""));
      while(connected && !manuallyClosed){candidate.heartbeat(clientId);Thread.sleep(5000);}
      if(manuallyClosed)return;
     } catch(Exception e){
    	    connected = false;
    	    remote = null;

    	    System.out.println("===== RMI CONNECTION ERROR =====");
    	    System.out.println("Server: " + endpoint[0] + ":" + endpoint[1]);
    	    e.printStackTrace();

    	    onState.accept("RMI " + endpoint[0] + ":" + endpoint[1]
    	        + " không khả dụng; đang chuyển/failover...");
    	}
    }
    if(!connected){try{Thread.sleep(3000);}catch(InterruptedException e){Thread.currentThread().interrupt();break;}}
   }
  },"RMI-FAILOVER-"+role).start();
 }
 public synchronized void send(Message m){try{if(!connected||remote==null)throw new RemoteException("Chưa kết nối");remote.send(clientId,m);}catch(Exception e){onState.accept("Gửi thất bại: "+e.getMessage());connected=false;}}
 public void close(){manuallyClosed=true;connected=false;try{if(remote!=null&&clientId!=null)remote.disconnect(clientId);}catch(Exception ignored){} try{if(callback!=null)UnicastRemoteObject.unexportObject((java.rmi.Remote)callback,true);}catch(Exception ignored){}}
}
