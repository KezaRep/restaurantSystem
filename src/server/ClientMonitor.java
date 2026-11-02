package server;
import rmi.*; import java.rmi.registry.*; import javax.swing.*; import javax.swing.table.DefaultTableModel; import java.awt.*; import java.text.SimpleDateFormat; import java.util.*;
/** Small operations console for inspecting client connection lifecycle on one RMI node. */
public class ClientMonitor extends JFrame {
 private final String host; private final int port; private final DefaultTableModel model=new DefaultTableModel(new String[]{"Client ID","Tên","Vai trò","IP","Hostname","Vào lúc","Hoạt động cuối","Ra lúc","Trạng thái"},0);
 public ClientMonitor(String h,int p){super("Restaurant • Client Monitor");host=h;port=p;setSize(1150,520);setLocationRelativeTo(null);JTable t=new JTable(model);add(new JScrollPane(t),BorderLayout.CENTER);JButton refresh=new JButton("Làm mới");refresh.addActionListener(e->load());add(refresh,BorderLayout.SOUTH);load();}
 private String time(long v){return v==0?"—":new SimpleDateFormat("dd/MM/yyyy HH:mm:ss").format(new Date(v));}
 private void load(){new SwingWorker<java.util.List<ClientInfo>,Void>(){protected java.util.List<ClientInfo> doInBackground()throws Exception{return ((RestaurantRemote)LocateRegistry.getRegistry(host,port).lookup("RestaurantService")).clients();}protected void done(){try{model.setRowCount(0);for(ClientInfo c:get())model.addRow(new Object[]{c.id(),c.username(),c.role(),c.ip(),c.hostname(),time(c.loginTime()),time(c.lastActivityTime()),time(c.logoutTime()),c.status()});}catch(Exception e){JOptionPane.showMessageDialog(ClientMonitor.this,e.getMessage());}}}.execute();}
 public static void main(String[]a){SwingUtilities.invokeLater(()->new ClientMonitor(a.length>0?a[0]:"localhost",a.length>1?Integer.parseInt(a[1]):1099).setVisible(true));}
}
