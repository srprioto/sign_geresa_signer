package pe.gob.geresacusco.firmador;

import org.docx4j.Docx4J;
import org.docx4j.openpackaging.exceptions.Docx4JException;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/**
 * Convierte documentos Word (.docx) a PDF usando docx4j — Java puro, sin
 * depender de ningún programa externo instalado.
 */
public class WordToPdfService {

    public byte[] convertirDocxAPdf(byte[] docxBytes) throws Docx4JException {
        WordprocessingMLPackage paquete =
                WordprocessingMLPackage.load(new ByteArrayInputStream(docxBytes));

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Docx4J.toPDF(paquete, salida);
        return salida.toByteArray();
    }
}
