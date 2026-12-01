package model;
import java.io.Serializable;
public class Message implements Serializable {
 private static final long serialVersionUID=1L;
 public enum Type { REGISTER, CREATE_ORDER, CREATE_ORDER_BATCH, NEW_ORDER_NOTIFY, UPDATE_COOK_STATUS, SERVE_NOTIFY, SERVE_CONFIRM, REQUEST_CHECKOUT, BILL_INFO, CONFIRM_PAYMENT, SNAPSHOT, ERROR, ORDER_ACK, BATCH_ACK, PAYMENT_DONE, REQUEST_SNAPSHOT, REQUEST_TABLES, TABLES, REQUEST_TABLE_DETAIL, TABLE_DETAIL, REQUEST_HISTORY, HISTORY, REQUEST_TRANSFER_TABLE, TRANSFER_TABLE, PING, ADD_ITEM, ORDER_UPDATE, PAYMENT_HISTORY, REQUEST_PAYMENT_HISTORY, CLIENT_LIST, AUTH_OK, ADMIN_REQUEST, ADMIN_RESPONSE, MENU_UPDATE, CHANGE_PASSWORD }
 private Type type; private String senderRole; private int tableNo; private String content;
 public Message(Type t,String r,int n,String c){type=t;senderRole=r;tableNo=n;content=c==null?"":c;}
 public String serialize(){return type.name()+"|"+senderRole+"|"+tableNo+"|"+content.replace("\n","#N#");}
 public static Message deserialize(String line){String[] p=line.split("\\|",4);return new Message(Type.valueOf(p[0]),p[1],Integer.parseInt(p[2]),p.length>3?p[3].replace("#N#","\n"):"");}
 public Type getType(){return type;} public void setType(Type t){type=t;} public String getSenderRole(){return senderRole;} public int getTableNo(){return tableNo;} public String getContent(){return content;}
}
