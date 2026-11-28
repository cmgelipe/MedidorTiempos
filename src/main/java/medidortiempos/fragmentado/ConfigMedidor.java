package medidortiempos.fragmentado;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bson.Document;

/**
 * Configuración no interactiva del medidor (fase 6, parte 4): toda la
 * entrada viene de un archivo JSON, nunca de {@code Scanner}/stdin.
 */
public class ConfigMedidor {

    public final Path operacionesPath;
    public final String modo; // "centralizado" | "fragmentado"
    public final String sitioLocal; // nombre o IP de esta máquina (compara contra site/ip de cada operación)
    public final String origen; // IP del sitio donde vive la colección centralizada (el "origen" de XAMANA)
    public final String nombreBD; // base de datos Mongo (p.ej. "pancreas_test")
    public final String coleccionOriginal; // p.ej. "instances"
    public final Integer idTabla; // id_tabla en MySQL/XAMANA (requerido en modo fragmentado)
    public final String mysqlHost;
    public final int mysqlPort;
    public final String mysqlUsuario;
    public final String mysqlPassword;
    public final String mysqlBaseDatos;
    public final Path csvSalida;
    public final int repeticiones;

    private ConfigMedidor(Document d) {
        this.operacionesPath = Path.of(d.getString("operacionesPath"));
        this.modo = d.getString("modo");
        this.sitioLocal = d.getString("sitioLocal");
        this.origen = d.containsKey("origen") ? d.getString("origen") : d.getString("sitioLocal");
        this.nombreBD = d.getString("nombreBD");
        this.coleccionOriginal = d.getString("coleccionOriginal");
        this.idTabla = d.containsKey("idTabla") ? ((Number) d.get("idTabla")).intValue() : null;
        Document mysql = (Document) d.get("mysql");
        this.mysqlHost = mysql.getString("host");
        this.mysqlPort = ((Number) mysql.get("port")).intValue();
        this.mysqlUsuario = mysql.getString("usuario");
        this.mysqlPassword = mysql.getString("password");
        this.mysqlBaseDatos = mysql.getString("basedatos");
        this.csvSalida = Path.of(d.getString("csvSalida"));
        this.repeticiones = d.containsKey("repeticiones") ? ((Number) d.get("repeticiones")).intValue() : 30;
    }

    public static ConfigMedidor cargar(Path ruta) throws IOException {
        String texto = Files.readString(ruta, StandardCharsets.UTF_8);
        return new ConfigMedidor(Document.parse(texto));
    }

    public boolean esFragmentado() {
        return "fragmentado".equalsIgnoreCase(modo);
    }
}
