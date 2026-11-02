package database;
import java.sql.*;
public final class DatabaseConnection {
 private static String env(String k,String d){String v=System.getenv(k);return v==null||v.isBlank()?d:v;}
 public static Connection getConnection() throws SQLException {
  String host=env("DB_HOST","localhost"),port=env("DB_PORT","3306"),db=env("DB_NAME","restaurant_db");
  String user=env("DB_USER","root"),password=env("DB_PASSWORD","");
  try{Class.forName("com.mysql.cj.jdbc.Driver");}catch(ClassNotFoundException e){throw new SQLException("Thiếu MySQL Connector/J trong classpath",e);}
  String url="jdbc:mysql://"+host+":"+port+"/"+db+"?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
  return DriverManager.getConnection(url,user,password);
 }
 private DatabaseConnection(){}
}
