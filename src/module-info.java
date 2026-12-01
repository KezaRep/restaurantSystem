module restaurantSystem {
 requires java.desktop;
 requires java.sql;
 requires java.rmi;
 requires java.prefs;
 exports client; exports dao; exports database; exports model; exports rmi; exports server; exports ui; exports service;
}
