package medidortiempos.fragmentado;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;

/**
 * Lee operations.jsonl (formato de SimulQUERY v5), filtrando solo las
 * operaciones con {@code measure=true} del sitio local (fase 6, parte 4a).
 */
public class LectorOperacionesJsonl {

    public static List<OperacionJsonl> leer(Path ruta, String sitioLocal) throws IOException {
        List<OperacionJsonl> resultado = new ArrayList<>();
        for (String linea : Files.readAllLines(ruta)) {
            if (linea.isBlank()) {
                continue;
            }
            OperacionJsonl op = new OperacionJsonl(Document.parse(linea));
            if (op.measure && op.esDelSitio(sitioLocal)) {
                resultado.add(op);
            }
        }
        return resultado;
    }
}
