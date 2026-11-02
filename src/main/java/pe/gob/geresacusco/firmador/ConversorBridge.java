package pe.gob.geresacusco.firmador;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;

/**
 * Puente hacia el módulo "conversor" (Word -> PDF). Su jar vive junto
 * a este (se copia ahí durante el build, ver pom.xml), con sus propias
 * dependencias — incluida una versión de Apache PDFBox y de Xalan
 * distinta a la que usa DSS para firmar/verificar.
 *
 * Se carga en su propio {@link URLClassLoader}, aislado del resto de
 * la aplicación, así sus clases nunca chocan con las que ya usa el
 * firmador. No se toca ni se depende de nada de SignerService,
 * VerifierService ni del paquete dnie/ para esto.
 */
final class ConversorBridge {

    private static final String NOMBRE_JAR = "firmador-conversor.jar";
    private static final String CLASE_CONVERSOR = "pe.gob.geresacusco.conversor.ConversorApi";

    private ConversorBridge() {
    }

    static byte[] convertirDocxAPdf(byte[] docxBytes) throws Exception {
        File jarConversor = localizarJarConversor();

        URLClassLoader classLoaderAislado = new URLClassLoader(
                new URL[]{jarConversor.toURI().toURL()},
                ClassLoader.getPlatformClassLoader());

        // CLAVE: java.util.ServiceLoader (el mecanismo que usa
        // internamente docx4j/JAXP para descubrir el TransformerFactory
        // de Xalan a través de META-INF/services) busca usando el
        // "thread context classloader" del hilo actual, NO el
        // classloader donde vive la clase que hace la llamada. Sin
        // esto, aunque el registro de servicio esté perfecto dentro del
        // jar del conversor, nunca se encuentra — y Java cae de vuelta
        // al motor XSLT interno del JDK (el que tiene el bug).
        //
        // Se guarda el classloader original para restaurarlo después:
        // este método corre en un hilo del pool de Javalin, que se
        // reutiliza entre pedidos, así que no debe quedar "contaminado"
        // con el classloader aislado para siempre.
        Thread hiloActual = Thread.currentThread();
        ClassLoader classLoaderOriginal = hiloActual.getContextClassLoader();
        hiloActual.setContextClassLoader(classLoaderAislado);

        try {
            Class<?> clase = Class.forName(CLASE_CONVERSOR, true, classLoaderAislado);
            Method metodo = clase.getMethod("convertir", byte[].class);
            return (byte[]) metodo.invoke(null, (Object) docxBytes);
        } finally {
            hiloActual.setContextClassLoader(classLoaderOriginal);
        }
    }

    private static File localizarJarConversor() throws Exception {
        File jarPropio = new File(
                ConversorBridge.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        File carpetaBase = jarPropio.isDirectory() ? jarPropio : jarPropio.getParentFile();
        File jar = new File(carpetaBase, NOMBRE_JAR);
        if (!jar.exists()) {
            throw new IllegalStateException(
                    "No se encontró " + NOMBRE_JAR + " junto a firmador-signer.jar. "
                            + "Debería haberse copiado ahí automáticamente al compilar "
                            + "(revisa el paso 'copiar-conversor' en signer/pom.xml).");
        }
        return jar;
    }
}