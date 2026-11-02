package rmi;
import java.io.Serializable;
public record ClientInfo(String id,String username,String role,String ip,String hostname,
 long loginTime,long lastActivityTime,long logoutTime,String status) implements Serializable {
 private static final long serialVersionUID=1L;
 public ClientInfo withActivity(long t){return new ClientInfo(id,username,role,ip,hostname,loginTime,t,logoutTime,"ONLINE");}
 public ClientInfo offline(long t){return new ClientInfo(id,username,role,ip,hostname,loginTime,lastActivityTime,t,"OFFLINE");}
 public String display(){return username+" | "+role+" | "+ip+" | "+hostname+" | "+status;}
}
