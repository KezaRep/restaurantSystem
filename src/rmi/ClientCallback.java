package rmi;
import java.rmi.Remote; import java.rmi.RemoteException; import model.Message;
public interface ClientCallback extends Remote { void onMessage(Message message) throws RemoteException; }
