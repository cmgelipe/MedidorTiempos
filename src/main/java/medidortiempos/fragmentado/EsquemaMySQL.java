package medidortiempos.fragmentado;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;

/**
 * Carga el esquema fragmentado ya aplicado para una tabla: atributo -&gt;
 * (fragmento, sitio, conexión). Dos orígenes posibles (fase 7, parte 3):
 * directo desde la base MySQL de XAMANA ({@link #cargar}, requiere que la
 * máquina que corre el medidor pueda llegar a esa base por red), o desde un
 * archivo JSON exportado antes con {@link #exportarJSON} ({@link
 * #cargarDesdeArchivo}, para no abrir el MySQL de un sitio a la red desde
 * otro). Misma consulta que la fase 6 propuso en la sección 4.5.c del
 * informe de la fase 5 (confirmada contra el esquema real de xamana.sql):
 * {@code atributo(nom,id_fragmento,id_tabla,pk,multimedia,gridfsBucket,size)},
 * {@code fragmento(id_fragmento,nombre,id_tabla,id_sitio)},
 * {@code sitio(id_sitio,direccion)},
 * {@code sitio_conexion(direccion,puerto,basedatos,gestor,usuario,password)}.
 */
public class EsquemaMySQL {

    private final Map<String, InfoAtributo> porAtributo = new LinkedHashMap<>();
    private final Map<String, SitioConexion> sitios = new LinkedHashMap<>();
    private String atributoLlave;

    public static EsquemaMySQL cargar(ConfigMedidor cfg) throws SQLException {
        EsquemaMySQL esquema = new EsquemaMySQL();
        try (Connection con = conectar(cfg)) {
            cargarAtributos(con, cfg, esquema);
            cargarSitios(con, cfg, esquema);
        }
        if (esquema.porAtributo.isEmpty()) {
            throw new IllegalStateException("No hay esquema fragmentado aplicado para id_tabla=" + cfg.idTabla);
        }
        return esquema;
    }

    /**
     * Exporta a {@code destino} (JSON) lo mismo que {@link #cargar} lee de
     * MySQL: para cada atributo, su fragmento y el sitio (con los datos de
     * conexión de ESE sitio), y además la conexión de todos los sitios
     * configurados para {@code cfg.nombreBD} en {@code sitio_conexion}
     * (incluido el origen, aunque no tenga fragmentos propios, porque el
     * modo centralizado también necesita esa conexión). Se corre en la
     * máquina que sí puede llegar al MySQL de XAMANA (la i9); el archivo
     * resultante es lo único que necesita la máquina remota.
     */
    public static void exportarJSON(ConfigMedidor cfg, Path destino) throws SQLException, IOException {
        EsquemaMySQL esquema = cargar(cfg);
        Document raiz = new Document();
        raiz.put("idTabla", cfg.idTabla);
        raiz.put("atributoLlave", esquema.atributoLlave);
        List<Document> atributos = new ArrayList<>();
        for (InfoAtributo info : esquema.porAtributo.values()) {
            Document d = new Document();
            d.put("nombre", info.atributo());
            d.put("fragmento", info.fragmento());
            d.put("multimedia", info.multimedia());
            d.put("gridfsBucket", info.gridfsBucket());
            d.put("sitio", info.conexion().direccion());
            atributos.add(d);
        }
        raiz.put("atributos", atributos);
        Document sitiosDoc = new Document();
        for (Map.Entry<String, SitioConexion> e : esquema.sitios.entrySet()) {
            SitioConexion s = e.getValue();
            Document sd = new Document();
            sd.put("puerto", s.puerto());
            sd.put("basedatos", s.basedatos());
            sd.put("usuario", s.usuario());
            sd.put("password", s.password());
            sitiosDoc.put(e.getKey(), sd);
        }
        raiz.put("sitios", sitiosDoc);
        if (destino.getParent() != null) {
            Files.createDirectories(destino.getParent());
        }
        Files.writeString(destino, raiz.toJson(), StandardCharsets.UTF_8);
    }

