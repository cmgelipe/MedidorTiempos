package medidortiempos.fragmentado;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;

/**
 * Modo centralizado (fase 6, parte 4, punto 3/"b"): ejecuta find/update
 * tal cual sobre la colección original, filtrando por {@code _id}; si
 * la proyección incluye PixelData, descarga el archivo de GridFS del
 * mismo sitio, dentro del tiempo medido por el llamador.
 */
public class EjecutorCentralizado {

    private final MongoDatabase db;
    private final String coleccion;
    private final String gridfsBucket;

    public EjecutorCentralizado(MongoDatabase db, String coleccion, String gridfsBucket) {
        this.db = db;
        this.coleccion = coleccion;
        this.gridfsBucket = gridfsBucket;
    }

    public ResultadoOperacion ejecutar(OperacionJsonl op) {
        MongoCollection<Document> col = db.getCollection(coleccion);
        if ("find".equals(op.type)) {
            Document doc = col.find(op.filter).projection(op.projection).first();
            byte[] imagen = null;
            if (doc != null && op.atributosRelevantes().contains("PixelData") && doc.get("PixelData") != null) {
                imagen = DescargaGridFS.descargar(db, gridfsBucket, doc.get("PixelData"));
            }
            return new ResultadoOperacion(doc, imagen);
        } else if ("update".equals(op.type)) {
            col.updateOne(op.filter, op.update);
            return ResultadoOperacion.vacio();
        }
        throw new IllegalArgumentException("Tipo de operación no soportado en modo centralizado: " + op.type);
    }
}
