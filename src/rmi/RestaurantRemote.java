package rmi;
import java.rmi.Remote; import java.rmi.RemoteException; import java.util.List; import model.Message;
public interface RestaurantRemote extends Remote {
 String register(String username,String role,ClientCallback callback) throws RemoteException;
 void send(String clientId,Message message) throws RemoteException;
 void heartbeat(String clientId) throws RemoteException;
 void disconnect(String clientId) throws RemoteException;
 List<ClientInfo> clients() throws RemoteException;
 String nodeId() throws RemoteException;
}
