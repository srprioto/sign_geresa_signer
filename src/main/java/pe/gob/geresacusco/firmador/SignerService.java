package pe.gob.geresacusco.firmador;

import eu.europa.esig.dss.enumerations.DigestAlgorithm;
import eu.europa.esig.dss.enumerations.MimeTypeEnum;
import eu.europa.esig.dss.enumerations.SignatureLevel;
import eu.europa.esig.dss.model.DSSDocument;
import eu.europa.esig.dss.model.InMemoryDocument;
import eu.europa.esig.dss.model.SignatureValue;
import eu.europa.esig.dss.model.ToBeSigned;
import eu.europa.esig.dss.pades.PAdESSignatureParameters;
import eu.europa.esig.dss.pades.SignatureFieldParameters;
import eu.europa.esig.dss.pades.SignatureImageParameters;
import eu.europa.esig.dss.pades.signature.PAdESService;
import eu.europa.esig.dss.token.DSSPrivateKeyEntry;
import eu.europa.esig.dss.validation.CommonCertificateVerifier;

import pe.gob.geresacusco.firmador.dnie.DnieSignatureToken;

import java.io.ByteArrayOutputStream;
import java.security.cert.X509Certificate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Orquesta la firma de PDF con el DNIe: conecta con el chip, arma la
 * firma PAdES con DSS (incluyendo el sello visual, si se pide, en la
 * MISMA operación incremental), y cierra la sesión.
 */
public class SignerService {

    /** Lee (sin PIN) los datos del titular del certificado de firma del DNIe conectado. */
    public Map<String, Object> obtenerTitular() {
        DnieSignatureToken token = new DnieSignatureToken();
        try {
            List<DSSPrivateKeyEntry> claves = token.getKeys();
            if (claves.isEmpty()) {
                throw new IllegalStateException("No se encontró ningún certificado en el DNIe.");
            }
            X509Certificate cert = claves.get(0).getCertificate().getCertificate();

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("sujeto", cert.getSubjectX500Principal().getName());
            item.put("numero_serie_certificado", cert.getSerialNumber().toString());
            item.put("valido_hasta", cert.getNotAfter().toString());
            return item;
        } finally {
            token.close();
        }
    }

    /** Firma sin sello visual (compatibilidad con lo que ya había). */
    public byte[] firmarPdf(byte[] pdfBytes, String pin) throws Exception {
        return firmarPdf(pdfBytes, pin, null);
    }

    /**
     * Firma digitalmente el PDF (PAdES-B) con el PIN del DNIe. Si se
     * pasa un {@link SelloVisual}, la imagen se estampa en la MISMA
     * operación incremental de DSS — por eso, al firmar el mismo
     * documento varias veces, cada sello (y cada firma) se acumula en
     * vez de reemplazar al anterior.
     */
    public byte[] firmarPdf(byte[] pdfBytes, String pin, SelloVisual sello) throws Exception {
        DnieSignatureToken token = new DnieSignatureToken();
        try {
            List<DSSPrivateKeyEntry> claves = token.getKeys();
            if (claves.isEmpty()) {
                throw new IllegalStateException("No se encontró ningún certificado en el DNIe.");
            }
            DSSPrivateKeyEntry clave = claves.get(0);
            token.establecerPin(pin);

            DSSDocument documentoOriginal = new InMemoryDocument(pdfBytes);

            PAdESSignatureParameters parametros = new PAdESSignatureParameters();
            parametros.setSignatureLevel(SignatureLevel.PAdES_BASELINE_B);
            parametros.setDigestAlgorithm(DigestAlgorithm.SHA256);
            parametros.setSigningCertificate(clave.getCertificate());
            parametros.setCertificateChain(clave.getCertificateChain());

            if (sello != null) {
                parametros.setImageParameters(construirParametrosImagen(sello));
            }

            CommonCertificateVerifier verificador = new CommonCertificateVerifier();
            PAdESService servicio = new PAdESService(verificador);

            ToBeSigned paraFirmar = servicio.getDataToSign(documentoOriginal, parametros);
            SignatureValue valorFirma = token.sign(paraFirmar, parametros.getDigestAlgorithm(), clave);
            DSSDocument documentoFirmado = servicio.signDocument(documentoOriginal, parametros, valorFirma);

            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            documentoFirmado.writeTo(salida);
            return salida.toByteArray();
        } finally {
            token.close();
        }
    }

    /**
     * NOTA IMPORTANTE, por verificar con una prueba real (no tengo
     * forma de probar esto yo mismo sin hardware):
     *
     * 1) Página: DSS numera las páginas empezando en 1 (la primera
     *    página es la página 1). Si el editor de Flutter usa índices
     *    desde 0, hay que sumarle 1 antes de mandarlo.
     *
     * 2) Eje Y: no tengo 100% de certeza de si SignatureFieldParameters
     *    mide Y desde la esquina SUPERIOR de la página (como casi
     *    siempre lo hace una UI) o desde la esquina INFERIOR (como lo
     *    hace el sistema de coordenadas nativo de PDF). Si el sello
     *    aparece "volteado" verticalmente (por ejemplo, arriba cuando
     *    lo pusiste abajo), es por esto — se arregla invirtiendo el
     *    cálculo de Y en este método (o del lado de Flutter antes de
     *    enviarlo), no es nada más grave que una conversión de
     *    coordenadas al revés.
     */
    private SignatureImageParameters construirParametrosImagen(SelloVisual sello) {
        SignatureImageParameters imageParams = new SignatureImageParameters();
        imageParams.setImage(new InMemoryDocument(sello.imagenBytes, "sello.png", MimeTypeEnum.PNG));

        SignatureFieldParameters fieldParams = new SignatureFieldParameters();
        fieldParams.setPage(sello.pagina);
        fieldParams.setOriginX(sello.x);
        fieldParams.setOriginY(sello.y);
        fieldParams.setWidth(sello.ancho);
        fieldParams.setHeight(sello.alto);
        imageParams.setFieldParameters(fieldParams);

        return imageParams;
    }
}
