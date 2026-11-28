package medidortiempos.fragmentado;

import com.mongodb.client.MongoDatabase;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;

/**
 * Punto de entrada no interactivo del medidor (fase 6, parte 4). Toda
 * la entrada viene de un archivo de configuración JSON (ver
 * {@link ConfigMedidor}): ruta de operations.jsonl, modo
 * (centralizado|fragmentado), sitio local, datos de conexión MySQL de
 * XAMANA y ruta del CSV de salida.
 *
 * Uso: java -cp ... medidortiempos.fragmentado.MedidorTiemposCLI config.json
 */
public class MedidorTiemposCLI {

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Uso: MedidorTiemposCLI <config.json>");
            System.exit(1);
        }
        ConfigMedidor cfg = ConfigMedidor.cargar(Path.of(args[0]));
        List<OperacionJsonl> operaciones = LectorOperacionesJsonl.leer(cfg.operacionesPath, cfg.sitioLocal);
        System.out.println("Operaciones medibles (measure=true) del sitio " + cfg.sitioLocal + ": " + operaciones.size());

        try (Conexiones conexiones = new Conexiones(); RegistroCsv csv = new RegistroCsv(cfg.csvSalida)) {
            Object ejecutorHandle;
            if (cfg.esFragmentado()) {
                EsquemaMySQL esquema = cfg.usaArchivoEsquema()
                        ? EsquemaMySQL.cargarDesdeArchivo(cfg.esquemaArchivo)
                        : EsquemaMySQL.cargar(cfg);
                ejecutorHandle = new EjecutorFragmentado(esquema, conexiones);
            } else {
                // Centralizado = una sola copia de los datos, en el sitio
                // origen; un sitio remoto (sitioLocal != origen) cruza la
                // red para llegar a ella, igual que cruzaría para llegar a
                // cualquier fragmento remoto en el modo fragmentado.
                // Fase 7, parte 3: con esquemaArchivo, la conexión del
                // origen también sale de ese archivo (nunca de MySQL
                // remoto).
                SitioConexion origenConexion = cfg.usaArchivoEsquema()
                        ? EsquemaMySQL.cargarDesdeArchivo(cfg.esquemaArchivo).sitioConexion(cfg.origen)
                        : sitioConexion(cfg, cfg.origen);
                MongoDatabase db = conexiones.db(origenConexion);
                ejecutorHandle = new EjecutorCentralizado(db, cfg.coleccionOriginal, "fs");
            }

            // Repetición 0: calentamiento, se ejecuta y se descarta (no entra al CSV).
            ejecutarRepeticion(ejecutorHandle, operaciones, 0, cfg, null);

            for (int rep = 1; rep <= cfg.repeticiones; rep++) {
                ejecutarRepeticion(ejecutorHandle, operaciones, rep, cfg, csv);
            }
        }
        System.out.println("CSV escrito en " + cfg.csvSalida);
    }

    private static void ejecutarRepeticion(Object ejecutor, List<OperacionJsonl> operaciones, int rep,
            ConfigMedidor cfg, RegistroCsv csv) throws Exception {
        long totalNs = 0;
        for (OperacionJsonl op : operaciones) {
            long t0 = System.nanoTime();
            if (ejecutor instanceof EjecutorCentralizado ec) {
                ec.ejecutar(op);
            } else {
                ((EjecutorFragmentado) ejecutor).ejecutar(op);
            }
            long ns = System.nanoTime() - t0;
            totalNs += ns;
            if (csv != null) {
                csv.fila(cfg.modo, cfg.sitioLocal, rep, op.seq, op.type, ns);
            }
        }
        if (csv != null) {
            csv.filaTotal(cfg.modo, cfg.sitioLocal, rep, totalNs);
        }
    }

    private static SitioConexion sitioConexion(ConfigMedidor cfg, String direccion) throws Exception {
        String url = "jdbc:mysql://" + cfg.mysqlHost + ":" + cfg.mysqlPort + "/" + cfg.mysqlBaseDatos
                + "?useSSL=false&allowPublicKeyRetrieval=true";
        try (Connection con = DriverManager.getConnection(url, cfg.mysqlUsuario, cfg.mysqlPassword);
                PreparedStatement st = con.prepareStatement("SELECT direccion, puerto, basedatos, usuario, password "
                        + "FROM sitio_conexion WHERE direccion=? AND basedatos=?")) {
            st.setString(1, direccion);
            st.setString(2, cfg.nombreBD);
            ResultSet rs = st.executeQuery();
            if (rs.next()) {
                return new SitioConexion(rs.getString("direccion"), rs.getInt("puerto"), rs.getString("basedatos"),
                        rs.getString("usuario"), rs.getString("password"));
            }
        }
        throw new IllegalStateException("No hay fila en sitio_conexion para " + direccion + "/" + cfg.nombreBD);
    }
}
