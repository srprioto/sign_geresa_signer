package pe.gob.geresacusco.conversor;

import org.docx4j.Docx4J;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * Punto de entrada único del módulo conversor. signer la invoca por
 * reflexión (ver ConversorBridge en el módulo signer), cargando este
 * jar en un ClassLoader aislado — así sus dependencias (incluida su
 * propia versión de Apache PDFBox y de Xalan) nunca tocan las que usa
 * el firmador para firmar/verificar.
 */
public final class ConversorApi {

    private static final Path CARPETA_TEMPORAL = Paths.get("temp");

    private ConversorApi() {
    }

    /**
     * Convierte un documento Word (.docx) a PDF. El resultado se
     * escribe primero a un archivo temporal local y recién cuando esa
     * conversión terminó se leen sus bytes de vuelta; el archivo se
     * borra después (es un paso intermedio, no algo que deba quedar).
     */
    public static byte[] convertir(byte[] docxBytes) throws Exception {
        Files.createDirectories(CARPETA_TEMPORAL);
        Path archivoTemporal = CARPETA_TEMPORAL.resolve(UUID.randomUUID() + ".pdf");

        try {
            WordprocessingMLPackage paquete =
                    WordprocessingMLPackage.load(new ByteArrayInputStream(docxBytes));

            try (var salida = Files.newOutputStream(archivoTemporal)) {
                Docx4J.toPDF(paquete, salida);
            }

            return Files.readAllBytes(archivoTemporal);
        } finally {
            try {
                Files.deleteIfExists(archivoTemporal);
            } catch (Exception ignorado) {
                // No es crítico si falla el borrado del temporal.
            }
        }
    }
}
