package medidortiempos.fragmentado;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.gridfs.GridFSBucket;
import com.mongodb.client.gridfs.GridFSBuckets;
import java.io.ByteArrayOutputStream;
import org.bson.types.ObjectId;

/**
 * Descarga un archivo de GridFS. El llamador debe invocar
 * {@link #descargar} DENTRO del bloque cronometrado (fase 6, parte 4,
 * punto "d"): esta clase no mide nada por sí misma.
 */
public class DescargaGridFS {

    public static byte[] descargar(MongoDatabase db, String bucket, Object idArchivo) {
        GridFSBucket gridFSBucket = GridFSBuckets.create(db, bucket == null ? "fs" : bucket);
        ObjectId id = idArchivo instanceof ObjectId ? (ObjectId) idArchivo : new ObjectId(idArchivo.toString());
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        gridFSBucket.downloadToStream(id, salida);
        return salida.toByteArray();
    }
}
