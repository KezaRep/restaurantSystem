# Restaurant System – Java RMI / 2 nodes / local database

## Architecture and consistency
- Client applications call `RestaurantRemote` through Java RMI; the old TCP `NetworkClient` transport has been replaced.
- Start two independent RMI server JVMs: node A on 1099 and node B on 1100. Both connect to the **same local MySQL database**. This is shared-database consistency: writes from either server are immediately visible to the other through MySQL; there is no asynchronous database-copy/replication process or conflict-resolution layer.
- Client failover: configure the first endpoint and backup endpoint in `NetworkClient.connect(primary, primaryPort, backup, backupPort)`. The current BaseFrame uses localhost:1099; for a client on another machine set the reachable server IP. If you want automatic backup selection in the UI, configure the two endpoints in the overload call.
- Mock payment: cashier confirmation is recorded with method `MOCK`; no real payment gateway or money transfer is invoked.

## Prerequisites
Java 21+, local MySQL 8+, and MySQL Connector/J JAR. Add the connector JAR to the Eclipse project's classpath. The original project used an absolute Windows JAR path; replace it with the actual JAR path on your machine.

## Database
1. Start MySQL.
2. Create database: `CREATE DATABASE restaurant_db CHARACTER SET utf8mb4;`
3. Import `database/restaurant_schema.sql`; this creates the local tables and seeds 24 menu items plus 30 tables.
4. The RMI service creates the client-tracking and event tables on startup.
5. Set environment variables for each server process:
   - `DB_HOST=localhost`
   - `DB_PORT=3306`
   - `DB_NAME=restaurant_db`
   - `DB_USER=root`
   - `DB_PASSWORD=`

## Start two nodes (two terminals)
Run from the project root after compiling `src` with the MySQL connector on classpath:
```bash
java -cp "bin:lib/mysql-connector-j.jar" server.RmiRestaurantServer 1099 NODE-A
java -cp "bin:lib/mysql-connector-j.jar" server.RmiRestaurantServer 1100 NODE-B
```
On Windows use `;` instead of `:` in the classpath separator.

## Start clients
Run `client.StaffClient`, `client.KitchenClient`, and `client.CashierClient` as before. In the connection dialog enter server hostname/IP and RMI registry port (1099). For a client explicitly configured with backup:
```java
net.connect("SERVER_A_IP", 1099, "SERVER_B_IP", 1100);
```
RMI uses additional dynamically allocated TCP ports for remote objects; allow these ports through the host firewall on trusted LAN/VPN networks. Do not expose RMI unauthenticated to the public internet.

## Client monitor
Run `server.ClientMonitor [host] [registryPort]` to inspect client ID, username, role, IP, hostname, login time, last activity, logout time and ONLINE/OFFLINE state.

## Notes / limitations
- Client sessions are persisted in `client_sessions`; events are recorded in `sync_events`.
- Because both nodes point to one MySQL database, orders and payments are shared bidirectionally at the database level. If the assignment requires two physically separate MySQL instances, a real bidirectional replication design (GTID/binlog or application outbox + idempotent conflict handling) must be deployed; merely running two RMI servers does not replicate two independent databases.
- The supplied ZIP did not contain a database dump. This delivery adds a local schema/seed script inferred from the DAO queries and menu catalog; validate it against any pre-existing local data before importing.
