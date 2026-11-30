package medidortiempos.fragmentado;

/**
 * Una fila de {@code sitio_conexion} de la base MySQL de XAMANA:
 * dirección, puerto, base de datos Mongo y credenciales de ese sitio.
 * Usuario/contraseña vacíos significan sin autenticación (fase 6,
 * parte 4, punto 3). No se encontró ningún mecanismo de cifrado de
 * contraseñas en el código de XAMANA (se buscó explícitamente; todas
 * las contraseñas que hoy guarda esa tabla están vacías), así que esta
 * clase usa el valor de la columna tal cual, sin descifrar nada.
 */
public record SitioConexion(String direccion, int puerto, String basedatos, String usuario, String password) {

    public boolean tieneAutenticacion() {
        return usuario != null && !usuario.isBlank();
    }

    public String connectionString() {
        if (tieneAutenticacion()) {
            return "mongodb://" + usuario + ":" + password + "@" + direccion + ":" + puerto + "/" + basedatos;
        }
        return "mongodb://" + direccion + ":" + puerto + "/" + basedatos;
    }
}
