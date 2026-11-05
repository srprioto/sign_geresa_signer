package pe.gob.geresacusco.firmador;

/**
 * Datos del sello visual (imagen + posición) a estampar en el PDF
 * durante la firma, usando el mismo paso incremental de DSS con el que
 * ya se firma — así el sello y la firma criptográfica quedan en la
 * MISMA revisión del PDF, y ambos sobreviven firmas posteriores.
 *
 * Es opcional: si no se pasa, se firma sin sello visual nuevo (solo
 * la firma criptográfica).
 */
public class SelloVisual {

    public final byte[] imagenBytes;
    public final int pagina;   // 1 = primera página
    public final float x;      // esquina del sello, en puntos PDF (ver nota en SignerService)
    public final float y;
    public final float ancho;
    public final float alto;

    public SelloVisual(byte[] imagenBytes, int pagina, float x, float y, float ancho, float alto) {
        this.imagenBytes = imagenBytes;
        this.pagina = pagina;
        this.x = x;
        this.y = y;
        this.ancho = ancho;
        this.alto = alto;
    }
}
