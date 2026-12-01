package dao;

import database.DatabaseConnection;

import java.sql.*;
import java.util.*;

public class TableDAO {
    public record TableInfo(int id,String name,String status) {}

    public List<TableInfo> findAll() throws SQLException {
        List<TableInfo> out=new ArrayList<>();
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement q=c.prepareStatement("SELECT table_id,table_name,status FROM restaurant_tables ORDER BY table_id");ResultSet r=q.executeQuery()){
            while(r.next())out.add(new TableInfo(r.getInt(1),r.getString(2),r.getString(3)));
        }
        return out;
    }

    public String wire() throws SQLException {
        StringBuilder b=new StringBuilder();for(TableInfo t:findAll())b.append(t.id()).append('\t').append(model.Protocol.encode(t.name())).append('\t').append(t.status()).append('\n');return b.toString();
    }

    public void seedTables() throws SQLException {
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement s = c.prepareStatement(
                     "INSERT IGNORE INTO restaurant_tables(table_id, table_name, status) " +
                     "VALUES(?,?,'AVAILABLE')")) {

            for (int i = 1; i <= 30; i++) {
                s.setInt(1, i);
                s.setString(2, "Bàn " + i);
                s.addBatch();
            }
            s.executeBatch();
        }
    }
}