    /**
     * Fase 8, parte 0.7: exporta SOLO las conexiones de {@code sitio_conexion}
     * para {@code cfg.nombreBD} (mismo formato que {@link #exportarJSON},
     * con {@code "atributos": []}), para que el modo centralizado de un
     * sitio remoto (p.ej. la Ryzen) resuelva su {@code sitioConexion} sin
     * abrir a la red el MySQL de XAMANA. Se corre en la máquina que sí
     * puede llegar a ese MySQL (la i9).
     */
    public static void exportarConexiones(ConfigMedidor cfg, Path destino) throws SQLException, IOException {
        EsquemaMySQL esquema = new EsquemaMySQL();
        try (Connection con = conectar(cfg)) {
            cargarSitios(con, cfg, esquema);
        }
        if (esquema.sitios.isEmpty()) {
            throw new IllegalStateException("No hay filas en sitio_conexion para " + cfg.nombreBD);
        }
        Document raiz = new Document();
        raiz.put("idTabla", (Integer) null);
        raiz.put("atributoLlave", (String) null);
        raiz.put("atributos", new ArrayList<Document>());
        Document sitiosDoc = new Document();
        for (Map.Entry<String, SitioConexion> e : esquema.sitios.entrySet()) {
            SitioConexion s = e.getValue();
            Document sd = new Document();
            sd.put("puerto", s.puerto());
            sd.put("basedatos", s.basedatos());
            sd.put("usuario", s.usuario());
            sd.put("password", s.password());
            sitiosDoc.put(e.getKey(), sd);
        }
        raiz.put("sitios", sitiosDoc);
        if (destino.getParent() != null) {
            Files.createDirectories(destino.getParent());
        }
        Files.writeString(destino, raiz.toJson(), StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    public static EsquemaMySQL cargarDesdeArchivo(Path ruta) throws IOException {
        Document raiz = Document.parse(Files.readString(ruta, StandardCharsets.UTF_8));
        EsquemaMySQL esquema = new EsquemaMySQL();
        esquema.atributoLlave = raiz.getString("atributoLlave");

        Document sitiosDoc = (Document) raiz.get("sitios");
        for (String direccion : sitiosDoc.keySet()) {
            Document sd = (Document) sitiosDoc.get(direccion);
            esquema.sitios.put(direccion, new SitioConexion(direccion, ((Number) sd.get("puerto")).intValue(),
                    sd.getString("basedatos"), sd.getString("usuario"), sd.getString("password")));
        }

        List<Document> atributos = (List<Document>) raiz.get("atributos");
        if (atributos == null) {
            atributos = List.of();
        }
        for (Document d : atributos) {
            String direccion = d.getString("sitio");
            SitioConexion conexion = esquema.sitios.get(direccion);
            if (conexion == null) {
                throw new IllegalStateException("El sitio '" + direccion + "' del atributo '"
                        + d.getString("nombre") + "' no está en \"sitios\" del archivo " + ruta);
            }
            InfoAtributo info = new InfoAtributo(d.getString("nombre"), d.getString("fragmento"),
                    Boolean.TRUE.equals(d.getBoolean("multimedia")), d.getString("gridfsBucket"), conexion);
            esquema.porAtributo.put(info.atributo(), info);
        }
        if (esquema.sitios.isEmpty()) {
            throw new IllegalStateException("El archivo de esquema " + ruta + " no tiene \"sitios\"");
        }
        // "atributos" puede venir vacío (fase 8, parte 0.7): un archivo de
        // solo conexiones, para que el modo centralizado remoto resuelva
        // sitioConexion() sin necesitar el esquema fragmentado completo.
        return esquema;
    }

    private static Connection conectar(ConfigMedidor cfg) throws SQLException {
        String url = "jdbc:mysql://" + cfg.mysqlHost + ":" + cfg.mysqlPort + "/" + cfg.mysqlBaseDatos
                + "?useSSL=false&allowPublicKeyRetrieval=true";
        return DriverManager.getConnection(url, cfg.mysqlUsuario, cfg.mysqlPassword);
    }

    private static void cargarAtributos(Connection con, ConfigMedidor cfg, EsquemaMySQL esquema) throws SQLException {
        String sql = "SELECT a.nom, a.pk, a.multimedia, a.gridfsBucket, f.nombre AS fragmento, "
                + "s.direccion, sc.puerto, sc.basedatos, sc.usuario, sc.password "
                + "FROM atributo a "
                + "JOIN fragmento f ON a.id_fragmento = f.id_fragmento "
                + "JOIN sitio s ON f.id_sitio = s.id_sitio "
                + "JOIN sitio_conexion sc ON sc.direccion = s.direccion AND sc.basedatos = ? "
                + "WHERE f.id_tabla = ?";
        try (PreparedStatement st = con.prepareStatement(sql)) {
            st.setString(1, cfg.nombreBD);
            st.setInt(2, cfg.idTabla);
            ResultSet rs = st.executeQuery();
            while (rs.next()) {
                String nombreAtributo = rs.getString("nom");
                boolean esPk = rs.getBoolean("pk");
                boolean esMultimedia = rs.getBoolean("multimedia");
                SitioConexion conexion = new SitioConexion(rs.getString("direccion"), rs.getInt("puerto"),
                        rs.getString("basedatos"), rs.getString("usuario"), rs.getString("password"));
                InfoAtributo info = new InfoAtributo(nombreAtributo, rs.getString("fragmento"), esMultimedia,
                        rs.getString("gridfsBucket"), conexion);
                esquema.porAtributo.put(nombreAtributo, info);
                esquema.sitios.put(conexion.direccion(), conexion);
                if (esPk) {
                    esquema.atributoLlave = nombreAtributo;
                }
            }
        }
    }

    /**
     * Fase 7, parte 3: además de los sitios que ya aparecieron por tener
     * algún fragmento (cargarAtributos), agrega cualquier otro sitio
     * configurado en {@code sitio_conexion} para la misma base Mongo —
     * típicamente el origen, cuando todos sus atributos quedaron
     * reasignados a otros sitios y por eso no apareció en el JOIN de
     * arriba. El modo centralizado del medidor necesita esa conexión
     * aunque el origen no tenga ningún fragmento propio.
     */
    private static void cargarSitios(Connection con, ConfigMedidor cfg, EsquemaMySQL esquema) throws SQLException {
        String sql = "SELECT direccion, puerto, basedatos, usuario, password FROM sitio_conexion WHERE basedatos = ?";
        try (PreparedStatement st = con.prepareStatement(sql)) {
            st.setString(1, cfg.nombreBD);
            ResultSet rs = st.executeQuery();
            while (rs.next()) {
                String direccion = rs.getString("direccion");
                esquema.sitios.putIfAbsent(direccion, new SitioConexion(direccion, rs.getInt("puerto"),
                        rs.getString("basedatos"), rs.getString("usuario"), rs.getString("password")));
            }
        }
    }

    public InfoAtributo info(String atributo) {
        InfoAtributo info = porAtributo.get(atributo);
        if (info == null) {
            throw new IllegalStateException("El atributo '" + atributo + "' no está en el esquema cargado");
        }
        return info;
    }

    public SitioConexion sitioConexion(String direccion) {
        SitioConexion s = sitios.get(direccion);
        if (s == null) {
            throw new IllegalStateException("No hay conexión conocida para el sitio '" + direccion + "'");
        }
        return s;
    }

    public String atributoLlave() {
        return atributoLlave;
    }
}
