package medidortiempos.fragmentado;

import java.nio.file.Path;

/**
 * Fase 8, parte 0.7: exporta solo las conexiones de {@code sitio_conexion}
 * (mismo formato que {@link ExportarEsquemaCLI}, con {@code "atributos": []})
 * para que el modo centralizado de un sitio remoto (p.ej. la Ryzen) resuelva
 * su conexión sin abrir el MySQL de XAMANA a la red. Se corre en la máquina
 * que sí tiene acceso directo a esa base (la i9), con un config.json que
 * tenga "mysql" (no hace falta "idTabla").
 *
 * Uso: java -cp ... medidortiempos.fragmentado.ExportarConexionesCLI config.json ruta-salida.json
 */
public class ExportarConexionesCLI {

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Uso: ExportarConexionesCLI <config.json> <ruta-salida.json>");
            System.exit(1);
        }
        ConfigMedidor cfg = ConfigMedidor.cargar(Path.of(args[0]));
        Path destino = Path.of(args[1]);
        EsquemaMySQL.exportarConexiones(cfg, destino);
        System.out.println("Conexiones exportadas a " + destino);
    }
}
