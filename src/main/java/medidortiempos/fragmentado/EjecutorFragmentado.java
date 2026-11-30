package medidortiempos.fragmentado;

import com.mongodb.client.model.Projections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.conversions.Bson;

/**
 * Modo fragmentado (fase 6, parte 4, puntos 3/"c" y "d"): resuelve,
 * para los atributos de la proyección o del $set, en qué
 * fragmento/sitio vive cada uno (esquema cargado de MySQL), ejecuta
 * ahí {@code find({_id}, {esos atributos})} o
 * {@code updateOne({_id}, {$set: esos atributos})}, y fusiona los
 * resultados por {@code _id}. Si la proyección incluye PixelData,
 * descarga el archivo de GridFS del sitio de SU fragmento, dentro del
 * tiempo medido por el llamador.
 */
public class EjecutorFragmentado {

    private final EsquemaMySQL esquema;
    private final Conexiones conexiones;

    public EjecutorFragmentado(EsquemaMySQL esquema, Conexiones conexiones) {
        this.esquema = esquema;
        this.conexiones = conexiones;
    }

    public ResultadoOperacion ejecutar(OperacionJsonl op) {
        if ("find".equals(op.type)) {
            return find(op);
        } else if ("update".equals(op.type)) {
            update(op);
            return ResultadoOperacion.vacio();
        }
        throw new IllegalArgumentException("Tipo de operación no soportado en modo fragmentado: " + op.type);
    }

    private ResultadoOperacion find(OperacionJsonl op) {
        Object idFiltro = op.idFiltro();
        Map<String, List<String>> porFragmento = agruparPorFragmento(op.atributosRelevantes());

        Document fusionado = new Document("_id", idFiltro);
        byte[] imagen = null;
        for (Map.Entry<String, List<String>> entrada : porFragmento.entrySet()) {
            List<String> atributos = entrada.getValue();
            InfoAtributo cualquiera = esquema.info(atributos.get(0));
            Bson proyeccion = Projections.include(atributos);
            Document doc = conexiones.db(cualquiera.conexion()).getCollection(cualquiera.fragmento())
                    .find(new Document("_id", idFiltro)).projection(proyeccion).first();
            if (doc == null) {
                continue;
            }
            for (String a : atributos) {
                if (doc.containsKey(a)) {
                    fusionado.put(a, doc.get(a));
                }
            }
            if (atributos.contains("PixelData") && doc.get("PixelData") != null) {
                imagen = DescargaGridFS.descargar(conexiones.db(cualquiera.conexion()), cualquiera.gridfsBucket(),
                        doc.get("PixelData"));
            }
        }
        return new ResultadoOperacion(fusionado, imagen);
    }

    private void update(OperacionJsonl op) {
        Object idFiltro = op.idFiltro();
        Document setCompleto = (Document) op.update.get("$set");
        Map<String, List<String>> porFragmento = agruparPorFragmento(op.atributosRelevantes());

        for (Map.Entry<String, List<String>> entrada : porFragmento.entrySet()) {
            List<String> atributos = entrada.getValue();
            InfoAtributo cualquiera = esquema.info(atributos.get(0));
            Document subconjunto = new Document();
            for (String a : atributos) {
                subconjunto.put(a, setCompleto.get(a));
            }
            conexiones.db(cualquiera.conexion()).getCollection(cualquiera.fragmento())
                    .updateOne(new Document("_id", idFiltro), new Document("$set", subconjunto));
        }
    }

    /** Agrupa atributos por fragmento (nombre de fragmento, único por atributo). */
    private Map<String, List<String>> agruparPorFragmento(List<String> atributos) {
        Map<String, List<String>> porFragmento = new LinkedHashMap<>();
        for (String a : atributos) {
            String fragmento = esquema.info(a).fragmento();
            porFragmento.computeIfAbsent(fragmento, k -> new java.util.ArrayList<>()).add(a);
        }
        return porFragmento;
    }
}
