package medidortiempos.fragmentado;

import java.nio.file.Path;

/**
 * Fase 7, parte 3: exporta el esquema fragmentado aplicado (leído de la
 * base MySQL de XAMANA) a un archivo JSON, para que la máquina remota
 * (p.ej. la Ryzen) pueda correr el medidor en modo fragmentado sin abrir
 * ese MySQL a la red. Se corre en la máquina que sí tiene acceso directo a
 * esa base (la i9), con el mismo config.json que usaría el modo fragmentado
 * con MySQL directo (necesita "mysql" e "idTabla").
 *
 * Uso: java -cp ... medidortiempos.fragmentado.ExportarEsquemaCLI config.json ruta-salida.json
 */
public class ExportarEsquemaCLI {

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Uso: ExportarEsquemaCLI <config.json> <ruta-salida.json>");
            System.exit(1);
        }
        ConfigMedidor cfg = ConfigMedidor.cargar(Path.of(args[0]));
        if (cfg.idTabla == null) {
            System.err.println("La config necesita \"idTabla\" para exportar el esquema.");
            System.exit(1);
        }
        Path destino = Path.of(args[1]);
        EsquemaMySQL.exportarJSON(cfg, destino);
        System.out.println("Esquema exportado a " + destino);
    }
}
