package medidortiempos.fragmentado;

/** Dónde vive un atributo del esquema fragmentado aplicado. */
public record InfoAtributo(String atributo, String fragmento, boolean multimedia, String gridfsBucket,
        SitioConexion conexion) {
}
