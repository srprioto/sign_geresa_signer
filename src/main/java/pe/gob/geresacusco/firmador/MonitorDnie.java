package pe.gob.geresacusco.firmador;

import javax.smartcardio.CardTerminals;
import javax.smartcardio.CardTerminal;
import javax.smartcardio.TerminalFactory;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/** Vigila PC/SC sin abrir sesiones de tarjeta ni transmitir APDU. */
public final class MonitorDnie {
	private record Presencia(long generacion, List<String> lectores, boolean conocida) {}
	private volatile Presencia presencia = new Presencia(0, List.of(), false);
	private final SignerService signer;
	private final ReentrantLock acceso = new ReentrantLock(true);
	private long generacionCache = -1;
	private Map<String, Object> cache;

	public MonitorDnie(SignerService signer) {
		this.signer = signer;
		Thread hilo = new Thread(this::vigilar, "geresa-presencia-dnie");
		hilo.setDaemon(true);
		hilo.start();
	}

	private void publicar(List<String> lectores, boolean conocida, boolean cambio) {
		Presencia anterior = presencia;
		if (cambio || anterior.conocida() != conocida || !anterior.lectores().equals(lectores)) {
			presencia = new Presencia(anterior.generacion() + 1, lectores, conocida);
		}
	}

	private void vigilar() {
		while (!Thread.currentThread().isInterrupted()) {
			try {
				CardTerminals terminales = TerminalFactory.getInstance("PC/SC", null,
					new jnasmartcardio.Smartcardio()).terminals();
				boolean cambio = true;
				while (!Thread.currentThread().isInterrupted()) {
					List<String> presentes = terminales.list(CardTerminals.State.CARD_PRESENT)
						.stream().map(CardTerminal::getName).sorted().toList();
					publicar(presentes, true, cambio);
					cambio = terminales.waitForChange(500);
				}
			} catch (Exception e) {
				publicar(List.of(), false, false);
				try { Thread.sleep(500); }
				catch (InterruptedException interrumpido) {
					Thread.currentThread().interrupt();
					return;
				}
			}
		}
	}

	public Map<String, Object> estado(boolean forzar) {
		// Exclusión únicamente entre las consultas experimentales.
		if (!acceso.tryLock()) return Map.of("estado", "ocupado");
		try {
			Presencia actual = presencia;
			if (forzar || generacionCache != actual.generacion()) cache = null;
			if (!actual.conocida()) return Map.of("estado", "desconocido");
			if (actual.lectores().isEmpty()) return Map.of("estado", "desconectado");
			if (actual.lectores().size() != 1) return Map.of("estado", "error", "detalle", "Deje un solo DNIe insertado.");
			if (cache == null) {
				try {
					Map<String, Object> titular = signer.obtenerTitular();
					if (!actual.equals(presencia)) return Map.of("estado", "inicializando");
					cache = Map.copyOf(titular);
					generacionCache = actual.generacion();
				} catch (Exception e) {
					return Map.of("estado", "error", "detalle", String.valueOf(e.getMessage()));
				}
			}
			if (!actual.equals(presencia)) return Map.of("estado", "inicializando");
			return Map.of("estado", "listo", "generacion", actual.generacion(), "titular", cache);
		} finally { acceso.unlock(); }
	}

}
