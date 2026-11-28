package medidortiempos.fragmentado;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Carga, desde la base MySQL de XAMANA, el esquema fragmentado ya
 * aplicado para una tabla: atributo -&gt; (fragmento, sitio, conexión).
 * Misma consulta que la fase 6 propuso en la sección 4.5.c del informe
 * de la fase 5 (confirmada contra el esquema real de xamana.sql):
 * {@code atributo(nom,id_fragmento,id_tabla,pk,multimedia,gridfsBucket,size)},
 * {@code fragmento(id_fragmento,nombre,id_tabla,id_sitio)},
 * {@code sitio(id_sitio,direccion)},
 * {@code sitio_conexion(direccion,puerto,basedatos,gestor,usuario,password)}.
 */
public class EsquemaMySQL {

    private final Map<String, InfoAtributo> porAtributo = new LinkedHashMap<>();
    private String atributoLlave;

    public static EsquemaMySQL cargar(ConfigMedidor cfg) throws SQLException {
        String url = "jdbc:mysql://" + cfg.mysqlHost + ":" + cfg.mysqlPort + "/" + cfg.mysqlBaseDatos
                + "?useSSL=false&allowPublicKeyRetrieval=true";
        EsquemaMySQL esquema = new EsquemaMySQL();
        try (Connection con = DriverManager.getConnection(url, cfg.mysqlUsuario, cfg.mysqlPassword)) {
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
                    if (esPk) {
                        esquema.atributoLlave = nombreAtributo;
                    }
                }
            }
        }
        if (esquema.porAtributo.isEmpty()) {
            throw new IllegalStateException("No hay esquema fragmentado aplicado para id_tabla=" + cfg.idTabla);
        }
        return esquema;
    }

    public InfoAtributo info(String atributo) {
        InfoAtributo info = porAtributo.get(atributo);
        if (info == null) {
            throw new IllegalStateException("El atributo '" + atributo + "' no está en el esquema cargado");
        }
        return info;
    }

    public String atributoLlave() {
        return atributoLlave;
    }
}
