package medidortiempos.fragmentado;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Cachea un MongoClient por cadena de conexión, para no reabrir uno por operación. */
public class Conexiones implements AutoCloseable {

    private final Map<String, MongoClient> clientes = new ConcurrentHashMap<>();

    public MongoDatabase db(SitioConexion sitio) {
        MongoClient c = clientes.computeIfAbsent(sitio.connectionString(), MongoClients::create);
        return c.getDatabase(sitio.basedatos());
    }

    @Override
    public void close() {
        clientes.values().forEach(MongoClient::close);
    }
}
